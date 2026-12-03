<p align="center">
  <img src="docs/assets/aegisps4-logo.png" alt="AegisPS4 Logo" width="160">
</p>

<h1 align="center">AegisPS4</h1>

**AegisPS4** es un emulador experimental de PlayStation 4 para dispositivos **Android ARM64**, diseñado con foco especial en consolas portátiles Snapdragon como la **AYN Thor Pro (12 GB)** y **AYN Thor Max (16 GB)**, con soporte nativo para **doble pantalla (Touchpad DualShock 4 + telemetría en vivo)**.

Basado en el núcleo ARM64 + FEXCore de [`zenithblue-oss/shadps4-arm64`](https://github.com/zenithblue-oss/shadps4-arm64) y [`shadps4-emu/shadPS4`](https://github.com/shadps4-emu/shadPS4), junto con componentes open-source del ecosistema (`FEX-Emu`, `Vortek`, `bachata-xserver`, `libadrenotools` y `Mesa Turnip`).

> **Aviso Legal:** AegisPS4 es un proyecto independiente open-source bajo licencia `GPL-2.0-or-later` y no está afiliado ni respaldado por Sony Interactive Entertainment. **No incluye juegos, firmware (`.sprx`), BIOS ni claves de descifrado.** Debes usar únicamente software y volcados obtenidos legalmente de tu propia consola.

---

## Características (Fase 0 → Fase 2)

- **Compilación 100% en la nube con GitHub Actions:** Compila el runtime ARM64 (`shadps4-arm64` + `FEXCore` + `vortek-client` + rootfs Debian/glibc) y el APK de Android con un clic, sin sobrecargar tu PC.
- **Perfilado automático de hardware:** Detecta Snapdragon 8 Gen 2 / Gen 3 / 8 Elite, GPU Adreno/Mali y RAM (8 GB / 12 GB / 16 GB+) para aplicar presupuestos de memoria seguros (optimizado especialmente para los **12 GB de la AYN Thor Pro**).
- **Soporte nativo Dual-Screen (AYN Thor):** Usa la pantalla inferior de 3.92" como **Touchpad interactivo del DualShock 4 (`1920×1080`)** + monitor en tiempo real de FPS, presión de RAM y temperatura.
- **Protocolo `BACHATA/1` completo:** Comunicación por sockets Unix entre Android y `shadps4-arm64` para eventos de ciclo de vida, contador de frames, botones DS4, touchpad y giroscopio/acelerómetro.

---

## Estructura del Proyecto

```text
AegisPS4/
├── .github/workflows/
│   ├── build-runtime.yml      # Compila shadps4-arm64 + FEXCore + rootfs en ubuntu-24.04
│   └── build-android.yml      # Ejecuta tests y genera el APK instalable
├── scripts/
│   └── prepare-runtime.sh     # Empaqueta runtime.zip y libaegis_host_loader.so en el proyecto Android
├── android/
│   ├── app/                   # App Android (Kotlin + Jetpack Compose Material 3)
│   ├── core/protocol/         # Protocolo BACHATA/1 (eventos + input DS4/touchpad/motion)
│   ├── core/runtime/          # Perfilador de hardware, gestor de rootfs y ProcessBuilder
│   └── core/dualscreen/       # Controlador de doble pantalla (AYN Thor Companion Presentation)
├── LICENSE                    # GNU GPL v2.0 or later
└── THIRD_PARTY_NOTICES.md     # Créditos y licencias de componentes upstream
```

---

## Cómo compilar usando GitHub Actions (Recomendado)

1. Sube este repositorio a GitHub.
2. Ve a la pestaña **Actions → Build ARM64 Runtime (`build-runtime.yml`)** y pulsa **Run workflow**.
   - Esto compilará `shadps4-arm64`, `FEXCore`, `vortek-client` y el rootfs glibc en servidores de GitHub y generará el artefacto `aegis-runtime-arm64`.
3. Luego ejecuta **Actions → Build Android APK (`build-android.yml`)** (opcionalmente pasando el `run_id` del runtime para incrustarlo dentro del APK, o déjalo vacío para generar el APK de pruebas de interfaz y doble pantalla al instante).
4. Descarga el archivo `AegisPS4-debug.apk` desde los artefactos e instálalo en tu **AYN Thor Pro** (`adb install -r AegisPS4-debug.apk` o copiándolo directamente).

---

## Compilación local (Opcional)

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

El APK generado aparecerá en `android/app/build/outputs/apk/debug/app-debug.apk`.

---

## Licencia

Distribuido bajo **GNU General Public License v2.0 or later** (`GPL-2.0-or-later`). Consulta [`LICENSE`](LICENSE) y [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
