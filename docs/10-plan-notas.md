# Plan de la Fase 3: notas (2026-12-17)

**Estado:** decisiones N-1 a N-5 aprobadas por el usuario (2026-12-17). Decisiones N-6 a N-10 aprobadas. Etapas 1, 2 y 3 implementadas; etapa 4 pendiente. Requisitos: RF-NOT y RF-SEL (`01`). Diseño: `diseno/atril-aves.html` con los cambios de `08-diseno.md`.

## Etapas
| Etapa | Contenido |
|---|---|
| 1. Guardar una cita | Seleccionar texto, crear la nota, verla en Mis notas y volver a su página. Barra inferior |
| 2. Escribir | Texto propio con formato, título editable, guardado automático, notas de capítulo y notas sin libro. Requiere elegir el editor (D-NOT-1) |
| 3. Organizar | Etiquetas, búsqueda, vista por libro, selección múltiple y papelera |
| 4. Resaltados y exportar | Resaltado básico, convertirlo en nota y exportar a Markdown |

Importar Markdown (RF-NOT-022) sigue para una versión posterior (`03`, §3).

## Etapa 1: alcance
**Lector**
- Al seleccionar texto se abre la hoja propia con Copiar, Copiar como cita (RF-SEL-002), Otra app y Crear nota. La selección y la página se conservan (RF-SEL-001).
- "Crear nota" la guarda y muestra el aviso del halcón, "Guardada en Mis notas", con "Ver".
- Un fragmento de más de 5000 caracteres no se guarda y se explica por qué (RF-NOT-008).

**Mis notas**
- Fichas de la más reciente a la más antigua: libro, autor, capítulo, cita, página y fecha. Siguen el tema elegido.
- Detalle de la nota con lo que pide RF-NOT-016, "Ir a la página", compartir y eliminar con "Deshacer".
- Pantalla vacía con el halcón.
- Si el libro ya no está, la nota se puede leer, pero no abre la página y se muestra como libro no disponible (RF-NOT-017).

**Barra inferior:** Biblioteca, Notas y Ajustes; en tableta, lateral. Marcadores se añadirá en la Fase 6. Sustituye al botón de Ajustes de la biblioteca.

**Fuera de la etapa 1:** escribir texto, etiquetas, búsqueda, pantalla de la papelera y resaltar.

## Decisiones aprobadas
| ID | Asunto | Recomendación |
|---|---|---|
| N-1 | **Choque con la especificación.** RF-NOT-010 abre el teclado al crear una nota; en la maqueta, la cita se guarda sin escribir nada | La maqueta: leer no se interrumpe. El teclado se abrirá al pulsar "Añadir un texto" o "Nueva nota" |
| N-2 | Acciones que aún no existen (Diccionario y Resaltar) | No mostrarlas hasta que funcionen |
| N-3 | "Otra app" estaba prevista para la Fase 5 | Adelantarla: la hoja propia sustituye al menú de Android, donde hoy aparece WordReference, y sin ella se perdería |
| N-4 | Eliminar antes de que exista la papelera | Marcar la nota como eliminada, con "Deshacer". Aparecerá en la papelera en la etapa 3 y hasta entonces no se borra nada definitivamente |
| N-5 | El título automático de una cita repite sus primeras palabras | Guardarlo, pero no mostrarlo en la ficha. Servirá para la papelera, la búsqueda y la exportación |

## Datos
Tabla `notes` (base de datos, versión 6, con migración automática; la versión 7 añade la asociación actual, ver etapa 2):
- Identificador estable (UUID), como piden las copias de seguridad (`03`, §5).
- Libro por su huella, más una copia del título, el autor y el capítulo, para que la nota sobreviva al libro (RF-NOT-017).
- Cita, ubicación completa de Readium y página.
- Título, texto propio (vacío en esta etapa), fechas de creación, modificación y eliminación.

Sin bibliotecas ni permisos nuevos. El manifiesto declara la consulta de apps que aceptan texto (`ACTION_PROCESS_TEXT`).

## Riesgo principal
Readium deja sustituir el menú de selección (`selectionActionModeCallback`) y da el texto elegido (`currentSelection`), pero no está comprobado que la selección siga viva con una hoja propia abierta, ni cómo se mueven los tiradores. **Es lo primero que se prueba.** Si falla, la alternativa es el menú flotante de Android con nuestras acciones: misma función, distinto aspecto. Se consultaría antes de cambiar.

