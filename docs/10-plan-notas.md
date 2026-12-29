# Plan de la Fase 3: notas (2026-12-17)

**Estado:** decisiones N-1 a N-5 aprobadas por el usuario (2026-12-17). Decisiones N-6 a N-10 aprobadas. Etapas 1 a 4 implementadas y verificadas en el emulador (N-11 a N-20 aprobadas): **Fase 3 terminada** (2026-12-17). Pendiente: la prueba en un teléfono real con el APK 0.2.0 (abajo). Requisitos: RF-NOT y RF-SEL (`01`). Diseño: `diseno/atril-aves.html` con los cambios de `08-diseno.md`.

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

**Asociación con libro y capítulo (2026-12-17, aprobada por el usuario; desde la 0.3.30, cambiar y quitar solo valen para las notas creadas en Mis notas: última sección):**
- Base de datos, **versión 7**: las columnas de libro, capítulo, cita y página son la **ubicación original** y no cambian nunca. Las nuevas `linked_*` guardan la **asociación actual** (RF-NOT-006). La migración copia la original en la actual en las notas existentes.
- En el menú ⋮ del detalle (desde el 2026-12-18): "Asociar a un libro" (nota sin libro) o "Cambiar libro o capítulo" y "Quitar libro". Se elige el libro de la biblioteca y después un capítulo de su índice, o "Sin capítulo". Una nota nueva de Mis notas se asocia así (RF-NOT-004).
- Asociada a otro libro o a ninguno, el detalle muestra "Original: libro · capítulo" y la ficha deja de mostrar la página.
- "Ir al capítulo" si se eligió un capítulo; "Ir a la página" si sigue en su libro original. Abrir el libro así mueve su última posición, como ya hacía "Ir a la página".
- Cambiar la asociación no cambia la fecha de modificación (RF-NOT-010 solo la liga al título y al texto).
- El tipo de nota (RF-NOT-002) se reconoce por lo que muestra: cita, libro o ninguno de los dos.

Etapa 2 completa.

## Etapa 3: organizar (2026-12-17)
**Orden:** 3a papelera, 3b etiquetas, 3c vista por libro y búsqueda, 3d selección múltiple.

### 3a. Papelera: implementada
Como pide RF-NOT-019:
- Papelera en el menú ⋮ de Mis notas (desde el 2026-12-18; antes, un icono). Lista de la eliminada más reciente a la más antigua, con "Se eliminará definitivamente: fecha", sin cuenta atrás.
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

## Etapa 4: resaltados y exportar (plan, 2026-12-17)
**Requisitos:** RF-NOT-003 y RF-NOT-005 (nota desde un resaltado), RF-MAR-003/004/008/010 (color, cambio de color, eliminar con deshacer, conversión) y RF-NOT-021 (exportar). `03` adelantó el "resaltado básico" a la Fase 3 y fijó que los resaltados se pueden superponer, sin recorte.

**Fuera de la etapa:** la sección Mis marcadores (lista de resaltados, búsqueda, filtros por color, selección múltiple), los marcadores y los colores personalizados, en la Fase 6. Importar Markdown (RF-NOT-022), versión posterior.

### Qué se hará
- **Resaltar desde el lector**, como la maqueta: en la hoja de selección, "Resaltar" y una fila con los cinco colores. Los resaltados se ven en el libro, en modo paginado y continuo, junto con el de la voz.
- **Tocar un resaltado** abre la hoja "Resaltado": cambiar el color, "Convertir en nota" y "Eliminar resaltado" con Deshacer unos segundos (RF-MAR-008).
- **Nota desde un resaltado** (RF-NOT-005): cita, ubicación y color del resaltado. Nota y resaltado son independientes: borrar uno no borra el otro (RF-MAR-010).
- **Exportar a Markdown** (RF-NOT-021): una nota, las seleccionadas o las que se ven (todas, o el resultado de la búsqueda y el filtro, en el orden de la vista), compartidas como archivo `.md`.

### Datos
Base de datos v9, solo añade: tabla `highlights` (UUID, huella del libro, ubicación de Readium, texto, color, capítulo, página, fechas de creación y modificación) y, en `notes`, el resaltado de origen y su color. Sin bibliotecas nuevas. Compartir un archivo requiere declarar un `FileProvider` de AndroidX, que ya está en el proyecto: no pide permisos.

