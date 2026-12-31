# Metanoia Atril

Aplicación Android nativa para leer y administrar libros EPUB. Local, privada y sin cuentas ni nube.
Nombre en el launcher: **Atril**.

> **Estado: Fases 1 (núcleo de lectura), 2 (lectura en voz alta), 3 (notas), 4 (biblioteca completa) y 7 (copias de
> seguridad) completas en código; Fase 5 (diccionario), sus 4 etapas hechas y probadas en el teléfono; Fase 6 (buscar en el libro, marcadores, «Mis marcadores» y colores propios), terminada; Fase 9 (estadísticas y metas), terminada; dos pruebas (355 y 356) esperan al 1 de enero.** APK actual: 0.3.71. Lo que falta probar en un teléfono real está en `docs/pruebas-telefono.md`.
> Funcionan la importación (selector, Compartir, Abrir con y la carpeta de Atril: `metanoia-atril`, con `libros` y `respaldos`),
> la biblioteca (ordenar, buscar, filtros, favoritos, colecciones, eliminar y reimportar, otra edición), el lector con la
> posición guardada y el panel de ajustes (14 temas, tipografía, márgenes, modo de lectura, orientación…), la lectura en
> voz alta, las notas (citas, editor con formato, etiquetas, búsqueda, papelera, resaltados en cinco colores y
> exportación a Markdown) y las copias de seguridad: manuales y automáticas, con los libros y con contraseña si se quiere.
> Planes, decisiones y limitaciones: `docs/06-plan-fase-1.md`, `docs/07-propuesta-fase-2.md`, `docs/10-plan-notas.md`,
> `docs/11-plan-fase-4.md`, `docs/12-plan-fase-7.md`, `docs/13-plan-fase-5.md`, `docs/14-plan-fase-6.md` y
> `docs/15-plan-fase-9.md`.

## Imágenes
Las aves y el icono que usa Atril ahora **están creados con inteligencia artificial y son provisionales**: se cambiarán
cuando una persona cree los definitivos.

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
│   ├── db/                Room: libros, sesiones de lectura, notas, resaltados, marcadores, etiquetas, colecciones, carpeta vinculada y marcas de lo borrado; copia previa a cada migración
│   ├── backup/            Copias de seguridad: el archivo ZIP, su sitio en `respaldos` y cómo se combinan al restaurar
│   ├── book/              Importación, archivos (EPUB y portadas), carpeta de Atril, búsqueda en `libros` y repositorio de libros
│   ├── bookmark/          Marcadores: guardar, editar y quitar
│   ├── highlight/         Resaltados: guardar, unir y quitar
│   ├── note/              Repositorio de notas, título automático, formato de cita y exportación
│   ├── reading/           Medición y registro de las sesiones de lectura, y las cuentas de Estadísticas
│   └── settings/          DataStore: ubicación de los libros, ajustes del lector, último intent externo
├── epub/                  EpubOpener: único punto que abre publicaciones con Readium
├── tts/                   Lectura en voz alta: control, servicio multimedia, voces y temporizador
└── ui/
    ├── navigation/        Navigation 3: rutas, pila y barra inferior (lateral en pantallas anchas)
    ├── folder/            Crear, elegir o recuperar la carpeta de Atril
    ├── library/           Biblioteca, colecciones y diálogos (importación, estado de lectura, carpeta)
    ├── notes/             Mis notas, detalle y editor de una nota, papelera
    ├── reader/            Lector: pantalla, panel de ajustes, hoja de selección, ViewModel, sesión y fragmento de Readium
    ├── saved/             Mis marcadores: las cintas y los resaltados de todos los libros
    ├── stats/             Estadísticas: el mes, el año y los libros terminados
    ├── settings/          Ajustes generales: tema, voces, letras, carpeta de Atril y copias de seguridad
    └── theme/             Tema Material 3, letra de la app, muestras de los temas y color de las aves
