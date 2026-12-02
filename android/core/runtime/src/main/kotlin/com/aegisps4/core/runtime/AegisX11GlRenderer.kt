// SPDX-FileCopyrightText: Copyright 2026 AegisPS4 Project
// SPDX-License-Identifier: GPL-2.0-or-later

package com.aegisps4.core.runtime

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import org.bachatas4.xserver.xserver.Window
import org.bachatas4.xserver.xserver.XServer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Zero-copy OpenGL ES 2.0 presenter for AegisPS4.
 * Binds Vortek's AHardwareBuffer-backed `GPUImage` (`EGLImageKHR`) texture from `XServer`
 * and renders it aspect-preserved onto the primary AMOLED display (up to 120Hz on AYN Thor).
 */
class AegisX11GlRenderer : GLSurfaceView.Renderer {

    @Volatile
    private var xServer: XServer? = null

    @Volatile
    private var activeWindowId: Int = 0

    private val drawnFrames = java.util.concurrent.atomic.AtomicInteger(0)

    private var surfaceWidth: Int = 1
    private var surfaceHeight: Int = 1
    private var programId: Int = 0
    private var posHandle: Int = -1
    private var texHandle: Int = -1
    private var samplerHandle: Int = -1
    private var flipYHandle: Int = -1

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(QUAD_VERTICES)
            position(0)
        }

    fun attachXServer(server: XServer?) {
        xServer = server
    }

    fun setActiveWindow(windowId: Int) {
        if (windowId != 0) {
            activeWindowId = windowId
        }
    }

    /** Returns frames drawn since last call and resets the counter. */
    fun consumeRenderedFps(): Int = drawnFrames.getAndSet(0)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.027f, 0.043f, 0.078f, 1.0f)
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        posHandle = GLES20.glGetAttribLocation(programId, "aPosition")
        texHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
        samplerHandle = GLES20.glGetUniformLocation(programId, "uTexture")
        flipYHandle = GLES20.glGetUniformLocation(programId, "uFlipY")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val server = xServer ?: return
        val window = resolveActiveWindow(server) ?: return
        val drawable = window.content ?: return
        val texture = drawable.texture ?: return

        texture.updateFromDrawable()
        val texId = texture.textureId
        if (texId <= 0 || programId == 0) return

        // Compute aspect-preserving viewport inside the handheld screen
        val srcW = window.width.toInt().coerceAtLeast(1).toFloat()
        val srcH = window.height.toInt().coerceAtLeast(1).toFloat()
        val srcAspect = srcW / srcH
        val dstAspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()

        val vpW: Int
        val vpH: Int
        if (dstAspect > srcAspect) {
            vpH = surfaceHeight
            vpW = (surfaceHeight * srcAspect).toInt().coerceAtLeast(1)
        } else {
            vpW = surfaceWidth
            vpH = (surfaceWidth / srcAspect).toInt().coerceAtLeast(1)
        }
        val vpX = (surfaceWidth - vpW) / 2
        val vpY = (surfaceHeight - vpH) / 2
        GLES20.glViewport(vpX, vpY, vpW, vpH)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(samplerHandle, 0)
        GLES20.glUniform1f(flipYHandle, if (texture.isFlipY) 1.0f else 0.0f)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

        vertexBuffer.position(2)
        GLES20.glEnableVertexAttribArray(texHandle)
        GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        drawnFrames.incrementAndGet()

        GLES20.glDisableVertexAttribArray(posHandle)
        GLES20.glDisableVertexAttribArray(texHandle)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun resolveActiveWindow(server: XServer): Window? {
        val targetId = activeWindowId
        if (targetId != 0) {
            server.windowManager.getWindow(targetId)?.let { return it }
        }
        return server.windowManager.rootWindow?.children?.lastOrNull { it.content?.texture != null }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        // Interleaved: X, Y, U, V
        private val QUAD_VERTICES = floatArrayOf(
            -1f, -1f, 0f, 1f,
             1f, -1f, 1f, 1f,
            -1f,  1f, 0f, 0f,
             1f,  1f, 1f, 0f,
        )

        private const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            uniform float uFlipY;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = vec4(aPosition, 0.0, 1.0);
                float ty = mix(aTexCoord.y, 1.0 - aTexCoord.y, uFlipY);
                vTexCoord = vec2(aTexCoord.x, ty);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vTexCoord;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """
    }
}