### Decisiones aprobadas (2026-12-17)
| ID | Asunto | Propuesta |
|---|---|---|
| N-11 | **Colores** (pendiente n.º 3 de `08`) | Amarillo, verde, azul, rosa y naranja, los de la maqueta, iguales en todos los temas. Los colores personalizados (RF-MAR-003), en la Fase 6 con Mis marcadores, donde se administran |
| N-12 | **Cómo se resalta** | Tocar un color de la fila resalta en ese color. "Resaltar" usa el último color elegido (al principio, amarillo). La hoja se cierra y la selección se quita |
| N-13 | **Resaltado ya convertido** | Su hoja muestra "Ver nota" en lugar de "Convertir en nota", para no crear copias sin querer. Si esa nota se borra, vuelve a ofrecer "Convertir en nota" |
| N-14 | **Color en la nota** | La cita de una nota que viene de un resaltado lleva una barra de su color, en la ficha y en el detalle. Cambiar después el color del resaltado no cambia el de la nota: la especificación dice que la nota "mantendrá" el color, y es independiente |
| N-15 | **Formato del archivo** | Ver el ejemplo de abajo. Fechas como `2026-12-17 10:30`, que se leen bien y servirán para importar. Los datos de cada nota en una lista con nombres en español. El índice enlaza a los encabezados; algunos editores no siguen esos enlaces, pero el texto se lee igual |
| N-16 | **Dónde se exporta** | Detalle de la nota: "Exportar" en el menú (se mantiene "Compartir", que envía texto para mensajería). Selección múltiple: "Exportar". Mis notas: "Exportar estas notas" en el menú ⋮, que exporta lo que se ve. La papelera no se exporta |

**Ejemplo (varias notas):**
```markdown
- [El secreto de una buena vejez](#el-secreto-de-una-buena-vejez)
- [Ideas sobre la soledad](#ideas-sobre-la-soledad)

## El secreto de una buena vejez

> El secreto de una buena vejez no es otra cosa que un pacto honrado con la soledad.

Mi texto, con **negrita** y *cursiva*.

* Libro: Cien años de soledad
* Autor: Gabriel García Márquez
* Capítulo: I
* Página: 12
* Etiquetas: soledad, vejez
* Creada: 2026-12-17 10:30
* Modificada: 2026-12-18 09:12

## Ideas sobre la soledad
…
```
Los datos van con `*` y no con `-` (cambio del 2026-12-17, al implementarlo): si el texto termina en una lista, Markdown uniría las dos listas si llevaran el mismo signo. Una sola nota empieza en `# Título` y no lleva índice. Los campos vacíos se omiten. Si la nota se asoció después a otro libro, se añade "Original: libro · capítulo". El archivo se llama como la nota, o `notas.md` si son varias.

### Riesgo principal y orden
El riesgo es el toque sobre un resaltado: el lector ya usa los toques para pasar página y mostrar los controles, y hay que comprobar que tocar un resaltado no haga también eso. Se prueba primero.
1. Prototipo: dibujar y tocar un resaltado en el emulador, en modo paginado y continuo.
2. Tabla, resaltar desde la hoja de selección y mostrar los resaltados.
3. Hoja "Resaltado": color, eliminar con Deshacer, convertir en nota y color en la nota.
4. Exportar: generar el Markdown (con pruebas) y compartir el archivo.
5. Verificación: girar, voz en marcha encima de un resaltado, temas claro y oscuro, migración con datos reales.

