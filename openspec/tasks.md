# Tasks: MTC Call Blocker Perú (OpenSpecs)

## Fase 1: Metodología, Especificaciones y Repositorio
- [x] Crear estructura `openspec/` (`proposal.md`, `design.md`, `specs/`, `tasks.md`)
- [ ] Crear `.gitignore` y repositorio remoto en GitHub (`danielpizarrob/mtc-call-blocker-peru`)
- [ ] Realizar commit inicial de especificaciones y push a `main`

## Fase 2: Configuración Base de Proyecto Android + Gradle
- [ ] Configurar `settings.gradle.kts`, `build.gradle.kts` (root y `app/`), `gradle.properties` y `gradle/libs.versions.toml`
- [ ] Configurar Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`)
- [ ] Crear `AndroidManifest.xml` con `MtcCallBlockerService` y permisos (`READ_CONTACTS`, `INTERNET`)
- [ ] Crear `res/raw/mtc_authorized_ranges.json` con estructura oficial de ejemplo (`version: 2026-12-18`)

## Fase 3: Capa de Datos y Lógica de Filtrado
- [ ] Implementar `data/NumberNormalizer.kt` con soporte `+51`/`51`/`0051` y pruebas unitarias
- [ ] Implementar `data/MtcModels.kt` y `data/MtcRepository.kt` (caché en memoria, fallback `filesDir` -> `res/raw`, DataStore, blacklist manual, log de bloqueos, `updateRangesFromUrl`)
- [ ] Implementar `data/RangesSyncWorker.kt` (`WorkManager`) y `MtcCallBlockerApp.kt`

## Fase 4: Servicio Nativo y UI Jetpack Compose
- [ ] Implementar `service/MtcCallBlockerService.kt` (`CallScreeningService`) con orden estricto de evaluación y logs `MtcCallBlocker`
- [ ] Implementar `ui/MainViewModel.kt` y `ui/MainActivity.kt` (Banner `RoleManager`, Switches, Base de Datos MTC + actualización remota, Lista Negra Manual, Historial QA + Simulador de llamada)

## Fase 5: CI/CD, Documentación y Verificación
- [ ] Configurar `.github/workflows/build-apk.yml` para compilar y publicar `app-debug.apk`
- [ ] Crear `convert_mtc_excel.py` y `README.md` completo (URLs MTC, pasos GitHub raw, descarga APK y QA en Samsung S20 FE con `adb logcat`)
- [ ] Ejecutar tests unitarios / verificación de build, hacer push final a `main` y verificar GitHub Actions
