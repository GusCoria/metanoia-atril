# Metanoia Atril

Aplicación Android nativa para leer y administrar libros EPUB. Local, privada y sin cuentas ni nube.
Nombre en el launcher: **Atril**.

> **Estado: Fases 1 (núcleo de lectura), 2 (lectura en voz alta) y 3 (notas) completas en código.** APK actual: 0.2.0.
> Faltan pruebas en un teléfono real: `docs/07-propuesta-fase-2.md`, sección 9, y `docs/10-plan-notas.md`, "Prueba en
> el teléfono". Funcionan la importación (selector, Compartir y Abrir con; almacenamiento privado o carpeta externa), la
> biblioteca, el lector con la posición guardada y el panel de ajustes (14 temas, tipografía, márgenes, modo de lectura,
> orientación…), la lectura en voz alta y las notas: citas, editor con formato, etiquetas, búsqueda, papelera,
> resaltados en cinco colores y exportación a Markdown.
> Planes, decisiones y limitaciones: `docs/06-plan-fase-1.md`, `docs/07-propuesta-fase-2.md` y `docs/10-plan-notas.md`.

## Requisitos
- Android Studio estable reciente (que soporte AGP 9.2) y Git.
- JDK 17 o superior (el JDK integrado de Android Studio sirve).
- Android SDK Platform **37** y Build Tools **36.0.0** (Android Studio los ofrece al sincronizar).
- Dispositivo o emulador con Android 10 (API 29) o superior.

## Abrir y ejecutar
1. Clona el repositorio y abre la carpeta en Android Studio (*Open*, no *Import*).
2. Espera la sincronización de Gradle; acepta instalar los componentes del SDK que pida.
3. Elige un dispositivo o emulador y pulsa *Run*.

Desde terminal: `./gradlew assembleDebug` (en Windows, `gradlew.bat assembleDebug`).

Pruebas: `./gradlew testDebugUnitTest` (JVM) y `./gradlew connectedDebugAndroidTest` (requiere emulador o dispositivo).

## APK firmado
`./gradlew assembleRelease` genera `app/build/outputs/apk/release/app-release.apk`, optimizado con R8 y firmado con la
clave de `keystore.properties` y `atril-release.jks` (en la raíz, excluidos de Git). Sin ellos, el APK sale sin firmar.

- **Guarda una copia de los dos archivos fuera del equipo.** Si se pierden, no se podrá actualizar la app instalada:
  habría que desinstalarla, con sus libros.
- Cada APK nuevo debe subir `versionCode` en `app/build.gradle.kts`.
- Un APK de depuración no puede actualizar al de release ni al revés: las firmas son distintas.
- Huella SHA-256 del certificado: `6ec10cd116f748a8ae5e413c22e923a7c69e5a405e1f2c23dfe2ae1c7b78990e`.

## Estructura
```
app/src/main/java/io/github/guscoria/metanoiaatril/
├── MetanoiaAtrilApp.kt    Application (punto de entrada de Hilt)
├── MainActivity.kt        Aloja la UI y recibe Compartir / Abrir con
├── di/                    Módulos Hilt (Room, DataStore, ámbito de la app)
├── data/
│   ├── db/                Room: tablas books, reading_sessions, finished_readings y notes, con sus DAO
│   ├── book/              Importación, archivos (EPUB y portadas) y repositorio de libros
│   ├── note/              Repositorio de notas, título automático y formato de cita
│   ├── reading/           Medición y registro de las sesiones de lectura
│   └── settings/          DataStore: ubicación de los libros, ajustes del lector, último intent externo
├── epub/                  EpubOpener: único punto que abre publicaciones con Readium
└── ui/
    ├── navigation/        Navigation 3: rutas, pila y barra inferior (lateral en pantallas anchas)
    ├── library/           Biblioteca y diálogos (resultado de importación, estado de lectura)
    ├── notes/             Mis notas y detalle de una nota
    ├── reader/            Lector: pantalla, panel de ajustes, hoja de selección, ViewModel, sesión y fragmento de Readium
    ├── settings/          Ajustes generales: tema y ubicación de los libros
    └── theme/             Tema Material 3, letra de los títulos, muestras de los temas y color de las aves
```
`app/schemas/` guarda los esquemas de Room versionados (base de las migraciones). Los paquetes `domain/`,
`service/` y `worker/` se crearán cuando tengan código real.