### Decisiones del paso 3 (2026-12-17)
| # | Tema | Decisión |
|---|---|---|
| N-17 | **Seleccionar texto ya resaltado** | Si la selección cae entera dentro de un resaltado, tocar un color o "Resaltar" cambia el color de ese resaltado en lugar de crear otro. **Cambia lo que fijó `03`** ("superposición permitida"): solo se crea un resaltado encima si la selección se sale del existente. Si varios la contienen, se cambia el de más arriba (el más reciente) |
| N-19 | **Resaltar un pasaje que sigue en la página siguiente** | Readium solo deja seleccionar lo que se ve en pantalla, en paginado y en continuo (no es de Atril: pasaba antes de la etapa 4). Solución: si se resalta en el **mismo color** un fragmento que va justo antes o justo después de un resaltado (solo espacios o puntuación en medio), se une con él en un solo resaltado, que conserva su id y su nota. Comprobado en el emulador: Readium lo dibuja en las dos páginas y tras un cambio de párrafo |
| N-20 | **Resaltados más visibles** (2026-12-17, tras la verificación) | Al 30 % de opacidad de Readium el azul apenas se veía en Tinta azul (claro y noche). El usuario eligió, tras ver la comparación en el emulador: opacidad al **45 %** para todos los resaltados (también la frase que lee la voz, que usa el mismo estilo) y el azul pasa a **"azul vivo" `#5E9EE6`**. La base de datos v10 cambia al nuevo azul los resaltados y las notas que tenían el anterior (`#9CC7EC`), y el último color usado se traduce al leerlo |
| N-18 | **Mover un resaltado** (ampliarlo o acortarlo) | No hay acción propia: se elimina (con Deshacer) y se vuelve a resaltar. "Ajustar" con tiradores queda como **propuesta** para la Fase 6, con Mis marcadores: Readium no permite poner una selección desde la app |

### Verificación de la etapa 4 (2026-12-17)
En el emulador, con El idiota:
- **Migración con datos reales:** copias del mismo día en v8 y en v4 pasan a v9 sin perder filas y la app abre sin errores.
- **Girar:** con el panel de un resaltado abierto, el panel seguía abierto en el lugar de antes, aunque el texto se había reacomodado. Corregido: se cierra al girar, igual que la selección. En horizontal, la hoja de selección no tapa lo seleccionado.
- **Voz en marcha:** "Elegir frase" sobre un resaltado elige la frase y no abre el panel; la frase leída y el resaltado se ven a la vez. Con la voz sonando, tocar un resaltado abre su panel.
- **Temas:** en Nogal (claro) y Lacre noche (oscuro) se distinguen los cinco colores. En el claro, el azul era el más tenue: se corrigió con N-20.
- **No probado:** modo continuo en horizontal y un teléfono real.

### Prueba en el teléfono (APK 0.2.0)
Lo que el emulador no garantiza. Al instalar la 0.2.0 sobre la 0.1.0, la base de datos pasa de la versión 2 a la 10.
- [ ] Actualizar sobre la 0.1.0: se conservan los libros, la posición de lectura y los ajustes.
- [ ] Seleccionar texto con el dedo, ampliar la selección con los tiradores y resaltar. El panel no tapa lo seleccionado.
- [ ] Tocar un resaltado: se abre su panel y no pasa de página.
- [ ] Los cinco colores se distinguen en el tema que se usa a diario, de día y de noche.
- [ ] Crear una nota, escribir con formato y volver a la página desde la nota.
- [ ] Exportar una nota y abrir el .md en otra app (por ejemplo, un editor de Markdown o el gestor de archivos).

### Prototipo del toque: resultado (2026-12-17)
Resaltado fijo de prueba con las decoraciones de Readium (`applyDecorations` y `addDecorationListener`), en el emulador con El idiota:
- **Paginado:** tocar el resaltado, en el centro o en los bordes, solo lo avisa. No pasa página ni muestra u oculta los controles. Un toque fuera del resaltado sigue funcionando igual.
- **Continuo:** igual.
- Se puede seleccionar texto encima de un resaltado y sale la hoja de selección: los resaltados superpuestos son posibles.
- Readium avisa del toque en su propio hilo: la hoja "Resaltado" tendrá que abrirse desde el hilo principal.
- En los temas oscuros Readium mezcla el color con el fondo y el amarillo se ve apagado. Se revisará con los cinco colores en los temas claros y oscuros.

El código del prototipo se quitó; la implementación sigue el orden previsto.

**Para la Fase 4 (eliminar libros):** RF-NOT-017 pide quitar la asociación activa al eliminar un libro, y RF-NOT-018 no permite reasociar al reimportar sin permiso. Hoy la asociación se conserva y un libro reimportado (misma huella) se reconectaría solo. Además, una nota cuyo libro se eliminó no debe confundirse con una desvinculada por el usuario. Hay que resolverlo cuando exista la eliminación de libros. **Resuelto el 2026-12-18:** `11`, etapa 5.

