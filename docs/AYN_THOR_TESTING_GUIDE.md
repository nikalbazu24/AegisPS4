# Guía Rápida de Pruebas en AYN Thor Pro (12 GB)

Esta guía está pensada para que puedas compilar **AegisPS4** en GitHub Actions y probarlo en tu **AYN Thor Pro (12 GB)** desde tu **Samsung Galaxy Book 4** sin pelearte con configuraciones complejas.

---

## Paso 1: Subir AegisPS4 a tu cuenta de GitHub

1. Crea un repositorio en GitHub llamado `AegisPS4` (público recomendado para aprovechar minutos gratuitos de GitHub Actions y cumplir con `GPL-2.0-or-later`).
2. Sube el código (o pídele al asistente que lo suba por ti si conectas un proyecto).

---

## Paso 2: Compilar tu primer APK (Prueba inmediata de Doble Pantalla — ~3 min)

Antes siquiera de compilar el runtime pesado de C++, puedes probar la app y el **Touchpad DualShock 4 en la pantalla inferior de la Thor**:

1. En tu repositorio de GitHub, ve a la pestaña **Actions**.
2. Selecciona **Build AegisPS4 Android APK** → **Run workflow** (deja los campos vacíos) → **Run workflow**.
3. Al terminar (~3 minutos), baja a **Artifacts** y descarga **`AegisPS4-debug-apk`**.
4. Descomprime el `.zip` para obtener `app-debug.apk`.

---

## Paso 3: Compilar el Runtime ARM64 (`shadps4-arm64` + `FEXCore`) en GitHub (~45–90 min)

1. Ve a **Actions** → **Build ARM64 Runtime (shadps4-arm64 + FEXCore)** → **Run workflow**.
2. Copia el **Run ID** de la URL de esa ejecución cuando termine en verde (el número largo al final de `.../actions/runs/<RUN_ID>`).
3. Vuelve a **Build AegisPS4 Android APK** → **Run workflow**, pega ese `<RUN_ID>` en el campo `runtime_run_id` y ejecútalo.
4. Descarga el nuevo `AegisPS4-debug-apk` que ya incluye `runtime.zip` y `libaegis_host_loader.so`.

---

## Paso 4: Instalar en la AYN Thor Pro desde tu Samsung Galaxy Book 4

### Opción fácil (sin cables)
- Pasa `app-debug.apk` a tu AYN Thor Pro (por Google Drive, Telegram o cable USB) y tócalo para instalarlo.

### Opción pro (con `adb` para ver logs en tiempo real)
1. En tu **AYN Thor Pro**: `Ajustes → Acerca de la consola → toca 7 veces Número de compilación` → entra a `Opciones de desarrollador` y activa **Depuración USB**.
2. Conecta la Thor por USB-C a tu **Samsung Galaxy Book 4** y acepta el aviso de confianza en pantalla.
3. En PowerShell (Windows) instala Platform Tools una sola vez:
   ```powershell
   winget install Google.PlatformTools
   ```
4. Instala el APK y mira los logs en vivo:
   ```powershell
   adb devices
   adb install -r app-debug.apk
   adb logcat -s AegisPS4 AndroidRuntime DEBUG
   ```

---

## Paso 5: Qué verificar en tu primera prueba (Fase 0)

1. Abre **AegisPS4** en tu AYN Thor Pro.
2. Verifica que detecta automáticamente:
   - `SM8550` (Snapdragon 8 Gen 2) · `12 GB RAM` · `2 pantalla(s)`
   - Perfil recomendado: **`Thor Pro 12 GB Balanced (540p)`** + **`Mesa Turnip (Adreno)`**
3. Mira la **pantalla inferior de 3.92"**: debería encenderse automáticamente el **AEGIS DUALSHOCK 4 TOUCHPAD · 1920x1080** junto con la barra de RAM en tiempo real.
4. Entra a la pestaña **AYN Thor Dual** en la pantalla superior y desliza tu dedo por la pantalla inferior: verás en vivo los paquetes `BACHATA/1 INPUT ... touch=1 tx=... ty=...` generándose listos para el core de PS4.