## Orden de trabajo
1. Prototipo de la selección en el emulador, con los libros reales, en modo paginado y continuo.
2. Tabla, título automático y formato de la cita, con pruebas.
3. Hoja de acciones y aviso en el lector.
4. Mis notas, detalle y vuelta a la página.
5. Barra inferior y lateral.
6. Verificación: girar, cierre forzado, voz en marcha, temas claro y oscuro, letra grande y migración con datos reales.

## Etapa 1: resultado (2026-12-17)
Implementada como está descrita arriba, con estos detalles:
- **Selección:** la prueba de riesgo salió bien. Readium acepta un menú vacío: Android no muestra su barra, la selección y sus tiradores siguen funcionando, y la hoja propia lee el texto exacto. No hizo falta el plan B.
- **Color de la selección:** era ilegible en los temas oscuros (texto claro sobre azul claro). Ahora es fijo para todos los temas: el azul de Tinta azul (`#CFDDEC`) con texto oscuro.
- **Otra app:** el selector de Android abría directamente la única app disponible, y el texto salía sin elegirla. Se sustituyó por una lista propia, que aparece aunque haya una sola app y no envía nada al cancelar.
- **Detalle de la nota:** no muestra el título ni la fecha de modificación, que en esta etapa repetirían la cita y la fecha de creación. Llegarán con la edición (etapa 2).
- **Eliminar** solo desde el detalle (la selección múltiple es de la etapa 3). El aviso "Nota eliminada" con Deshacer aparece en la pantalla a la que se vuelve.
- **Ir a la página** abre el libro en la cita. Si la nota se abrió desde el lector, ese lector se sustituye: nunca hay dos abiertos.
- Base de datos, versión 6 (tabla `notes`), con migración automática.

**Verificación:** pruebas unitarias del título y del formato de la cita, y de las rutas al restaurarse. Prueba instrumentada de la tabla. En emulador (API 37), con los libros reales y la base migrada desde la versión 5: biblioteca y notas vacías, crear una nota, aviso con "Ver", detalle, ir a la página, eliminar y deshacer, lista de apps, Atrás con selección, horizontal con barra lateral y restauración tras la muerte del proceso.
**Sin probar:** un teléfono real (incluida la lista con WordReference), el modo continuo con selección, una selección de más de 5000 caracteres en pantalla (cubierta solo por el código) y TalkBack.

## Etapa 2: editor (2026-12-17)
**Decisión del usuario:** editor propio sobre el `EditText` de Android, sin bibliotecas (D-NOT-1). compose-rich-editor se descartó porque no admite citas, uno de los seis formatos de RF-NOT-009.

**Prueba superada (emulador, API 37):** escribir con los seis formatos, salir, volver a abrir y cerrar la app a la fuerza tras escribir. Se guarda y se recupera igual.
- Markdown: `**negrita**`, `*cursiva*`, `<u>subrayado</u>` (D-NOT-3, opción A), `- `, `1. ` y `> `. Lo lee y escribe `data/note/NoteMarkdown.kt`, con pruebas unitarias.
- Límite de 500 caracteres visibles, sin contar las marcas (D-NOT-4, opción A).
- Al pegar, siempre sin formato (D-NOT-2).
- Guardado automático a los 0,6 s de dejar de escribir y al salir de la pantalla o de la app.
- Intro en un elemento de lista vacío termina la lista. Los números de las listas se calculan al dibujar.
- Los párrafos vacíos no se conservan (Markdown no los tiene).

**Corregido:** el título automático no seguía RF-NOT-007. Ahora son las primeras ocho palabras, hasta 50 caracteres, sin cortar palabras ni añadir "…".

