# Plan de la Fase 1: núcleo de lectura (2026-12-16)

Alcance (hoja de ruta, doc 03 §8): importar, abrir con Readium, ajustes visuales, posición persistente y lista mínima de libros.
Dependencias aprobadas en `05-propuesta-fase-1.md`; resultados del prototipo en su sección 5.

## Decisiones confirmadas por el usuario (2026-12-16)
| Tema | Decisión |
|---|---|
| Navegación | **Navigation 3** (`androidx.navigation3` 1.2.2) + `lifecycle-viewmodel-navigation3` 2.11.1 |
| Ubicación de los libros (RF-IMP-002) | **Ambas opciones desde la Fase 1**: almacenamiento privado o carpeta externa elegida por SAF |
| Duplicados (RF-IMP-005) | Detectar por SHA-256 del contenido y **conservar el existente**. "Sustituir" llega con las anotaciones |
| Portadas | **Sin biblioteca de imágenes**: se extraen con Readium al importar, se reducen y se guardan como JPEG privado |

## Decisiones técnicas tomadas (pequeñas y reversibles)
- Pila de navegación con `rememberSaveable` y un `Saver` propio, en lugar de `rememberNavBackStack`. Así se evita añadir el plugin de kotlinx.serialization solo para dos rutas. Se reconsiderará si las rutas crecen.
- Lector: `EpubNavigatorFragment` dentro de un `ReaderFragment` anfitrión, alojado en Compose con `AndroidFragment` (`fragment-compose` 1.9.2). Así se respeta la regla de Readium de fijar la `FragmentFactory` antes de `super.onCreate` (D-LEC-1).
- Posición: se guarda en Room el `Locator` completo en cada cambio de ubicación, desde un ámbito de corrutinas de la aplicación. Cumple RF-SYS-003: no depende de `onPause`.
- `core-ktx` sube de 1.17.0 a 1.19.0 para coincidir con lo que Readium ya resuelve.
- Importación en "Compartir" y "Abrir con" (RF-IMP-001): filtros de intent en `MainActivity`. El archivo se copia en el momento, porque el permiso de esas URI es temporal.

## Etapas (estado al 2026-12-16)
1. ✅ **Datos e importación**: Room (`books`), DataStore (ubicación), copia con hash, metadatos y portada, duplicados, resultado por archivo. Pruebas unitarias del hash y del escalado de portada; prueba instrumentada del DAO.
2. ✅ **Biblioteca mínima y navegación**: lista con portada, título, autor y progreso; estados vacío y de carga; botón Importar (selección múltiple); elección de ubicación; Compartir y Abrir con.
3. ✅ **Lector y posición**: abrir desde la biblioteca, guardar y restaurar el `Locator`, márgenes del contenedor y error si el archivo externo ya no es accesible.
4. ⏳ **Ajustes visuales** (RF-LECT-001, 005–010): DataStore + `EpubPreferences`. Antes de implementarla se revisarán con el usuario los puntos marcados como "Revisión necesaria" (justificación, fuentes importadas).

## Fuera de la Fase 1
Mover un libro entre ubicaciones y eliminar libros (RF-IMP-006): Fase 4. Reparación automática de EPUB (RF-IMP-004): en v1 solo se avisa y el original queda intacto (doc 03 §3). Cuadrícula, orden, filtros y colecciones: Fase 4.

## Verificación de las etapas 1-3 (emulador API 37, 2026-12-16)
- **Pruebas automáticas:** 8 unitarias (huella SHA-256, tamaño de portada) y 3 instrumentadas del DAO (búsqueda por huella, unicidad, posición). Todas pasan. Lint: 0 errores.
- **Importación (manual):** selección múltiple de 5 archivos (3 EPUB reales, 1 sintético y 1 archivo falso), con resultado por archivo y sin que el fallo detenga a los demás. Duplicado detectado y existente conservado. "Abrir con" y "Compartir" desde la app Archivos.
- **Carpeta externa:** el EPUB se copia en la carpeta elegida y se lee desde ahí. Si el archivo desaparece, se muestra un error y la app no se cierra.
- **Posición:** al reabrir, al rotar, tras dos muertes del proceso y al rotar después de ellas, el lector vuelve exactamente a la misma página (comparación píxel a píxel de capturas).
- **No probado:** dispositivo real, permiso de carpeta revocado por el usuario y archivos EPUB muy grandes.

## Lecciones sobre Readium (para no repetirlas)
- **`shouldApplyInsetsPadding = false`:** las barras del sistema se aplican en Compose. Si Readium también las aplica, lo hace después de la primera maquetación, el texto se repagina y la posición restaurada retrocede una página.
- **Márgenes:** se aplican antes de crear el WebView, con el padding de Compose. Si el tamaño cambia después, las columnas quedan desplazadas.
- **Estado guardado del navegador:** nunca se restaura. Puede ser antiguo y, tras la muerte del proceso, llega sin publicación y falla. Se recrea siempre desde `OpenBook.lastLocator`, que viene de Room.
- **Documento SAF inexistente:** el proveedor lanza `IllegalArgumentException` y Readium no la captura. `EpubOpener` la convierte en "no accesible".
- **Prueba de Compartir con adb:** `am start --grant-read-uri-permission` no concede permiso sobre `EXTRA_STREAM`. Hay que probar desde una app real.
