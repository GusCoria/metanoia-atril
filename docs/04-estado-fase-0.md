# Estado de la Fase 0 (actualizado 2026-12-07: cerrada)

Complementa `03-propuesta-v1-app-duradera.md`. **Donde difiere (nombre, applicationId, Fase 0), este documento tiene prioridad.**

## Confirmado
- Nombre: **Metanoia Atril**; etiqueta del launcher: **Atril**.
- Repositorio: https://github.com/GusCoria/metanoia-atril
- El usuario tiene Android Studio y Git y aprobó la propuesta de configuración de Fase 0.

## Propuesta (aplicada en el esqueleto, sin compilar)
- applicationId `io.github.guscoria.metanoiaatril` (sustituye a `...lectorepub`). Provisional hasta la primera publicación.
- minSdk 29, targetSdk 36, compileSdk 37 (Compose 1.12 / BOM 2026.08.00 lo exige).
- AGP 9.2.1, Gradle 9.4.1, JDK 17+, Kotlin integrado (2.3.10), KSP 2.3.9, Hilt 2.59.2.
- Dependencias solo: Compose + Material 3, activity-compose, core-ktx, Hilt. Room, DataStore, WorkManager, Readium y Media3 llegan en su fase.
- Sin permisos (sin INTERNET); `allowBackup=false` y `dataExtractionRules` que excluyen todo (nube y transferencia entre dispositivos, Android 12+).

## Verificación
- **Primera compilación correcta** en la laptop del desarrollador (2026-12-07, informado por él). Claude no la presenció: su entorno no tiene Android SDK ni acceso a Google/Maven.
- `gradle/libs.versions.toml` no cambió respecto al esqueleto entregado (agp 9.2.1, kotlin 2.3.10, ksp 2.3.9, hilt 2.59.2, BOM 2026.08.00, core-ktx 1.17.0, activity-compose 1.12.0), así que esas versiones compilaron tal cual.
- **Ejecución en emulador** (2026-12-16, Medium Phone API 37): instala y abre sin fallos; lint 0 errores.

## Pendientes
- Licencia del repositorio; modelo/Android de la prueba de WordReference.
- Fase 1: ver `05-propuesta-fase-1.md` (dependencias aprobadas el 2026-12-16).