**Segunda parte (2026-12-17):**
- **Nueva nota** en Mis notas (botón flotante): nota sin libro. En el lector, botón "Nueva nota" en la barra: nota del capítulo actual, con la página para volver a ella (RF-NOT-003).
- Al crear, el teclado se abre con el cursor al inicio del texto (RF-NOT-010). Al girar o volver no se abre de nuevo.
- **Deshacer y rehacer** en la barra de formato, solo mientras la nota está abierta. Cada paso es una racha de escritura (se corta tras 1 s de pausa, con Intro o al cambiar el formato). Hasta 100 pasos.
- **Título editable**, hasta 50 caracteres (lo pegado de más se recorta). Si no tiene, el automático se genera **al cerrar la nota**, con todo lo escrito: generarlo al guardar dejaba como título lo escrito hasta la primera pausa.
- Una nota nueva que se cierra sin escribir nada se descarta (no va a la papelera: no hay nada que conservar).
- La ficha muestra el título solo si no es el automático: repetiría el principio de la cita o del texto (como N-5).
- El detalle muestra "Editada: fecha" si se modificó más de un minuto después de crearse.

**Asociación con libro y capítulo (2026-12-17, aprobada por el usuario):**
- Base de datos, **versión 7**: las columnas de libro, capítulo, cita y página son la **ubicación original** y no cambian nunca. Las nuevas `linked_*` guardan la **asociación actual** (RF-NOT-006). La migración copia la original en la actual en las notas existentes.
- En el detalle: "Asociar a un libro" (nota sin libro) o "Cambiar libro o capítulo" y "Quitar libro". Se elige el libro de la biblioteca y después un capítulo de su índice, o "Sin capítulo". Una nota nueva de Mis notas se asocia así (RF-NOT-004).
- Asociada a otro libro o a ninguno, el detalle muestra "Original: libro · capítulo" y la ficha deja de mostrar la página.
- "Ir al capítulo" si se eligió un capítulo; "Ir a la página" si sigue en su libro original. Abrir el libro así mueve su última posición, como ya hacía "Ir a la página".
- Cambiar la asociación no cambia la fecha de modificación (RF-NOT-010 solo la liga al título y al texto).
- El tipo de nota (RF-NOT-002) se reconoce por lo que muestra: cita, libro o ninguno de los dos.

Etapa 2 completa.

## Etapa 3: organizar (2026-12-17)
**Orden:** 3a papelera, 3b etiquetas, 3c vista por libro y búsqueda, 3d selección múltiple.

### 3a. Papelera: implementada
Como pide RF-NOT-019:
- Icono de papelera en Mis notas. Lista de la eliminada más reciente a la más antigua, con "Se eliminará definitivamente: fecha", sin cuenta atrás.
- Al abrir una nota de la papelera, solo se lee: no se editan ni el texto ni el título, ni la asociación. Tiene "Restaurar" y "Eliminar".
- "Vaciar" pide confirmación. **Decisión propia:** eliminar una sola nota también la pide, porque es definitivo.
- Al restaurar vuelve con su asociación: eliminar no la toca.
- A los 30 días se borran sin avisar. Se comprueba al abrir Mis notas o la papelera; no hace falta un trabajo en segundo plano, porque solo se ven ahí.
- La restauración múltiple llegará con la selección múltiple (3d).

### Decisiones aprobadas (2026-12-17)
| ID | Asunto | Propuesta |
|---|---|---|
| N-6 | **Búsqueda.** La especificación la da por hecha (RF-NOT-021 exporta "resultados de una búsqueda o filtro"), pero no dice en qué busca | Buscar en título, texto propio, cita, libro, autor, capítulo y etiquetas, sin distinguir mayúsculas ni acentos. Filtro por etiqueta, combinable con la búsqueda |
| N-7 | **Choque con RF-NOT-016.** Las notas de capítulo deben abrir el inicio del capítulo **sin modificar el progreso de lectura**. Hoy abren la página donde se crearon y mueven la última posición del libro | Corregirlo: abrir el inicio del capítulo en un modo de consulta que no guarda la posición. Aplicar lo mismo a "Ir a la página" de las citas, aunque la especificación no lo pide: saltar a una cita antigua tampoco debería perder dónde ibas |
| N-8 | **Etiquetas** (RF-NOT-013/014): dónde se ponen y se administran | En el detalle, fila de etiquetas con "Etiquetas" que abre la lista (alfabética, con casillas) y un campo para crear una nueva. Administración (eliminar con Deshacer) desde el icono de etiquetas de Mis notas, que también filtra. No hay renombrar: no lo pide la especificación |
| N-9 | **Vista por libro** (RF-NOT-015) | "Recientes / Por libro" en el menú de Mis notas. Libros por título y, dentro, por capítulo y página, como en la maqueta. Grupos "Libros no disponibles" y "Sin libro" al final |
| N-10 | **Selección múltiple** (RF-NOT-020) | Mantener pulsada una ficha. Acciones: etiquetar (Agregar / Reemplazar), quitar etiquetas y enviar a la papelera. Exportar llega en la etapa 4. En la papelera: restaurar y eliminar varias |