## Correcciones tras la prueba en el teléfono (2026-12-18)

Aprobadas por el usuario el 2026-12-18 (S-1 a S-6; en S-4, la opción A).

| # | Cambio | Verificación |
|---|---|---|
| S-1 | La hoja de selección ya no salta de arriba abajo mientras se arrastra: espera 0,5 s quieta antes de cambiar de lado y se oculta mientras tanto | Emulador: sin parpadeo al seleccionar. Arrastre largo: falta en el teléfono |
| S-2 | Si un resaltado llega al final de la página (solo paginado), al pasar a la siguiente se selecciona sola su primera palabra, con tiradores, para seguir arrastrando. Se cancela al retroceder, saltar, cambiar de capítulo o tras 30 s. Al resaltar en el mismo color se une (N-19) | Emulador: «ataque» + «de apoplejí» quedó en un solo resaltado y se dibuja bien en las dos páginas |
| S-2b | Error en la unión (N-19): se quitaba el espacio final de la primera parte, y Readium resaltaba otro texto. Corregido, con su prueba unitaria | Pruebas unitarias y emulador |
| S-3 | El aro de color solo aparece si la selección está dentro de un resaltado (su color). «Resaltar» lleva un punto con el último color (cambia N-12 solo en lo visual) | Emulador |
| S-4 | «Crear nota» (desde la selección o desde un resaltado) pide un título opcional, con el automático como sugerencia. Vacío u «Omitir»: el automático (RF-NOT-007). Cerrar el cuadro sin elegir no crea la nota | Emulador: se guardó «Mi titulo» |
| S-2c | Video del usuario (2026-12-18): al arrastrar el tirador hasta la orilla, la selección se metía en la página siguiente, que no se ve, y se resaltaba media página de más. Ahora, al resaltar, copiar, compartir o crear la nota, la selección se recorta a lo visible (solo paginado), y lo que falta se sigue en la página siguiente (S-2). La pulsación automática ya no se lanza si el usuario seleccionó o cambió de página mientras tanto | Emulador: selección metida en la página siguiente, recortada a «profesor suyo? —preguntó de»; S-2 sigue funcionando |
| S-2d | **Probado y descartado (APK 0.2.2 y 0.2.3).** Botón «Seguir» en la hoja para continuar la selección en la página siguiente sin resaltar antes, y una corrección para cuando el WebView lleva el extremo de la selección a la página anterior. En el teléfono siguió fallando: al arrastrar en la segunda página, la selección saltaba a la anterior y se resaltaba texto de más. El usuario decidió (2026-12-18) quedarse con S-2 (resaltar y luego deslizar) | — |
| S-7 | Video del usuario (2026-12-19, APK 0.3.0): al arrastrar el tirador en un párrafo que viene de la página anterior, la selección saltaba hacia arriba y la página parpadeaba en blanco. El WebView se desplazaba hacia la página anterior y Readium 3.4.0 ignora ese movimiento mientras hay selección (`R2BasicWebView.onOverScrolled`). Ahora la página queda fija mientras haya selección (solo paginado); tampoco cambia con las teclas de volumen ni siguiendo a la voz. Probablemente era también la causa de S-2d, sin comprobar | Emulador: tres arrastres repetidos tres veces; antes el WebView se desplazaba en las 9 pasadas, ahora en ninguna. S-2 sigue funcionando. Falta en el teléfono |
| S-8 | Petición del usuario (2026-12-21): mientras hay texto seleccionado se ocultan la cabecera, el pie con la página y las barras del sistema. La hoja de acciones sigue visible. El texto no se mueve: el espacio de la cabecera y del pie queda reservado, porque si no el libro se repaginaría | Emulador: las líneas quedan en el mismo sitio al seleccionar y al soltar. Falta en el teléfono |
| S-9 | Aviso del usuario (2026-12-21): en continuo, con texto seleccionado, deslizar no movía el texto. Es la misma regla de Readium que en S-7 (`R2BasicWebView.onOverScrolled` descarta el desplazamiento mientras se selecciona). En continuo la app ahora le avisa a Readium de que no hay selección en curso, y el texto se desplaza. Efecto: Readium también entrega el toque que quita la selección; la app lo ignora, así que solo la quita y no muestra ni oculta los controles | Emulador: seleccionar, bajar con la selección puesta, alargarla con el tirador, quitarla tocando (los controles quedan igual) y un toque normal después (los oculta). En paginado, S-7 sigue igual. Falta en el teléfono |
| S-10 | Aviso del usuario (2026-12-27): a veces el tirador de inicio salía al final de la línea. Es un fallo del WebView: si la selección empieza en una de las dos primeras letras de un párrafo con alguna palabra partida, confunde esa posición con la del guion. Lo elegido era correcto; solo se dibujaba mal. Arreglo (`keepHandlesInPlace`): un `::before` vacío y aislado en ese párrafo, que no mueve el texto. En la 0.3.39 se ponía al avisar Android de la selección, con los tiradores ya dibujados, y se veía el salto; desde la 0.3.40 se pone al apoyar el dedo. Límite: sigue pasando si el libro hace la letra capital con `::first-letter` | Emulador, en paginado y continuo: reproducido antes y corregido después, midiendo dónde se dibuja y, en la 0.3.40, fotograma a fotograma (también tras cambiar de capítulo y girar). Teléfono: pasó (usuario, 2026-12-27) |
| S-11 | **Android 10: no se podía seleccionar, y Atril podía cerrarse** (encontrado el 2026-12-27 al probar en esa versión; en Android 17 no pasa). Al seleccionar se ocultan las barras del sistema, y ahí AndroidX dice por un momento que miden 0, aunque se pida ignorar si se ven. El área de lectura cambiaba de tamaño, el lector se volvía a crear y la selección se perdía. Arreglo en la 0.3.41 (`SystemBars.kt`): en Android 10 las medidas se preguntan a la ventana; en los demás no cambia nada. Además, si el WebView contesta cuando su lector ya se cerró, no se hace nada (antes, cierre) | Emulador, API 29: medido antes (1521 → 1648 → 1710 → 1521) y después (siempre 1521); en paginado, continuo, horizontal y sin distracciones, con botones y con gestos. API 37: selección con botones y con gestos. Teléfono: pasó (usuario, 2026-12-27) |
| S-12 | Video del usuario (2026-12-29): la hoja salía cada vez que el dedo se paraba en medio del arrastre, y al soltar se iba y volvía a entrar. Atril solo sabía si la selección llevaba 0,5 s quieta (S-1). La 0.3.55 se guiaba por el «escóndete» que el WebView manda al menú de Android, y falló en el teléfono: en un párrafo que viene de la página anterior, el WebView no reabre el menú al soltar y lo repite sin fin, así que la hoja no volvía. Desde la 0.3.56 se escucha el dedo en los propios tiradores, que son ventanas aparte (`handleTouches`, con `WindowInspector`, Android 10+). El cierre y la apertura seguidos del modo al soltar no cuentan como otra selección (`SELECTION_REOPEN_MS`) | Emulador: reproducido el atasco y corregido; una sola salida y una sola entrada en Android 17 y 10, en continuo, con los dos tiradores y tras salir y volver. Pasada en el teléfono (usuario, 2026-12-29) |
| S-13 | Video del usuario (2026-12-29): al arrastrar, la selección parpadeaba hasta el principio de la página. Resto de S-7: en un párrafo que viene de la página anterior, cada movimiento desplaza la página y Atril lo deshacía un cuadro después; si antes se movía el dedo, tocaba la otra página. Ahora se deshace también en `selectionchange` (`LOCK_PAGE_JS`) | Emulador, contando selecciones invertidas: de 2 o 3 por arrastre (4 pasadas) a 0 (6 pasadas). Pasada en el teléfono (usuario, 2026-12-29) |

