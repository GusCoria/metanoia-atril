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
4. ✅ **Ajustes visuales** (RF-LECT-001, 004–010): panel con tres pestañas, ocho temas, barra de controles que se muestra u oculta con un toque central, orientación, pantalla encendida, modo sin distracciones y teclas de volumen. Ajustes globales en DataStore.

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

## Decisiones de la etapa 4 (confirmadas por el usuario el 2026-12-17)
- **Justificación:** es una opción del panel (modifica RF-LECT-008).
- **Temas:** ocho: Claro, Oscuro, Sepia, Negro puro, Papel crema, Gris pizarra, Verde descanso y Nocturno ámbar.
- **Ajustes añadidos:** estilos del libro, sangría y espaciado de letras y palabras, columnas, orientación y teclas de volumen.
- **Modo de lectura y orientación:** los dos están en el panel.
- **Fuentes TTF/OTF:** se posponen a una fase posterior.

## Propuestas aplicadas en la etapa 4 (revisables)
- **Modo sin distracciones** (RF-LECT-009 no lo define): el libro se abre sin controles y, al ocultarlos, también se ocultan las barras del sistema. Un deslizamiento desde el borde las muestra temporalmente.
- **Ajustes de texto y estilos del libro:** al cambiar interlineado, espaciados, sangría, justificación o guionado se desactivan los "Estilos del libro", porque Readium solo los aplica así.
- **Deslizadores:** el valor se aplica al soltar, no en cada movimiento, porque cada cambio repagina el libro.

## Verificación de la etapa 4 (emulador API 37, 2026-12-17)
- **Pruebas automáticas:** 18 en total. Son 10 unitarias (más 2 de la regla de estilos del libro) y 8 instrumentadas (más 5 de la traducción de ajustes a Readium, que necesita Android real). Todas pasan. Lint: 0 errores.
- **A mano:**
  - Los tres pestañas del panel, que siempre abre en "Texto".
  - Tema (Nocturno ámbar, Sepia y Gris pizarra), tamaño de letra y márgenes, sin perder la página.
  - Modo continuo, pantalla encendida (`FLAG_KEEP_SCREEN_ON`), teclas de volumen, bloqueo en horizontal y modo sin distracciones.
  - Los ajustes persisten tras un cierre forzado.
  - Regresión de la posición: rotar, dos muertes del proceso, rotar y reabrir dan la misma página, comprobada píxel a píxel y con la app en primer plano en cada paso.

## Limitaciones conocidas
- **Dos columnas:** ReadiumCSS solo las permite con 60em de ancho o más (unos 960 px CSS). En un móvil normal se queda en una columna aunque se elija "Dos"; el panel lo explica.
- **Teclas de volumen en modo continuo:** saltan al capítulo siguiente o anterior en lugar de desplazar una pantalla, porque así interpreta Readium "avanzar" en ese modo.
- **Bordes en modo continuo** (decisión del usuario, 2026-12-18): tocar los bordes no pasa de página; se cambia deslizando. En paginado siguen funcionando.
- **Panel de ajustes en horizontal** (2026-12-18): aparece a la derecha, con toda la altura y la mitad del ancho (máximo 560 dp).
- **Barra de controles:** cuando está visible, tapa la primera línea del texto, porque es una superposición. Desaparece con un toque central.

## Más lecciones sobre Readium
- **Margen interno:** `pageMargins` no debe ser 0. Es la separación entre columnas; sin ella, el contenido que desborda una página (por ejemplo, una tabla ancha) asoma en la siguiente. Los márgenes de la app se suman a ese margen interno.
- **Cambio de tamaño del área de lectura** (márgenes, ventana múltiple): Readium deja las columnas desalineadas. Se recrea el navegador en la ubicación anterior, igual que al rotar.
- **Pruebas JVM:** los tipos de preferencias de Readium usan `android.graphics.Color` al cargarse, así que sus pruebas tienen que ser instrumentadas.
- **`connectedDebugAndroidTest` desinstala la app** (y sus datos) al terminar. Las pruebas manuales que vengan después deben reinstalarla y comprobar que la app está en primer plano.

## Corrección fuera del lector
- **Atril dentro de otra app (0.3.63):** Telegram abre los archivos con `startActivityForResult`; Android ignora entonces `singleTask` y crea un segundo Atril en la ventana de Telegram. Si `MainActivity` no es la raíz de su ventana, se cierra y reenvía el intent a la propia, con el permiso sobre el archivo. En ese orden: al revés, Android 10 perdía el libro si Atril estaba cerrado. Probado en Android 10 y 17 con una app mínima que abre archivos igual que Telegram.
- **Intent de Compartir repetido:** tras una actualización o un cierre forzado, Android recrea la actividad con el intent que abrió la tarea (un Compartir antiguo) y el libro se volvía a importar. `HandledIntents` recuerda en DataStore la firma del último intent externo procesado.

## Mejoras del lector tras la revisión (2026-12-17, pedidas por el usuario)
- **Pie del lector**, siempre visible salvo en modo sin distracciones (allí acompaña a los controles). Muestra "Pág. 17 de 714 · I 7/16", el porcentaje y una barra de progreso del libro.
  - **Páginas del libro:** las posiciones de Readium, unos 1024 caracteres; no cambian con la letra.
  - **Capítulo:** el título según la tabla de contenidos y sus pantallas reales (solo en modo paginado).
- **Gesto para abrir el panel**, perpendicular al paso de página: hacia arriba en modo paginado. **Corregido (2026-12-17):** en continuo se retiró, porque deslizar hacia un lado también pasa de capítulo; allí el panel se abre con "Aa".
- **Mover la barra de progreso** (pedido el 2026-12-17): opción del panel, en Pantalla, apagada de inicio. Se mantiene pulsada dos segundos y se arrastra; una etiqueta muestra el capítulo, la página y el porcentaje, y al soltar se va allí. Con la opción activa la barra va encima del texto del pie, porque Android reserva la franja inferior para sus gestos.
- **Panel flotante:** tarjeta redondeada de como máximo el 45 % de la ventana y sin oscurecer el libro, para ver cada cambio al momento. Se cierra tocando fuera, con Volver, deslizando el asa hacia abajo o con "Cerrar".
- **Posición al cambiar ajustes:** Readium conserva la fracción de la página, que tras repaginar apunta a otro texto (medido: hasta unos 3500 caracteres de desvío). Se ancla al primer texto visible y se vuelve a él tras repaginar. Hasta la 0.3.41 se anclaba a su párrafo, que podía empezar en la página anterior: cada ajuste retrocedía hasta una página. Desde la 0.3.42 se conserva el mismo texto mientras no se pase de página, así que varios ajustes seguidos no se acumulan. Ese texto queda siempre en la página, no necesariamente en la primera línea.
  - **Shortcut:** la espera es fija (400 ms) hasta que Readium repagina.
