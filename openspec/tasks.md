# Tasks: MTC Call Blocker Perú (OpenSpecs)

## Fase 1: Metodología, Especificaciones y Repositorio
- [x] Crear estructura `openspec/` (`proposal.md`, `design.md`, `specs/`, `tasks.md`)
- [x] Crear `.gitignore` y repositorio remoto en GitHub (`danielpizarrob/mtc-call-blocker-peru`)
- [x] Realizar commit inicial de especificaciones y push a `main`

## Fase 2: Configuración Base de Proyecto Android + Gradle
- [x] Configurar `settings.gradle.kts`, `build.gradle.kts` (root y `app/`), `gradle.properties` y `gradle/libs.versions.toml`
- [x] Configurar Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`)
- [x] Crear `AndroidManifest.xml` con `MtcCallBlockerService` y permisos (`READ_CONTACTS`, `INTERNET`)
- [x] Crear `res/raw/mtc_authorized_ranges.json` con estructura oficial de ejemplo (`version: 2026-12-18`)

## Fase 3: Capa de Datos y Lógica de Filtrado
- [x] Implementar `data/NumberNormalizer.kt` con soporte `+51`/`51`/`0051` y pruebas unitarias
- [x] Implementar `data/MtcModels.kt` y `data/MtcRepository.kt` (caché en memoria, fallback `filesDir` -> `res/raw`, DataStore, blacklist manual, log de bloqueos, `updateRangesFromUrl`)
- [x] Implementar `data/RangesSyncWorker.kt` (`WorkManager`) y `MtcCallBlockerApp.kt`

## Fase 4: Servicio Nativo y UI Jetpack Compose
- [x] Implementar `service/MtcCallBlockerService.kt` (`CallScreeningService`) con orden estricto de evaluación y logs `MtcCallBlocker`
- [x] Implementar `ui/MainViewModel.kt` y `ui/MainActivity.kt` (Banner `RoleManager`, Switches, Base de Datos MTC + actualización remota, Lista Negra Manual, Historial QA + Simulador de llamada)

## Fase 5: CI/CD, Documentación y Verificación
- [x] Configurar `.github/workflows/build-apk.yml` para compilar y publicar `app-debug.apk`
- [x] Crear `convert_mtc_excel.py` y `README.md` completo (URLs MTC, pasos GitHub raw, descarga APK y QA en Samsung S20 FE con `adb logcat`)
- [x] Hacer push final a `main` y verificar GitHub Actions (`assembleDebug` y `testDebugUnitTest`)