Si en el teléfono se unieron resaltados antes de esta corrección, pueden haber quedado mal: hay que borrarlos y rehacerlos.

## Salir de una nota y compartirla (2026-12-21)
Aprobado por el usuario el 2026-12-21.
- **Salir mientras se escribe** (cambia en la 0.3.31, última sección): con el teclado abierto y algo escrito (texto o un título propio), la flecha pregunta «¿Salir de la nota?». Sin nada escrito, o solo leyendo, sale directamente. Lo escrito ya está guardado: la pregunta solo evita salir sin querer. El gesto Atrás del sistema primero cierra el teclado (lo hace Android) y después sale sin preguntar, como al leer.
- **Teclado:** se cierra siempre al cambiar de pantalla o de pestaña. Antes se quedaba abierto sobre la pantalla siguiente. La búsqueda ya hecha no lo vuelve a abrir al regresar a la lista.
- **Compartir** guarda antes lo recién escrito. Antes compartía la versión guardada, de hasta un segundo antes.

**Verificación (emulador):** nota nueva sin texto → sale sin preguntar; con texto → pregunta, y «Salir» vuelve a Mis notas con la nota guardada. Escribir «XYZ» y pulsar Compartir enseguida: el texto compartido lo incluye. Abrir un libro desde la búsqueda, volver y cambiar de pestaña: el teclado no queda abierto.

