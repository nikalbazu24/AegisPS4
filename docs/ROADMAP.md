# AegisPS4 — Hoja de Ruta Técnica (Sin estimaciones de tiempo, por hitos verificables)

> **Objetivo Norte:** Convertir **AegisPS4** en la referencia absoluta de emulación PS4 en Android ARM64 con arquitectura propia optimizada para hardware móvil (Snapdragon / Adreno TBDR y dispositivos de 12–24 GB RAM), llevando títulos 3D exigentes como ***God of War III Remastered*** hasta **1080p · 60 FPS estables (y 90 FPS en hardware flagship compatible) sin tirones ni fallos de texturas**.

---

## Realidad técnica honesta (Qué SÍ y qué NO según hardware)

| Meta | AYN Thor Pro (Snapdragon 8 Gen 2 · Adreno 740 · 12 GB) | Flagships futuros (Snapdragon 8 Elite / Gen 4+ · 16–24 GB) |
| :--- | :--- | :--- |
| **Piloto 2D/2.5D (*God of War: Sons of Sparta*)** | **720p–1080p @ 60 FPS estables** (Meta alcanzable a corto plazo) | **1080p @ 60–120 FPS** |
| ***God of War III Remastered* — 720p @ 60 FPS** | **Alcanzable** con backend Vulkan directo + Turnip + caché de shaders | **Alcanzable con margen** |
| ***God of War III Remastered* — 1080p @ 60 FPS** | **Al límite del Adreno 740** (viable con FSR/upscaling desde 720p/900p o zonas cerradas; escenas masivas exigirán optimización TBDR agresiva) | **Alcanzable de forma nativa y estable** |
| ***God of War III Remastered* — 1080p @ 90 FPS** | **No realista en 8 Gen 2** por límite físico de ancho de banda/GPU + lógica de 60 FPS de PS4 | **Posible** solo con parches de delta-time + Frame Generation o GPUs de próxima generación |

---

## Hito 1 — Arranque real y telemetría verificada (Piloto: *God of War: Sons of Sparta*)
**Meta:** Que el emulador ejecute `eboot.bin`, abra ventana Vulkan/X11 y muestre gráficos reales en pantalla.
- [ ] **Diagnóstico vivo sin pantallas ciegas:** Que la pantalla de compilación muestre el log real del proceso `shadps4-arm64` si ocurre un bloqueo o error en los primeros segundos (nunca quedarse congelada simulando carga).
- [ ] **Handshake completo Android ↔ Core:** Verificar en consola real conexión de:
  - `BACHATA/1` socket de control/FPS/input.
  - `ANDROID_SYSVSHM_SERVER` (memoria compartida X11).
  - `BACHATA_VORTEK_SOCKET` (contexto Vulkan + `libadrenotools` / Turnip).
  - `BACHATA_ALSA_SOCKET` (audio PCM).
- [ ] **Primer frame visible + entrada funcional:** Ver imagen del juego en `GLSurfaceView` y confirmar respuesta de cruceta, botones, gatillos y touchpad en tiempo real.

## Hito 2 — Piloto jugable a 720p · 60 FPS estables (*God of War: Sons of Sparta*)
**Meta:** Pasar de "arranca" a "se juega fluido de principio a fin".
- [ ] **Perfil Mesa Turnip validado:** Detección y recomendación automática de la versión exacta de Turnip sin errores de extensión en Adreno 740.
- [ ] **Cero tirones por shaders:** Caché real de SPIR-V y pipelines en disco + pre-calentamiento en segundo plano sin congelar el hilo principal de render.
- [ ] **Audio limpio (`AAudio`):** Sincronización AV sin chasquidos ni desfase cuando caen o suben los FPS.
- [ ] **Métricas verificadas en Thor Pro:** 720p @ 60 FPS sostenidos, temperatura controlada y consumo RAM por debajo del umbral OOM (<80% de 11 GB).

## Hito 3 — Soberanía de arquitectura: Adiós al cuello de botella X11/Vortek
**Meta:** Construir el camino propio de **AegisPS4** eliminando las copias y serialización heredadas del escritorio Linux.
- [ ] **Backend Vulkan Directo Android (`AegisWSI`):** Reemplazar el puente `X11 + Vortek socket + GPUImage` por presentación directa mediante `ANativeWindow` / `AHardwareBuffer` con `libadrenotools` en memoria compartida de baja latencia.
- [ ] **Reducción de overhead por frame:** Medir caída de latencia de frame-time de varios milisegundos a <0.5 ms por frame.
- [ ] **FEXCore JIT Persistente + TSO Tuning:** Caché en disco de bloques traducidos x86→ARM64 por título y perfiles de relajación de barreras de memoria (TSO) seguros por juego para ganar +20–40% de rendimiento CPU.

## Hito 4 — Motor Gráfico Móvil (Adreno TBDR & Cero Fallos de Texturas)
**Meta:** Resolver los problemas específicos de GPUs móviles que impiden que juegos 3D pesados de PS4 se vean bien y corran rápido.
- [ ] **Decodificación y Swizzle de texturas GCN → Adreno:** Corregir formatos de textura comprimidos/tiling de PS4 (`BCn`, depth/stencil resolves, framebuffer feedback loops) que en GPUs móviles producen texturas negras, corruptas o parpadeos.
- [ ] **Pases de Shader Recompiler para TBDR (Tile-Based Deferred Rendering):** Optimizar `loadOp`/`storeOp` de render passes en Vulkan para evitar volcados innecesarios de memoria en Adreno, y habilitar precisión `FP16` donde sea segura.
- [ ] **Gestor de Memoria Unificada (12 GB Guard):** Pool dinámico y compresión/descarga inteligente de texturas inactivas para evitar cierres por falta de RAM en juegos pesados.

## Hito 5 — *God of War III Remastered*: 720p → 1080p @ 60 FPS sin tirones
**Meta:** Consolidar el primer gran exclusivo 3D de PS4 corriendo en nivel comercial sobre Android.
- [ ] **Compatibilidad de HLE completa para Santa Monica Engine:** Validar todas las llamadas `sceKernel`, `libSceGnmDriver`, `libSceNgs2` / audio y videoout usadas por *GoW III Remastered*.
- [ ] **Cero stutter en transiciones:** Pre-compilación asincrónica de pipelines y caché compartible/verificada por versión de driver Turnip.
- [ ] **Escala móvil inteligente:** Soporte nativo de **720p nativo** + **reconstrucción FSR 1 / Snapdragon GSR a 1080p** para alcanzar **60 FPS constantes** en Snapdragon 8 Gen 2 (AYN Thor Pro), y **1080p nativo @ 60 FPS** en Snapdragon 8 Elite / Gen 4+.

## Hito 6 — Ecosistema Propio AegisPS4 (Referencia absoluta en Android)
**Meta:** Consolidar AegisPS4 como plataforma completa para cualquier handheld o teléfono Android ARM64.
- [ ] **Hacia 90/120 FPS (Hardware Flagship):** Parches de desbloqueo de framerate (delta-time) + interpolación/Frame Pacing para pantallas 120 Hz AMOLED en chips capaces.
- [ ] **Gestor completo de Partidas Guardadas, Estados y Parches:** Importar/exportar saves de PS4, parches comunitarios en 1 toque y perfiles en la nube por SoC/GPU.
- [ ] **Doble Pantalla AYN Thor Pro avanzada:** Control táctil completo, telemetría térmica/FPS en vivo y ajustes rápidos en caliente sin tapar el juego.
