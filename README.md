# Metanoia Atril

Aplicación Android nativa para leer y administrar libros EPUB. Local, privada y sin cuentas ni nube.
Nombre en el launcher: **Atril**.

> **Estado: Fase 0 (cimientos) cerrada.** Solo hay una pantalla provisional. La funcionalidad se definirá con la
> Especificación Funcional Maestra. La primera compilación fue correcta, según el desarrollador (ver "Verificación").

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

## Estructura
```
app/src/main/java/io/github/guscoria/metanoiaatril/
├── MetanoiaAtrilApp.kt   Application (punto de entrada de Hilt)
├── MainActivity.kt       Solo aloja la UI
└── ui/                   Tema M3 y pantallas
```
Los paquetes `data/`, `domain/`, `service/`, `worker/` y `di/` se crearán cuando tengan código real,
para no dejar paquetes vacíos. Responsabilidades previstas: `data` (persistencia), `domain` (modelos y
casos de uso), `service` (EPUB, TTS, diccionarios), `worker` (segundo plano), `di` (módulos Hilt).
Podrán reorganizarse al recibir la especificación maestra.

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
| Icono | Provisional | A reemplazar por el definitivo. |

## Verificación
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