## Decisiones técnicas (propuestas, pendientes de verificación en compilación)
| Tema | Decisión | Motivo |
|---|---|---|
| applicationId | `io.github.guscoria.metanoiaatril` (**provisional**) | Basado en el usuario de GitHub. No puede cambiar tras la primera publicación pública. |
| minSdk / targetSdk | 29 / 36 | Android 10 como mínimo. Target 36 es el exigido por Google Play desde 2026-08-31 (por si se usa algún día). |
| compileSdk | 37 | Compose 1.12 (BOM 2026.08.00) lo exige. |
| AGP / Gradle | 9.2.1 / 9.4.1 | Mínimos documentados: Gradle 9.4.1, JDK 17, Build Tools 36.0.0. 9.2.1 corrige un fallo de R8 de la 9.2.0. |
| Kotlin | Integrado en AGP 9 (2.3.10) | No se aplica `kotlin-android`. La versión del plugin Compose en el catálogo debe coincidir. |
| KSP / Hilt | 2.3.9 / 2.61 | AGP 9 exige KSP ≥ 2.3.6 y Hilt ≥ 2.59.2. Hilt 2.61 porque Readium 3.4.0 está compilado con Kotlin 2.4 y el procesador de Hilt 2.59.2 solo lee metadatos hasta 2.3. |
| Dependencias | Compose + Material 3, activity-compose, core-ktx, Hilt, Readium 3.4.0 (shared, streamer, navigator) y desugaring 2.1.5 | Aprobadas para la Fase 1 y aún sin añadir: Room 2.8.5, DataStore 1.3.0, lifecycle 2.11. WorkManager y Media3 propio, en su fase. |
| Permisos | Ninguno (sin INTERNET) | Privacidad y funcionamiento local. `ACCESS_NETWORK_STATE` y `WAKE_LOCK`, que añade Media3 vía Readium, se eliminan en el manifiesto con `tools:node="remove"`. |
| `allowBackup` / `dataExtractionRules` | `false` / excluir todo | Las copias de seguridad serán propias y controladas por la app. En Android 12+ `allowBackup` ya no impide la transferencia entre dispositivos; `res/xml/data_extraction_rules.xml` la bloquea junto con la nube. |
| Icono | Cuervo sobre un libro | Diseño aprobado (`docs/08-diseno.md`). |
| Letra de los títulos | Newsreader, incluida en la app | Licencia OFL, que permite distribuirla: `app/src/main/assets/licenses/`. Sin descargas ni Internet. |

## Verificación
- **2026-12-17:** APK de release 0.1.0 probado en un emulador limpio (API 37): importar con el selector y con Abrir con,
  leer, índice, ajustes, voz, notificación, temporizador, llamada simulada y datos conservados al reabrir.
- **2026-12-16:** compila (debug y release), lint sin errores y se ejecuta en emulador (API 37).
- Prototipo de Readium validado en emulador: ver `docs/05-propuesta-fase-1.md`, sección 5.
- Aún no hay pruebas automatizadas.
- No hay pruebas automatizadas: aún no existe lógica que probar.

## Pendientes
- Registrar la ejecución en emulador/dispositivo.
- Licencia del repositorio (por decidir).
- Fase 1: aprobar `docs/05-propuesta-fase-1.md` antes de implementar.

## Documentación
Contexto y requisitos en [`docs/`](docs/README.md); reglas de trabajo para Claude Code en [`CLAUDE.md`](CLAUDE.md).