## Una nota creada desde un libro es solo de ese libro (0.3.30, 2026-12-24)
Decisión del usuario al probar la 0.3.29. Cambia RF-NOT-006.

| Nota | Menú ⋮ |
|---|---|
| Creada desde un libro, con texto seleccionado o sin él | «Exportar» |
| Creada en Mis notas, sin libro | «Asociar a un libro» y «Exportar» |
| Creada en Mis notas, con libro | «Cambiar libro o capítulo», «Quitar libro» y «Exportar» |

- **Se distinguen por su ubicación original** (`book_hash`): las de Mis notas no tienen.
- **Las que ya se habían cambiado o se quedaron sin libro vuelven al suyo:** base de datos **versión 18**, sin cambios en las tablas (`NotesBackToTheirBook`). También las de la papelera. No cuenta como edición: la fecha no cambia. Antes de migrar, Atril guarda una copia de la base (RF-UPD-002).
- **Si su libro está eliminado,** la nota espera como las demás: «Libro no disponible», y al reimportarlo se pregunta (RF-NOT-018). La que ya esperaba respuesta sigue esperando.
- **Copias de seguridad anteriores:** al abrirlas pasan por la misma migración, así que sus notas llegan ya corregidas. Una copia hecha con la 0.3.30 no se abre en la 0.3.29 o anteriores: pide actualizar.

**Verificación:** 125 pruebas unitarias y 75 instrumentadas (2 nuevas: la migración con 12 casos, y una copia anterior restaurada donde el libro está eliminado); lint sin errores. En el emulador (API 37), con el APK firmado 0.3.29: una cita pasada a otro libro, otra sin libro y una nota de capítulo cambiada de capítulo; copia de seguridad, y encima la 0.3.30. Las tres vuelven a su libro y «Ir a la página» abre la página de cada cita, o el principio del capítulo si no la hay. Restaurar esa copia no pregunta por ellas. Con los datos borrados y el libro eliminado, llegan como «Libro no disponible»; al reimportarlo se recuperan y «Ir a la página» llega al mismo sitio. **Sin probar:** Android 10 a 16.

## Guardar, salir y recuperar (0.3.31, 2026-12-24)
Pedido por el usuario. Cambia RF-NOT-010 y precisa RF-NOT-018.

- **«Guardar»:** en cuanto se escribe algo, sustituye a los iconos de arriba. Al pulsarlo se cierra el teclado, sale «Nota guardada» y vuelven los iconos. Va arriba y no bajo el texto, como en la primera maqueta, porque en una nota larga lo taparía el teclado.
- **Salir sin haberlo pulsado** (cambia en la 0.3.33, sección siguiente) pregunta «¿Guardar la nota y salir?», con «Cancelar» y «Guardar y salir», tanto con la flecha como con el botón o el gesto Atrás del teléfono. Con el teclado abierto, Android usa el primer Atrás para cerrarlo; el segundo pregunta. Sin nada escrito, o ya guardada, sale sin preguntar.
- **El guardado automático sigue debajo** (0,6 s después de escribir y al salir de la app): si entra una llamada o Android cierra Atril, no se pierde nada.
- **«Recuperar notas»:** las que se desmarcan siguen pendientes (`11`, E-5). Con ninguna marcada, «Recuperar» se apaga; para dejarlas todas está «Ahora no».
- Base de datos **versión 19**, sin cambios en las tablas (`UncheckedNotesPending`): las que se desmarcaron en la 0.3.30, que se quedaban sin libro, vuelven a estar pendientes.
- Una nota creada desde un libro ya no puede quedarse sin él, así que desaparece «Original: libro · capítulo» del detalle y de la exportación.

