# AegisPS4 — Fase 3: Rebase del Core ARM64 sobre `shadPS4` Upstream Moderno

> **Por qué la Fase 3 es el punto de quiebre para superar a Bachata S4:**
> El fork público `zenithblue-oss/shadps4-arm64` quedó congelado en el commit `388cff51` de `shadPS4` (**27 de agosto de 2026**, PR #4931).
> Nuestro nuevo repositorio **[`nikalbazu24/AegisPS4-Core`](https://github.com/nikalbazu24/AegisPS4-Core)** arranca directamente sobre **`shadps4-emu/shadPS4` `main` (`8317cf4`, 30 de noviembre de 2026 — PR #5797)**: **+470 commits más nuevo**, heredando:
> - `Core: Memory Manager Rewrite (#5781)` — gestión de memoria mucho más limpia para dispositivos de 12 GB como la AYN Thor Pro.
> - `amdgpu: Implement hardware accurate load and store swizzles (#5763)` — correcciones gráficas clave.
> - `rasterizer: Walk the mapped ranges without copying the set (#5796)` — menos sobrecarga de CPU por frame.
> - `ajm: FFmpeg decoder (#5789)` + `audiodec: libSceAudiodec MP3/AAC (#5786)` + `ngs2: sampler & mastering voices (#5787)`.
> - `kernel: Align pthread structure layout (#5670)` + `Fix thread races (#5790)`.

---

## Superficie exacta del port ARM64 + FEXCore (70 archivos auditados)

El port completo está dividido en **5 Slices quirúrgicos** en la rama `aegis-arm64-rebase` de `nikalbazu24/AegisPS4-Core`:

| Slice | Alcance | Estado |
| :--- | :--- | :--- |
| **Slice 1** | Archivos 100% nuevos (cero conflictos): `src/core/fex/`, `src/core/guest_cpu/`, `src/platform/bachata/`, `src/common/crash_reporter.*`, `src/common/patch_*`, `bachata_audio_out.cpp`, `runtime/` y los 40 submódulos upstream | **Completado y subido** |
| **Slice 2** | `CMakeLists.txt`, `src/main.cpp`, `src/emulator.cpp`, `src/sdl_window.cpp`, `src/core/address_space.cpp`, `src/core/linker.{h,cpp}`, `src/core/module.cpp`, `src/core/signals.cpp` | Siguiente |
| **Slice 3** | Kernel & libc ARM64: `src/core/libraries/kernel/threads/*`, `semaphore.h`, `src/core/libraries/libc_internal/*`, `src/core/loader/symbols_resolver.*` | Pendiente |
| **Slice 4** | HLE Android: `audioout.cpp`, `avplayer/*`, `fios2.cpp`, `font/*`, `videoout/*`, `userservice.cpp`, `sys_net.cpp`, `np_manager.cpp` | Pendiente |
| **Slice 5** | Vulkan / Vortek mobile fixes: `src/video_core/amdgpu/liverpool.*`, `buffer_cache.cpp`, `vk_instance.cpp`, `vk_presenter.cpp`, `vk_swapchain.cpp`, `vk_pipeline_serialization.cpp`, `vk_platform.cpp` | Pendiente |

---

## Validación en GitHub Actions

Una vez completados los Slices 2–5, compilaremos directamente el nuevo core moderno desde `AegisPS4` disparando:
- **Workflow:** `Build ARM64 Runtime (shadps4-arm64 + FEXCore)`
- **`core_repo`:** `nikalbazu24/AegisPS4-Core`
- **`core_ref`:** `aegis-arm64-rebase`