### N-7. Abrir desde una nota: implementado
- Abrir un libro desde una nota ("Ir a la página", "Ir al capítulo") no guarda la posición ni marca el libro como terminado: al volver a abrirlo desde la biblioteca sigue donde ibas. El tiempo de lectura sí cuenta.
- Las notas de capítulo sin cita abren el inicio de su capítulo. **Atajo:** se toma el inicio del archivo del EPUB donde se creó la nota, que es el capítulo en casi todos los libros. Si un capítulo ocupa varios archivos, abre el archivo de la nota.

### 3b. Etiquetas: implementada
- Base de datos v8: tablas `tags` (nombre y clave normalizada única) y `note_tags`. Al borrar una nota definitivamente se borran sus etiquetas puestas, pero la etiqueta queda (RF-NOT-013).
- Normalización (RF-NOT-014): sin espacios al principio ni al final, uno solo entre palabras; la clave no distingue mayúsculas. Hasta 20 caracteres.
- En el detalle, botón "Etiquetas": lista alfabética con casillas y un campo para crear una. Cada cambio se guarda al momento y no cambia la fecha de modificación, igual que la asociación. En la papelera solo se ven.
- Fichas y detalle muestran las etiquetas en orden alfabético, con las reglas del idioma.
- Icono de etiquetas en Mis notas: hoja con cada etiqueta y cuántas notas fuera de la papelera la llevan. Tocarla filtra (se quita con la ✕ del filtro); el icono de papelera la elimina con "Deshacer", que devuelve también sus asociaciones.

### 3c. Búsqueda y vista por libro: implementada
- **Búsqueda (N-6):** con la lupa de Mis notas. Filtra al escribir y busca en título, texto, cita, libro, autor y capítulo (los actuales y los originales) y etiquetas, sin distinguir mayúsculas ni acentos. Con varias palabras, la nota debe contenerlas todas. Se combina con el filtro por etiqueta. La flecha o "atrás" cierran la búsqueda y la borran.
- **Vista por libro (N-9):** en el menú ⋮, "Recientes" o "Por libro". Libros por título y, dentro, capítulos en el orden de sus páginas, con las notas de cada capítulo por página. Las notas sin página (asociadas a mano a otro libro) van al final de su capítulo. Después, "Libros no disponibles" (cada ficha conserva el título guardado) y "Sin libro", de la más reciente a la más antigua. En la sección de un libro las fichas no repiten su cabecera.
- La vista elegida no se guarda al cerrar la app: no lo pide la especificación.

### 3d. Selección múltiple: implementada (etapa 3 terminada)
- Mantener pulsada una ficha empieza la selección; luego cada toque marca o desmarca. La ✕ o "atrás" la terminan. La ficha elegida lleva borde de color y lo anuncia TalkBack.
- En Mis notas (RF-NOT-020): **Etiquetar** (Agregar o Reemplazar, con las etiquetas existentes y un campo para crear una), **Quitar etiquetas** (solo se ofrecen las que tiene alguna de las elegidas) y **Eliminar**, que las envía a la papelera con "N notas eliminadas" y Deshacer. No hay cambio de asociación en bloque, como pide la especificación.
- En la papelera: **Restaurar** (vuelven con sus asociaciones, sin revisión) y **Eliminar** definitivamente, con confirmación.
- Solo cuenta lo que se ve: si la búsqueda o el filtro ocultan una nota elegida, no se le aplica la acción.
- Reemplazar exige elegir al menos una etiqueta: dejar una nota sin ninguna ya lo hace "Quitar etiquetas".

**Para la Fase 4 (eliminar libros):** RF-NOT-017 pide quitar la asociación activa al eliminar un libro, y RF-NOT-018 no permite reasociar al reimportar sin permiso. Hoy la asociación se conserva y un libro reimportado (misma huella) se reconectaría solo. Además, una nota cuyo libro se eliminó no debe confundirse con una desvinculada por el usuario. Hay que resolverlo cuando exista la eliminación de libros.