**Verificación:** 125 pruebas unitarias y 76 instrumentadas (1 nueva: la migración 18 → 19); lint sin errores. En el emulador (API 37), con los APK firmados: una nota desmarcada en la 0.3.30 vuelve a estar pendiente al instalar la 0.3.31 y se recupera desde el menú del libro; en la 0.3.31, recuperar una de dos, cerrar la app y recuperar la otra después. «Guardar», la flecha y el Atrás (botón y gesto), en notas nuevas, ya guardadas y creadas desde el lector; una nota vacía no pregunta ni se queda; cerrar la app a la fuerza sin pulsar «Guardar» conserva lo escrito. Con la pantalla girada y con letra al 200 %. **Sin probar:** Android 10 a 16.

**«Sin recuperar» (0.3.32, aprobado por el usuario el 2026-12-24):** mientras una nota está pendiente y su libro ya ha vuelto a la biblioteca, Mis notas dice «Sin recuperar» en lugar de «Libro no disponible». En la vista por libro forman su propio grupo, delante de «Libros no disponibles».

## Salir sin guardar (0.3.33, 2026-12-24)
Decisión del usuario al probar la 0.3.31: salir guardaba siempre, y para descartar algo había que borrarlo a mano. Cambia RF-NOT-010.

- **El aviso** pregunta «¿Salir sin guardar?», con «Cancelar» y «Salir». Para guardar solo está el botón «Guardar».
- **«Salir» descarta** el título y el texto escritos desde el último «Guardar», también lo que ya puso el guardado automático:

| Nota | Qué queda |
|---|---|
| Creada en Mis notas o con «Nueva nota», nunca guardada | Nada: desaparece, sin pasar por la papelera |
| Que ya existía | Su última versión guardada, con su fecha anterior |
| Con texto seleccionado de un libro | La cita, siempre, y el título que se le puso al crearla |

- **Cambiar de app, o que Android cierre Atril,** conserva lo escrito, como antes. Al volver a abrir la nota sigue sin guardar: sale «Guardar», y salir pregunta. Mientras tanto, en Mis notas se ve con lo escrito.
- **No pregunta** si lo escrito es igual que lo guardado (se escribió y se borró). Si se borra el texto de una nota que ya existía, sí.
- **Lo que no se descarta:** las etiquetas y el libro de una nota que ya existía, que se aplican al elegirlos.
- **Cómo se hace:** base de datos **versión 20**, con tres columnas en `notes` (`saved_title`, `saved_content`, `saved_modified_at`). El primer cambio aparta ahí la versión guardada en la misma instrucción que escribe; «Guardar» las vacía, y «Salir» vuelve a ellas. Las notas que ya había cuentan como guardadas.
- **Copias de seguridad:** una nota sin guardar va en la copia con lo escrito y con su versión guardada. Que solo una de las dos esté sin guardar no cuenta como diferencia al restaurar.

**Verificación:** 126 pruebas unitarias y 77 instrumentadas (1 nueva: descartar y volver a la versión guardada, con su fecha); lint sin errores. En el emulador (API 37), con los APK firmados: actualizar desde la 0.3.32 con tres notas; descartar una nota nueva (desde Mis notas y desde el lector), una que ya existía, una con todo el texto borrado y una cita; seguir escribiendo después de «Guardar» y descartar solo eso; cerrar Atril a la fuerza y quitándola de recientes, y después descartar o guardar; salir justo al terminar de escribir, con toques dobles y con el teléfono girado. **Sin probar:** Android 10 a 16, y restaurar en el teléfono una copia con notas sin guardar.