```
`app/schemas/` guarda los esquemas de Room versionados (base de las migraciones).

## Decisiones técnicas
| Tema | Decisión | Motivo |
|---|---|---|
| applicationId | `io.github.guscoria.metanoiaatril` (**provisional**) | Basado en el usuario de GitHub. No puede cambiar tras la primera publicación pública. |
| minSdk / targetSdk | 29 / 36 | Android 10 como mínimo. Target 36 es el exigido por Google Play desde 2026-08-31 (por si se usa algún día). |
| compileSdk | 37 | Compose 1.12 (BOM 2026.08.00) lo exige. |
| AGP / Gradle | 9.2.1 / 9.4.1 | Mínimos documentados: Gradle 9.4.1, JDK 17, Build Tools 36.0.0. 9.2.1 corrige un fallo de R8 de la 9.2.0. |
| Kotlin | Integrado en AGP 9 (2.3.10) | No se aplica `kotlin-android`. La versión del plugin Compose en el catálogo debe coincidir. |
| KSP / Hilt | 2.3.9 / 2.61 | AGP 9 exige KSP ≥ 2.3.6 y Hilt ≥ 2.59.2. Hilt 2.61 porque Readium 3.4.0 está compilado con Kotlin 2.4 y el procesador de Hilt 2.59.2 solo lee metadatos hasta 2.3. |
| Dependencias | Compose + Material 3, activity-compose, core-ktx, Hilt, Readium 3.4.0 (shared, streamer, navigator, navigator-media-tts), Room, DataStore, lifecycle, Navigation 3, fragment-compose, Media3 (session), jsoup (la versión que ya trae Readium) y desugaring | Aprobadas en su fase (`docs/05`, `docs/07`, `docs/13`). Versiones: `gradle/libs.versions.toml`. WorkManager, en su fase. |
| Permisos | Solo los de leer en voz alta en segundo plano: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` y `POST_NOTIFICATIONS` (`docs/07`). Sin `INTERNET` ni acceso global a los archivos | Privacidad y funcionamiento local. `ACCESS_NETWORK_STATE`, que añade Media3 vía Readium, se elimina en el manifiesto con `tools:node="remove"`. |
| `allowBackup` / `dataExtractionRules` | `false` / excluir todo | Las copias de seguridad serán propias y controladas por la app. En Android 12+ `allowBackup` ya no impide la transferencia entre dispositivos; `res/xml/data_extraction_rules.xml` la bloquea junto con la nube. |
| Icono | Cuervo sobre un libro (**provisional**, creado con IA) | Diseño aprobado (`docs/08-diseno.md`). |
| Letra de la app | «De Atril»: Newsreader en los títulos y la del sistema en lo demás; se cambia en Ajustes › Letra | Newsreader va incluida, con licencia OFL, que permite distribuirla: `app/src/main/assets/licenses/`. Las otras vienen en Readium o en Android. Sin descargas ni Internet. |

## Verificación
- **2026-12-17:** APK de release 0.1.0 probado en un emulador limpio (API 37): importar con el selector y con Abrir con,
  leer, índice, ajustes, voz, notificación, temporizador, llamada simulada y datos conservados al reabrir.
- **2026-12-16:** compila (debug y release), lint sin errores y se ejecuta en emulador (API 37).
- Prototipo de Readium validado en emulador: ver `docs/05-propuesta-fase-1.md`, sección 5.
- **2026-12-22:** 83 pruebas unitarias (JVM) y 33 instrumentadas (Room, ajustes del lector e importador, en
  `app/src/androidTest`) pasan; lint sin errores. `connectedDebugAndroidTest` desinstala la app y borra sus libros: para
  conservarlos, instala las dos APK con `adb install -r -t` y ejecútalas con `adb shell am instrument -w
  io.github.guscoria.metanoiaatril.test/androidx.test.runner.AndroidJUnitRunner`. La prueba del importador usa su
  propia carpeta y no toca los libros.
- Lo verificado en cada etapa está en el documento de su fase.

## Pendientes
- Prueba en un teléfono real: `docs/pruebas-telefono.md`.
- Licencia del repositorio: GPL-3.0, decidida el 2026-12-29; falta el archivo `LICENSE`.
- Aves e icono definitivos, creados por una persona.
- Siguiente fase: hoja de ruta en `docs/03-propuesta-v1-app-duradera.md`, sección 8.

## Documentación
Contexto y requisitos en [`docs/`](docs/README.md); reglas de trabajo para Claude Code en [`CLAUDE.md`](CLAUDE.md).
