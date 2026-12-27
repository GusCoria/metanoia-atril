# Plan de la Fase 4: biblioteca completa (2026-12-18)

Hoja de ruta (`03 §8`): colecciones, filtros, duplicados, eliminación y reimportación. La marca de terminado y «Empezar a leer de nuevo» ya están hechas (`08`, «Libros terminados»). La cuadrícula y la lista también (RF-BIB-001).

## Etapas
| # | Etapa | Requisitos | Estado |
|---|---|---|---|
| 1 | **Ordenar la biblioteca** (y filtro por estado) | RF-BIB-003, parte de RF-BIB-005 | Hecha (2026-12-18) |
| 2 | Búsqueda y filtros combinables | RF-BIB-004, RF-BIB-005 | Hecha (2026-12-18) |
| 3 | Favoritos (corazón sobre la portada) | RF-BIB-002 | Hecha (2026-12-18) |
| 4 | Colecciones | RF-BIB-006 | Hecha (2026-12-18) |
| 5 | Eliminar un libro y reimportarlo | RF-IMP-006, RF-NOT-017/018 (ver `10`, final) | Hecha (2026-12-18) |
| 5b | Cambiar la ubicación del archivo de un libro | RF-IMP-002 | Hecha (2026-12-18) |
| 6 | Duplicados: avisar de otra edición y reponer un archivo perdido | parte de RF-IMP-005 | Hecha (2026-12-18), versión reducida |
| — | «Sustituir» por otra edición y recuperar anotaciones | resto de RF-IMP-005 | Aplazada por decisión del usuario (2026-12-18); propuesta D-4 a D-9 |
| 7 | **Carpeta vinculada:** leer los EPUB de una carpeta sin copiarlos | Nueva (no está en la especificación; aprobada por el usuario el 2026-12-18) | Hecha (2026-12-18) |

**Propuesta de orden:** de menor a mayor riesgo. Las etapas 1 a 4 no cambian datos existentes. La 5 y la 6 tocan notas y resaltados, y cada una tendrá su propio plan antes de empezar.

## Etapa 1: ordenar

**Confirmado (RF-BIB-003):** se puede ordenar por fecha de incorporación, título, autor y última lectura, cada criterio en orden ascendente o descendente. Se conserva la última elección.

**Hoy:** el orden es fijo. Los terminados van al final; el resto, del último leído al más antiguo, y los que nunca se abrieron, por fecha de incorporación (`BookDao.observeAll`).

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| O-1 | **Dónde** | Un botón «Ordenar» en la barra de la biblioteca, junto al de cuadrícula y lista. Abre un menú con los cuatro criterios; el elegido lleva una flecha ↑ o ↓. Tocar el criterio ya elegido invierte el sentido. |
| O-2 | **Orden inicial** | Última lectura, descendente: el que ves hoy. |
| O-3 | **Terminados al final** (aprobado en `08`) | **Opción A (recomendada):** solo con «Última lectura»; con título, autor o fecha se mezclan con el resto, porque un orden alfabético con huecos confunde. **Opción B:** siempre al final, con cualquier criterio. El filtro por estado de la etapa 2 permitirá ocultarlos. |
| O-4 | **Libros sin abrir en «Última lectura»** | Siempre al final (subiendo o bajando), entre ellos del más reciente al más antiguo. |
| O-5 | **Autor** | Por el primer autor, tal como viene en el EPUB («Fiódor Dostoyevski» va en la F). Ordenar por apellido requiere leer otro dato del EPUB (`file-as`) y volver a leer los libros ya importados: queda como propuesta para después. Los libros sin autor, al final. |
| O-6 | **Alfabético** | Con las reglas del español: sin distinguir mayúsculas, con los acentos detrás de la letra base y la «ñ» después de la «n». No se saltan artículos («El idiota» va en la E). Con el mismo título o autor, desempata el título y luego la fecha de incorporación. |

### Cómo se hará
- La elección se guarda en `LibrarySettings` (DataStore), igual que la vista de cuadrícula o lista.
- El orden se aplica en el ViewModel con `java.text.Collator` en español. SQLite no ordena bien los acentos ni la «ñ», y una biblioteca personal es pequeña. No hace falta ninguna dependencia nueva ni cambiar la base de datos.
- Pruebas unitarias de la función que ordena: los cuatro criterios en los dos sentidos, acentos y «ñ», libros sin autor y sin abrir, y los terminados según O-3.
- Verificación en el emulador con tus libros: cambiar el orden y comprobar que se recuerda al cerrar la app.

### Resultado (2026-12-18)
Aprobadas O-1..O-6, con la opción A en O-3 (terminados al final solo con «Última lectura»).

**Adelantado de la etapa 2, a petición del usuario:** filtro por estado. Tres chips bajo la barra: «Sin empezar», «En progreso» y «Terminados». Se elige uno a la vez y tocar el activo lo quita. Un libro reiniciado con «Empezar a leer de nuevo» cuenta como sin empezar. **Propuesta aplicada (revisable):** el filtro no se guarda al cerrar la app, para que un filtro olvidado no haga creer que faltan libros. Se combinará con autor, idioma y editorial en la etapa 2.

**Detalle no previsto:** al elegir un criterio nuevo, título y autor empiezan de la A a la Z, y las fechas por la más reciente. El aviso de «Marcar como terminado» ya no dice «al final de la biblioteca», porque eso solo pasa con «Última lectura».

**Código:** `data/book/LibraryOrder.kt` (ordena y filtra), `LibrarySettings` (guarda el orden), `LibraryViewModel` y `LibraryScreen`.

**Verificación:** 6 pruebas unitarias nuevas (`LibraryOrderTest`: los cuatro criterios en los dos sentidos, acentos y «ñ», sin autor, sin abrir, terminados y filtros); todas las demás siguen pasando; lint sin errores. En el emulador, con tus libros: menú y flecha, orden por título recordado tras cerrar la app, filtro «En progreso», «Última lectura» con el terminado al final, en cuadrícula y en lista.
**Sin probar:** TalkBack (el menú anuncia el sentido del criterio elegido) y un teléfono real.

## Etapa 2: búsqueda y filtros (2026-12-18)

**Confirmado:** la búsqueda usa los metadatos del libro, no el texto completo del EPUB (RF-BIB-004). Los filtros por estado, autor, idioma y editorial se pueden combinar (RF-BIB-005). El filtro por estado ya existe (etapa 1).

**Hoy se guardan:** título; autores y editoriales separados por «, »; el idioma como código del EPUB («es», «en»).

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| B-1 | **Dónde se busca** | Una lupa en la barra. Al tocarla, la barra se convierte en un campo de texto y la lista se filtra mientras escribes. La X borra el texto; Atrás cierra la búsqueda. Es el mismo patrón que la búsqueda de Mis notas. |
| B-2 | **En qué campos** | Título, autores y editorial. Sin distinguir mayúsculas ni acentos: «dostoievski» encuentra «Dostoievski» y «camus», «Camus». |
| B-3 | **Botón de filtros** | Junto a los chips de estado, un chip «Filtros» abre una hoja inferior con tres secciones: Autor, Idioma y Editorial. Cada sección lista solo los valores que existen en tu biblioteca, con el número de libros. |
| B-4 | **Cómo se combinan** | Dentro de una sección se puede marcar más de uno: «Camus o Hugo». Entre secciones se suman: «de Camus **y** en español». Todo se combina con el estado y con la búsqueda. |
| B-5 | **Varios autores** | Un libro con dos autores aparece bajo cada uno. Igual con las editoriales. |
| B-6 | **Idioma** | Se muestra el nombre en español («Español», «Inglés»), no el código. |
| B-7 | **Ver qué está activo** | Cada filtro elegido aparece como chip con ✕ bajo la barra, para quitarlo con un toque. Si no queda ningún libro: «Ningún libro coincide» y el botón «Quitar filtros». |
| B-8 | **Al cerrar la app** | Ni la búsqueda ni los filtros se guardan, igual que el filtro por estado. |
| B-9 | **Sin dato** | Los libros sin autor, idioma o editorial no salen en esa sección. No se añade la opción «Sin autor»: la especificación no la pide. |

### Cómo se hará
- Una sola función pura (`LibraryOrder.kt`) para buscar, filtrar y ordenar, con pruebas unitarias: acentos, varios autores, combinaciones y casos vacíos.
- Sin dependencias nuevas ni cambios en la base de datos. Los valores de cada sección se calculan a partir de los libros ya cargados.
- Verificación en el emulador con tus libros, en cuadrícula, lista y horizontal.

**Fuera de esta etapa:** favoritos (etapa 3) y colecciones (etapa 4), que se añadirán después como filtros.

### Resultado (2026-12-18)
Aprobadas B-1..B-9 e implementadas como están descritas, con estos detalles:
- **Grafías distintas del mismo valor:** en tus libros, la editorial aparecía como «ePubLibre» en dos y «Epublibre» en uno. Ahora los valores que solo cambian en mayúsculas o acentos cuentan como uno, con la grafía más usada: «ePubLibre (3)». Filtrar por él encuentra las tres grafías.
- **Orden de la fila:** «Filtros», después los filtros elegidos con ✕ y al final los estados. Al principio los elegidos iban al final y quedaban fuera de la pantalla.
- **«Quitar filtros»** quita todo: estado, autor, idioma, editorial y el texto buscado.
- **Código compartido con Mis notas:** la función que quita acentos (`data/TextSearch.kt`) y la barra de búsqueda (`ui/SearchBar.kt`) salieron de Mis notas y ahora las usan las dos pantallas. Mis notas no cambia.

**Código:** `LibraryOrder.kt` (buscar, filtrar, valores de cada sección), `LibraryFilterViews.kt` (fila de chips y hoja de filtros), `LibraryViewModel` y `LibraryScreen`.

**Verificación:** 5 pruebas unitarias nuevas en `LibraryOrderTest` (búsqueda sin acentos y con varias palabras, combinaciones dentro de una sección y entre secciones, varios autores, regiones del idioma, grafías). Todas las demás pasan, también las de Mis notas; lint sin errores. En el emulador, con tus libros: hoja de filtros (Autor, Idioma «Español», Editorial), filtrar por Camus, chip con ✕, «fiodor» encuentra «Fiódor Dostoyevski», «epublibre» encuentra los tres, Camus + «fiodor» muestra «Ningún libro coincide» con «Quitar filtros», Atrás cierra la búsqueda, horizontal.
**Sin probar:** TalkBack, un teléfono real y una biblioteca grande (cientos de libros). El filtrado se hace en memoria; con una biblioteca personal debería ir rápido, pero no está medido.

## Etapa 3: favoritos (2026-12-18)

**Confirmado (RF-BIB-002, `01 §2.2`):** hay libros favoritos. En la cuadrícula, el corazón aparece sobre la portada; en la lista, junto a la información del libro.
**Pendiente en la especificación:** cómo se marca un favorito y si se puede filtrar por favoritos (RF-BIB-005 no lo incluye).

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| F-1 | **Cómo se marca** | En el menú que sale al mantener pulsado el libro, junto a «Marcar como terminado»: «Añadir a favoritos» o «Quitar de favoritos». Sin confirmación, porque se deshace igual de fácil. El corazón sobre la portada solo indica: tocar la portada sigue abriendo el libro, y así no se marca nadie por accidente. |
| F-2 | **Cómo se ve** | Corazón relleno en la esquina superior derecha de la portada, con el mismo fondo que el porcentaje de abajo para que se lea sobre cualquier portada. En la lista, un corazón pequeño junto al título. Si no es favorito, no se muestra nada (sin corazón vacío). |
| F-3 | **Filtro** | Un chip «Favoritos» en la fila, antes de «Sin empezar». Se combina con los demás filtros: «Favoritos» + «En progreso» muestra solo los favoritos en progreso. «Quitar filtros» también lo quita. |
| F-4 | **Orden** | Los favoritos no cambian el orden; para verlos juntos está el filtro. |
| F-5 | **Datos** | Una columna nueva `favorite` (sí/no) en la tabla de libros; base de datos versión 11, con migración automática de Room. Es compatible: los libros que ya tienes quedan sin favorito y no se toca nada más. «Empezar a leer de nuevo» no quita el favorito. |

### Cómo se hará
- `BookEntity.favorite` y la migración 10 → 11; una consulta `setFavorite` en `BookDao`.
- El filtro va en `LibraryOrder.kt`, junto al de estado, con su prueba unitaria.
- Verificación en el emulador con tus libros (con copia de seguridad antes): marcar, quitar, el corazón en cuadrícula y lista, el filtro combinado y que la marca siga ahí al cerrar la app.

### Resultado (2026-12-18)
Aprobadas F-1..F-5 e implementadas como están descritas.

**Código:** `BookEntity.favorite`, migración automática 10 → 11 (`AtrilDatabase`), `BookDao.setFavorite`, `BookRepository.setFavorite`, filtro en `LibraryOrder.kt`, chip en `LibraryFilterViews.kt`, menú y corazón en `LibraryScreen.kt`, icono `ic_favorite`.

**Verificación:** prueba unitaria nueva en `LibraryOrderTest` (favoritos solos y combinados con «En progreso»); las demás pasan y lint no da errores. En el emulador, con tus libros: la migración desde tu base de datos v10 no cambió nada; marcar y quitar desde el menú; el corazón en la cuadrícula y en la lista; «Favoritos» + «En progreso»; la marca sigue después de cerrar la app.
**Sin probar:** TalkBack (el corazón se anuncia como «Favorito») y un teléfono real.

## Etapa 4: colecciones (2026-12-18)

**Confirmado (RF-BIB-006):** crear colecciones, cambiar sus nombres y eliminarlas; un libro puede estar en varias; eliminar una colección no elimina sus libros. Al eliminar un libro, sus asociaciones se conservan internamente.
**Pendiente en la especificación:** cómo se recuperan las asociaciones al reimportar un libro. Se decide en la etapa 5.

### Decisiones aprobadas
| # | Tema | Decisión |
|---|---|---|
| C-1 | **Asignar** | Mantener pulsado el libro → «Colecciones…»: lista con casillas y campo «Nueva colección». Cada cambio se guarda al momento. |
| C-2 | **Administrar** | Pantalla «Colecciones», abierta desde el último chip de la biblioteca, con el número de libros de cada una. El menú ⋮ permite cambiar el nombre o eliminar. |
| C-3 | **Ver una colección** | Al tocarla se abre la biblioteca filtrada por ella, y se combina con los demás filtros. |
| C-4 | **Nombres** | No se repiten, sin distinguir mayúsculas. En orden alfabético. |
| C-5 | **Eliminar** | Sin confirmación y con «Deshacer». |
| C-6 | **Datos** | Tablas nuevas `collections` y `collection_books` (base de datos v12, migración automática); las existentes no cambian. Cada colección tiene un UUID y su fecha de modificación (`03 §3`). |

### Resultado (2026-12-18)
Implementadas como están descritas, con estos detalles (**revisables**):
- **Asociación por huella:** `collection_books` guarda la huella del EPUB y no el id del libro, sin clave foránea. Así la asociación no se borra con el libro, como pide RF-BIB-006.
- **Abrir una colección quita los filtros y la búsqueda anteriores**, para que se vea entera; después se pueden combinar. Se ve como chip con ✕, y Atrás sale de la colección antes que de la app.
- **Nombres de hasta 40 caracteres** (las etiquetas, 20).
- **Colección vacía:** explica cómo añadir un libro, en lugar de «Ningún libro coincide».
- La portada de cada colección en la lista es la de su último libro leído.
- No hay sección «Colección» en la hoja de filtros: se abre de una en una.

**Código:** `CollectionEntity`, `CollectionDao`, `CollectionRepository`, `CollectionsScreen` y `CollectionsViewModel`; cambios en `LibraryViewModel`, `LibraryScreen`, `LibraryFilterViews` y `AtrilNavigation`. La fila con casilla y el campo de nombre salieron de `Tags.kt` a `ui/NameChecklist.kt`, y los usan etiquetas y colecciones.

**Verificación:** 4 pruebas nuevas con base de datos en memoria (`CollectionDaoTest`); las 24 instrumentadas y todas las unitarias pasan; lint sin errores. En el emulador, con tus libros: la migración v11 → v12 no cambió ninguna tabla existente; crear, nombre repetido, cambiar nombre, eliminar con y sin «Deshacer», poner y quitar un libro, abrir una colección vacía y otra con libros, combinarla con «Sin empezar», Atrás, cerrar la app y horizontal. Las etiquetas de las notas siguen funcionando.
**Sin probar:** TalkBack, un teléfono real y una biblioteca grande.

## Etapa 5: eliminar un libro y reimportarlo (2026-12-18)

**Confirmado:**
- Al eliminar un libro sale de la biblioteca y de las colecciones; las notas siguen en Mis notas, sin asociación activa y como «Libro no disponible»; los resaltados dejan de mostrarse y se conservan por dentro (RF-IMP-006, RF-NOT-017, RF-MAR-007).
- Al reimportarlo, la app ofrece recuperar las notas, deja revisarlas una por una y no asocia ninguna sin permiso (RF-NOT-018).

**Pendiente en la especificación:** qué pasa con las colecciones al reimportar (`01 §15.3`, punto 4), con el archivo EPUB y con el progreso de lectura.

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| E-1 | **Dónde** | En el menú del libro, «Eliminar de la biblioteca». Pide confirmación y explica que las notas se conservan. Sin «Deshacer», porque el archivo se borra. |
| E-2 | **El archivo** | La copia privada de la app se borra. Si el libro está en una carpeta externa, la confirmación lleva una casilla «Borrar también el archivo de la carpeta», **sin marcar**: es una carpeta del usuario. El archivo desde el que se importó nunca se toca. |
| E-3 | **Qué se guarda por dentro** | La ficha del libro, marcada como eliminada: posición, progreso, terminado, favorito y colecciones. También los resaltados, las sesiones de lectura y el historial. |
| E-4 | **Qué vuelve solo al reimportar** | Si es exactamente el mismo archivo (misma huella): posición, terminado, favorito, colecciones y resaltados. No hay riesgo de ubicaciones incorrectas. |
| E-5 | **Las notas** | Se pregunta, como exige RF-NOT-018: «Este libro tenía 5 notas», con una lista de casillas, todas marcadas, y «Recuperar». Las desmarcadas siguen pendientes, igual que todas con «Ahora no», y el menú del libro ofrece «Recuperar notas» mientras quede alguna. **Cambiado en la 0.3.31 (usuario, 2026-12-24):** antes, las desmarcadas quedaban sin libro. |
| E-6 | **Grado de confianza** | En esta etapa solo se reconoce el mismo archivo, así que la confianza es total y no hay candidatos dudosos. Otra edición del mismo libro se trata en la etapa 6. |
| E-7 | **Si la voz lo está leyendo** | Se detiene antes de eliminar. |

### Cómo se hará
- Base de datos v13, solo añade dos columnas: fecha de eliminación en `books` y, en `notes`, una marca de asociación suspendida. La marca distingue una nota cuyo libro se eliminó de una que el usuario desvinculó (aviso de `10`, final).
- Los libros eliminados quedan fuera de la biblioteca, las colecciones, los filtros y la lista para asociar notas.
- Pruebas con base de datos en memoria: eliminar, reimportar, recuperar todas, algunas o ninguna, y una nota desvinculada a mano que no debe volver.
- En el emulador, con un EPUB de prueba y no con los libros del usuario.

**Etapa 5b:** cambiar la ubicación del archivo de un libro (RF-IMP-002). `06` la dejó para la Fase 4, pero faltaba en la tabla. El usuario aprobó hacerla después de esta.

### Resultado (2026-12-18)
Aprobadas E-1..E-7 e implementadas como están descritas, con estos detalles:
- **E-7 no necesitó código:** la voz ya se detiene siempre al salir del lector, y un libro solo se elimina desde la biblioteca.
- **Fecha de incorporación:** al reimportar pasa a ser la del día, porque el libro se acaba de añadir.
- **Notas en la papelera:** también se suspenden, pero solo se ofrecen si se restauran.
- **Asociar a mano** una nota pendiente, a ese libro o a otro, también la resuelve.
- **Si el archivo externo no se puede borrar** (o ya no existe), el libro se elimina igual y se avisa.
- **Límite conocido:** si el archivo se dejó en la carpeta externa y se reimporta con esa misma carpeta como destino, queda una segunda copia («libro (1).epub»). No se borra nada de la carpeta sin permiso.

**Código:** `books.deleted_at` y `notes.link_suspended` (migración automática 12 → 13); `BookDao.markDeleted`, `BookRepository.delete`, `BookFiles.delete`; `BookImporter` (`ImportResult.Restored`); `NoteDao.observeSuspended` y `resolveSuspended`; `DeleteBookDialog` y `RecoverNotesDialog`.

**Verificación:** 1 prueba nueva en `BookDaoTest` con los casos previstos; las 25 instrumentadas y todas las unitarias pasan; lint sin errores. La migración v12 → v13 no cambió los datos del usuario. En el emulador, con un EPUB de prueba: eliminar, notas como «Libro no disponible», reimportar, «Ahora no», recuperar dos de tres notas, girar con el cuadro abierto; progreso, favorito, colección y resaltado recuperados; carpeta externa con la casilla sin marcar, marcada y con el archivo ya borrado.
**Sin probar:** TalkBack, un teléfono real, varias reimportaciones a la vez y carpetas de otros proveedores (Drive, tarjeta SD).

## Etapa 5b: cambiar la ubicación del archivo (2026-12-18)

**Confirmado (RF-IMP-002):** el usuario puede cambiar después la ubicación de un EPUB, conservando su registro y sus anotaciones; no cuenta como un libro nuevo.

**Hoy:** la ubicación se elige en Ajustes y solo vale para los libros que se importen después. Los que ya están en la biblioteca no se pueden mover.

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| U-1 | **Dónde** | En el menú del libro, «Cambiar la ubicación del archivo» (como en la maqueta). Muestra dónde está ahora y ofrece «Almacenamiento privado de la app» o «Elegir carpeta…». |
| U-2 | **Alcance** | Solo ese libro. No cambia la ubicación de Ajustes, que sigue valiendo para las importaciones. |
| U-3 | **Mover con seguridad** | Copiar, comprobar que la copia es idéntica (misma huella), actualizar la ficha y solo entonces borrar el archivo anterior. Si algo falla antes, el libro sigue donde estaba y se avisa. |
| U-4 | **El archivo anterior** | Se borra, también en una carpeta externa: es mover, no copiar. Se dice antes de confirmar. Si no se puede borrar, el libro queda en el sitio nuevo y se avisa de que quedó una copia. |
| U-5 | **Nombre en la carpeta** | El título del libro («El idiota.epub»), porque la copia privada no conserva el nombre original. De una carpeta a otra se mantiene el nombre del archivo. Si ya existe, Android añade un número; nunca se sobrescribe. |
| U-6 | **Si el archivo ya no está** | No se puede mover: se avisa y no cambia nada. |

### Cómo se hará
- Sin cambios en la base de datos: `file_uri` y `storage_location` ya existen. La posición, las notas, los resaltados y las colecciones no dependen de ellos.
- Se reutilizan `BookFiles.store`, que ya escribe en los dos destinos, y la espera de importaciones, para no mover y eliminar a la vez.
- Pruebas en el emulador con un EPUB de prueba: privado → carpeta, carpeta → carpeta, carpeta → privado, la misma carpeta, archivo borrado por fuera y permiso retirado.

**Fuera de esta etapa:** mover toda la biblioteca de una vez. La especificación habla de un libro; se puede proponer después si hace falta.

### Resultado (2026-12-18)
Aprobadas U-1..U-6 e implementadas como están descritas. Elegir la misma carpeta no hace nada y lo avisa. Si el archivo ya no es el que se importó (otra app lo cambió), tampoco se mueve.

**Falta de espacio (0.3.27):** Atril se cerraba en lugar de avisar, como pide U-3. Ahora dice «No hay espacio suficiente para mover el archivo. El libro sigue donde estaba.» y borra la copia nueva, también si lo que no cabe es guardar la ficha.

**Código:** `BookMover` (mueve y comprueba), `BookFiles` (lectura con huella y borrado, compartidos con la importación), `BookDao.updateFile`, `MoveBookDialog`.

**Verificación:** prueba unitaria nueva del nombre del archivo (`BookMoverTest`); todas las unitarias pasan; lint sin errores. Las instrumentadas no se repitieron en esta etapa. En el emulador, con un EPUB de prueba: privado → carpeta, misma carpeta, carpeta → carpeta, carpeta → privado, nombre ya ocupado (no se sobrescribe) y archivo borrado por fuera. Tras cada movimiento, el libro abre en la misma página.
**Sin probar:** permiso de la carpeta retirado, fallo al escribir en el destino, girar con el selector abierto, carpetas de Drive o tarjeta SD, TalkBack y un teléfono real.

## Etapa 7: carpeta vinculada (idea aprobada, 2026-12-18)
Petición del usuario: elegir una carpeta y que los libros estén ahí. Se eligió vincular la carpeta, en lugar de importar copiando o de un gestor de archivos completo.

- En Ajustes se elige la «Carpeta de libros». Al abrir la app, o con «Buscar libros nuevos», se revisan la carpeta y sus subcarpetas.
- Si hay EPUB nuevos, se pregunta cuáles añadir. Se leen desde la carpeta, **sin copiarlos**.
- Un libro eliminado de la biblioteca cuyo archivo siga en la carpeta no se vuelve a ofrecer solo.
- Si un archivo se mueve o se borra por fuera, ese libro no se puede abrir.
- Android no deja elegir la raíz del almacenamiento ni la carpeta Descargas entera; sí una subcarpeta.

Va después de la etapa 6, porque necesita sus reglas para los libros repetidos. Las decisiones concretas se propondrán antes de empezar.

## Etapa 6: duplicados y sustituir un libro (2026-12-18)

**Confirmado (RF-IMP-005):** los duplicados se detectan por el contenido; el usuario elige entre conservar el libro o sustituirlo; al sustituir se recuperan las anotaciones que se puedan, se informa de cuáles no, y nunca se colocan en un sitio dudoso.

**Revisión necesaria:** la especificación detecta duplicados por el contenido, pero después pide comparar capítulos y recuperar anotaciones. Si el contenido es idéntico, no hay nada que recuperar. Solo tiene sentido con **otra edición** del mismo libro (corregida, o de otra editorial), que hoy entra como un libro distinto. Por eso se separan dos casos.

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| D-1 | **Mismo archivo** | Como hoy: se conserva el que hay y se avisa. Novedad: si el archivo del libro se había perdido, el importado lo repone y todo sigue igual. |
| D-2 | **Cuándo es otra edición** | Mismo título y mismo primer autor, sin mirar mayúsculas ni acentos, o el mismo identificador del EPUB. Es solo una sospecha: nunca se sustituye sin preguntar. |
| D-3 | **Qué se pregunta** | «Ya tienes un libro parecido»: **Añadir como otro libro** (lo que pasa hoy), **Sustituir** o **Cancelar**. Al importar varios, se pregunta al final, uno por uno. **Cambia en la 0.3.29 (usuario, 2026-12-24):** si hay varios parecidos, una sola lista con casillas sin marcar y «Marcar todos»; con uno solo, el aviso de siempre. |
| D-4 | **Revisión antes de sustituir** | Se busca cada resaltado y cada cita en la edición nueva y se muestra el resultado: «Se recuperan 12 de 14 resaltados y 5 de 6 notas», con la lista de los que no. Hasta confirmar no cambia nada. |
| D-5 | **Cuándo se da por encontrado** | Si el texto aparece igual (sin mirar espacios ni tipo de comillas) y en **un solo sitio**, o si el texto de alrededor permite distinguir cuál es. Si hay duda, no se recupera. |
| D-6 | **Lo no recuperado** | Los resaltados se guardan ocultos, unidos a la edición anterior: vuelven si la reimportas. Las notas no se pierden: siguen asociadas al libro, sin «Ir a la página». |
| D-7 | **Progreso** | Se lleva a la edición nueva buscando el texto de la página actual. Si no se encuentra, se usa el mismo porcentaje y se avisa de que es aproximado. |
| D-8 | **Lo demás** | Favorito, terminado, colecciones, tiempo de lectura e historial pasan al libro nuevo. |
| D-9 | **El archivo anterior** | Se trata como al eliminar un libro (E-2): se borra la copia de la app; en una carpeta externa, solo si se marca la casilla. |

### Cómo se hará
1. **Prototipo primero:** buscar textos con el buscador que ya trae Readium (`StringSearchService`), con dos ediciones reales. Si encuentra mal o es lento, se consulta antes de seguir.
2. Las reglas de D-5, en una función aparte con pruebas unitarias: texto repetido, texto cambiado, comillas distintas y sin contexto.
3. La sustitución, en una sola operación de base de datos: o se aplica todo o nada. Se verá entonces si hace falta una columna nueva para el identificador del EPUB.

**Riesgo:** es la etapa con más riesgo para las notas y los resaltados.

**Alternativa más pequeña:** hacer solo D-1 a D-3, con «Añadir como otro libro» o «Cancelar», y dejar «Sustituir» para más adelante.

### Resultado (2026-12-18)
El usuario eligió la **versión reducida: D-1 a D-3, sin «Sustituir»**. D-4 a D-9 quedan como propuesta para cuando se retome.

- **D-2 solo por título y primer autor.** El identificador del EPUB no se guarda hoy; usarlo exige una columna nueva y volver a leer los libros ya importados. Se verá con «Sustituir».
- Un libro eliminado que se reimporta no pregunta: ya estuvo en la biblioteca.
- Si se cancela, el resultado de la importación dice que no se añadió.

**Código:** `BookImporter` (`FileReplaced`, `Similar`, `Skipped`), `isSameWork` en `LibraryOrder.kt`, `LibraryViewModel.resolveSimilar`, `SimilarBookDialog`.

**Verificación:** prueba unitaria nueva (`LibraryOrderTest`); todas las unitarias pasan; lint sin errores. Las instrumentadas no se repitieron. En el emulador, con tres EPUB de prueba: importar dos ediciones a la vez, añadir una y cancelar la otra, girar con la pregunta abierta, el mismo archivo, el archivo perdido y un libro eliminado que vuelve.
**Sin probar:** recibir otra edición por Compartir o Abrir con, TalkBack y un teléfono real.

## Etapa 7: decisiones aprobadas (2026-12-18)
| # | Tema | Propuesta |
|---|---|---|
| V-1 | **Una sola carpeta** | No hay un ajuste nuevo: la «Carpeta que elijas» de Ajustes → Ubicación pasa a ser la carpeta de libros. Lo que importes se guarda ahí y lo que dejes ahí aparece en Atril. |
| V-2 | **Cuándo busca** | Al abrir la app y al tocar «Buscar libros nuevos», en la biblioteca. No hay vigilancia en segundo plano. |
| V-3 | **Qué pregunta** | «Hay 3 libros nuevos en tu carpeta», con casillas marcadas. Se leen desde ahí, sin copiarlos. |
| V-4 | **Los que desmarques** | No se vuelven a ofrecer solos; «Buscar libros nuevos» sí los muestra. Igual con un libro eliminado cuyo archivo siga en la carpeta. |
| V-5 | **Repetidos** | El mismo archivo no se ofrece. Otra edición sale sin marcar, con «Parecido a uno que ya tienes». |
| V-6 | **Archivo renombrado o movido** | Si sigue dentro de la carpeta, Atril lo reconoce por su contenido y lo vuelve a enlazar sin preguntar. Desde la 0.3.25 avisa al terminar de cuántos vinculó. |
| V-7 | **Los libros que ya tienes** | No se mueven. Para llevarlos a la carpeta está «Cambiar la ubicación del archivo». |
| V-8 | **Cambiar de carpeta o dejar de usarla** | Los libros añadidos siguen en la biblioteca y se leen desde donde están. |

**Datos:** una tabla nueva (base de datos v14) con los archivos ya vistos: ubicación, tamaño, fecha, huella y si se descartó. Así solo se leen enteros los archivos nuevos o cambiados.
**Riesgos por comprobar primero:** cuánto tarda en una carpeta con cientos de libros, y cómo se comportan Drive y la tarjeta SD. Se empezará midiendo la búsqueda.

### Resultado (2026-12-18)
Implementadas V-1 a V-8. Concreciones:
- Con una carpeta elegida, «Importar» ofrece «Buscar libros nuevos» y «Elegir archivos…». Sin carpeta, funciona como antes.
- La búsqueda automática se hace cada vez que se muestra la biblioteca. «Ahora no» evita que vuelva a preguntar por esos libros hasta reiniciar la app.
- Los `.epub` que no se pueden leer se cuentan en el aviso, pero por sí solos no lo abren.
- Importar a mano un archivo que ya está en la carpeta lo registra donde está, sin duplicarlo.
- Al cambiar de carpeta se olvida qué libros se descartaron en la anterior.

**Barra inferior:** «Colecciones» fue una pestaña durante unas horas; el usuario pidió quitarla al pasar las colecciones a los chips de la biblioteca (`08-diseno.md`).

**Código:** `BookFolder` (búsqueda), `FolderFileEntity` y `FolderFileDao` (base de datos v14), `BookFiles.inside`, `LibraryViewModel.searchFolder`, `FolderBooksDialog`.

**Verificación:** pruebas unitarias nuevas (`BookFolderTest`); todas las unitarias y las 25 instrumentadas pasan; lint sin errores. La migración 13 → 14 no cambió ninguna tabla existente. En el emulador, 300 EPUB de 1 MB: unos 10 s la primera búsqueda y unos 2 s las siguientes. También: añadir una parte, subcarpetas, archivo dañado, archivo renombrado y movido, libro eliminado, otra edición, copia idéntica, giro, carpeta borrada y el recorrido de Colecciones.
**Sin probar:** Drive, tarjeta SD, TalkBack, un teléfono real (será más lento que el emulador).
**Limitación conocida (resuelta el 2026-12-21):** cambiar de pestaña durante una importación la interrumpía, porque la biblioteca se cerraba. Ahora el estado de la biblioteca vive mientras la app está abierta, así que importar, eliminar o mover siguen aunque se cambie de pestaña. Efecto aceptado por el usuario: la búsqueda, los filtros y la colección abierta se conservan al volver a la pestaña (hasta cerrar la app).
**Error corregido (2026-12-21):** al importar, algunos proveedores de archivos responden con un error distinto del habitual cuando el documento ya no existe, y la app se cerraba. Ahora ese archivo cuenta como ilegible.

## Aviso al importar (2026-12-21)
**Pedido del usuario:** al terminar de importar, no mostrar el cuadro «Resultado de la importación». El título y el autor ya se ven al elegir los libros (en el selector o en la lista de la carpeta vinculada); basta con avisar que se importaron.
**Hecho:** si todos los archivos entran bien (libro nuevo, libro que vuelve o archivo repuesto), solo sale el aviso «Se importaron los N libros.» o «Se importó el libro.». Si alguno falla, ya estaba o se omitió, sale la lista de siempre, porque ahí hay algo que el usuario todavía no sabe.
**Efecto en RF-IMP-001** («el usuario debe recibir el resultado de cada importación»): los errores y los repetidos se siguen explicando uno por uno; para los que entran bien, el resultado es el aviso con el número. Los libros que vuelven siguen preguntando por sus notas (E-5) después del aviso.
**Código:** `LibraryViewModel.import` y `imported`, el aviso en `LibraryScreen`, el plural `import_done`.
**Verificación:** en el emulador, con tus datos copiados antes y restaurados después: dos libros nuevos → solo el aviso; uno repetido → la lista. Las 79 pruebas unitarias pasan; lint sin errores.

## Arreglos pequeños (2026-12-21, APK 0.3.3)
Primer paso del orden aprobado (`03 §8`).
- **Falta de espacio (hallazgo 6 de la auditoría):** antes salía «No se pudo leer el archivo», como si el libro estuviera dañado. Ahora, si Android responde que no queda espacio (ENOSPC) al copiar o guardar, o SQLite que la base de datos está llena, el resultado es «No hay espacio suficiente para guardarlo. Libera espacio y vuelve a importarlo.», sin «Elegir otro archivo». Una copia a medias en el almacenamiento privado se borra, como ya se hacía en la carpeta externa.
- **«Cancelar» al importar** (`08`, maqueta): en la franja del pelícano y en la pantalla del pelícano, solo si quedan libros por empezar. Se cancela entre libros: el que está en curso termina, porque cortarlo a medias podría dejar su copia sin registrar. Mientras tanto el botón dice «Cancelando…». Al final: «Importación cancelada. Se importaron N libros.», o la lista si hubo problemas.
- **Portadas sin imagen con su título:** ya estaba hecho desde el 2026-12-18 (`08`, bloque 2). La nota de pendiente estaba desactualizada.
- **Prueba automática del importador (hallazgo 5):** `BookImporterTest`, instrumentada, con EPUB mínimos generados en la prueba. Comprueba libro nuevo, repetido, eliminado que vuelve con su progreso y su favorito, archivo perdido que se repone, otra edición que se pregunta, archivo que no es EPUB y la detección de falta de espacio. Usa su propia carpeta, base de datos en memoria y ajustes propios, para no tocar los libros del usuario.
- **Fallo que encontró la prueba:** un archivo que no es EPUB (un texto o un PDF) salía como «El EPUB está dañado», en contra de RF-IMP-007. La copia temporal lleva la extensión `.epub` y Readium la tomaba por un EPUB. Ahora el importador comprueba antes que sea un ZIP, como todo EPUB, y si no lo es responde «No es un archivo EPUB compatible».

**Verificación:** 79 pruebas unitarias y 30 instrumentadas pasan (las 5 nuevas incluidas), sin desinstalar la app; lint sin errores. En el emulador, con tus datos copiados antes y restaurados después: cinco libros nuevos → «Se importaron los 5 libros.»; cuatro de 300 MB y «Cancelar» durante el segundo → «Cancelando…» y «Importación cancelada. Se importaron 2 libros.»; con el disco lleno salvo 150 MB → «No hay espacio suficiente…», sin copia a medias.
**Sin probar:** la falta de espacio en una carpeta externa o una tarjeta SD, y un teléfono real.

## Etapa 8: varios libros a la vez y portada de colecciones (2026-12-21)
**Pedido del usuario (2026-12-21):**
1. Elegir varios libros para ponerlos en una colección o quitarlos, y para añadirlos a favoritos o quitarlos.
2. Que el usuario pueda poner una imagen de portada a una colección, o dejarla con sus libros.

**Lo que ya existe:** favoritos y colecciones de un libro a la vez, al mantenerlo pulsado (F-1, C-1); selección múltiple en Mis notas (`10`, N-10), con barra de selección y borde en la ficha; la portada de una colección es la de su último libro leído.

### Decisiones aprobadas: varios libros
Aprobadas las propuestas, no las alternativas (usuario, cuestionario del 2026-12-21).

| # | Tema | Propuesta |
|---|---|---|
| V-1 | **Cómo se empieza** | Mantener pulsado sigue abriendo las opciones del libro, como en la maqueta. La hoja gana una primera fila, «Seleccionar varios», que empieza la selección con ese libro marcado. Después cada toque marca o desmarca, y la ✕ o Atrás terminan. **Alternativa:** que mantener pulsado empiece la selección, como en Mis notas, y las opciones de un libro pasen al menú de la barra. Es un paso menos para elegir varios, pero cambia F-1, C-1 y la maqueta. |
| V-2 | **Cómo se ve** | Como en Mis notas: la barra de arriba muestra cuántos hay elegidos, la ✕ y las acciones. El libro elegido lleva borde de color y una ✓ sobre la portada, y TalkBack lo anuncia. Mientras se elige, tocar un libro no lo abre y se oculta «Importar». |
| V-3 | **Favoritos** | Un botón con corazón. Si todos los elegidos ya son favoritos, quita la marca; si no, la pone a todos. Aviso «3 libros añadidos a favoritos» con «Deshacer», porque en bloque ya no es fácil recordar cuáles eran. |
| V-4 | **Colecciones** | El botón abre la lista de colecciones con casillas de tres estados: marcada (están todos), vacía (no está ninguno) y con guion (están algunos). Cada toque pasa por «todos», «ninguno» y lo que había. Se aplica con «Aceptar»; «Cancelar» no cambia nada. «Nueva colección» la crea con todos los elegidos. Así se pone y se quita en un solo lugar. **Alternativa:** dos acciones, «Añadir a colección» y «Quitar de colección», como «Etiquetar» y «Quitar etiquetas» en Mis notas. |
| V-5 | **Qué cuenta** | Solo lo que se ve, como en Mis notas: si la búsqueda o un filtro ocultan un libro elegido, no se le aplica la acción. |
| V-6 | **Datos** | Nada nuevo: se usan `books.favorite` y `collection_books` como hoy, en una sola transacción por acción. |

### Decisiones aprobadas: portada de una colección
Aprobadas las propuestas (usuario, 2026-12-21).

| # | Tema | Propuesta |
|---|---|---|
| P-1 | **De dónde sale la imagen** | Del selector de fotos de Android: no pide permisos y la app solo recibe la imagen elegida. Si el teléfono no lo tiene, se abre el selector de archivos. |
| P-2 | **Dónde se guarda** | Una copia reducida (unos 600 px de alto, JPEG) en el almacenamiento privado de la app. Sigue ahí aunque borres la foto de la galería, y ocupa poco. |
| P-3 | **Recorte** | Automático, al centro y con la forma de una portada (2:3). Sin editor de recorte: haría falta una biblioteca nueva o mucho código. **Sustituida por R-1 (2026-12-22):** el usuario elige el encuadre. |
| P-4 | **Dónde se cambia** | En el menú ⋮ de cada colección: «Cambiar portada», con «Elegir imagen» y «Usar sus libros» (vuelve a la de ahora). |
| P-5 | **Datos** | Columna nueva `cover` en `collections`, vacía si usa sus libros. Base de datos v15 con migración automática y compatible: las colecciones que ya existen siguen con sus libros. Al eliminar una colección, su imagen se borra cuando ya no se puede deshacer (C-5). |
| P-6 | **Copias de seguridad** | Las imágenes tendrán que ir en la copia (Fase 7). Por eso conviene hacer esta etapa antes de las copias. |

### Dudas
1. «Dejar el conjunto de libros». Decidido (usuario, 2026-12-21): una **pila** con hasta tres portadas de la colección, un poco desplazadas.
2. Dónde se ve la portada. Decidido (usuario, 2026-12-21): la pantalla «Colecciones» pasa a una **cuadrícula con portadas grandes**, como la biblioteca. Es un cambio sobre la maqueta (`08`).
3. ~~¿Cuándo se hace?~~ Decidido (usuario, 2026-12-21): después de los arreglos pequeños y antes de las copias de seguridad.

### Sugerencias (no pedidas; no aprobadas, no se hicieron)
- «Seleccionar todo» en la barra. Con la búsqueda permite, por ejemplo, buscar «Dostoyevski», elegir todos y ponerlos en una colección de una vez.
- Dentro de una colección abierta, una acción directa: «Quitar de “Clásicos”».
- Si el mosaico es lo que quieres: en la miniatura actual, cuatro portadas quedan muy pequeñas (unos 29 × 43 dp cada una). Una pila de hasta tres portadas un poco desplazadas se lee mejor.

### Resultado (2026-12-21)
**Varios libros:**
- Mantener pulsado un libro → «Seleccionar varios», la primera fila de la hoja (V-1). Después cada toque elige o quita, y la ✕ o Atrás terminan. Mientras tanto «Importar» se oculta y tocar un libro no lo abre.
- Arriba, la barra de Mis notas con «N libros», el corazón y el icono de colecciones (V-2).
- **Cambio sobre V-2:** el libro elegido no lleva borde, porque el borde ya marca los terminados. En la cuadrícula la portada se tiñe y lleva una ✓; en la lista, la fila cambia de fondo. TalkBack lo anuncia como seleccionado.
- **Corazón (V-3):** vacío si alguno no es favorito; al tocarlo, todos pasan a favoritos. Si ya lo eran todos, se quita la marca. El aviso lleva «Deshacer», que devuelve a cada libro lo que tenía.
- **Colecciones (V-4):** «Colecciones de N libros», con casillas de tres estados y «Nueva colección». Un nombre que ya existe marca esa colección en lugar de crear otra. «Aceptar» aplica todo en una transacción y avisa «Colecciones actualizadas.»; «Cancelar» no cambia nada. Lo elegido se conserva al girar la pantalla.
- Solo cuentan los libros visibles (V-5).

**Portada de una colección:**
- La pantalla «Colecciones» es una cuadrícula como la biblioteca. Cada colección muestra:
  - con imagen elegida, esa imagen;
  - con un libro, su portada;
  - con dos o más, la pila de las tres últimas leídas;
  - sin libros, el icono de colección.
- **Cambio sobre P-4:** el menú ⋮ (o mantener pulsada la colección) tiene «Elegir portada» y «Usar las portadas de sus libros», sin un submenú «Cambiar portada». La segunda solo sale si hay una imagen elegida.
- **P-1 a P-3:** selector de fotos de Android, sin permisos. La imagen se recorta al centro a 2:3 y se guarda como JPEG de 400 × 600 en `files/collection-covers/`, con la misma medida que las portadas de los libros. Respeta la orientación de las fotos de la cámara. Si no se puede leer, avisa «No se pudo usar esa imagen.».
- **P-5:** columna `cover_path` en `collections`, base de datos v15 con migración automática. La imagen anterior se borra al cambiarla o al volver a sus libros. Al eliminar la colección, la imagen se borra cuando termina el aviso de «Deshacer» o al salir de la pantalla. Si al deshacer los libros se unen a otra colección con el mismo nombre, la imagen también se borra.

**Código:**
- `LibraryViewModel`: `selection`, `toggleFavoriteSelection`, `setSelectionCollections`.
- `CollectionDao.setBooks` y `setCover`; `CollectionRepository.setBooks`, `setCover`, `clearCover` y `discard`; `CollectionCovers`, que es nueva.
- `CollectionsScreen`: `CollectionCell`, `CollectionCover` y `CollectionsBatchDialog`.
- `CoverImage` en `BookCover`, compartida por libros y colecciones; `SelectionBar` en `Tags`, que ahora acepta su título.

**Verificación:**
- 79 pruebas unitarias y 32 instrumentadas pasan, entre ellas 2 nuevas en `CollectionDaoTest`:
  - varios libros que entran y salen;
  - una foto apaisada que queda en 400 × 600, y su imagen que se borra al cambiarla, al volver a sus libros y al eliminar sin deshacer.
- Lint sin errores.
- En el emulador, con tus datos copiados antes y restaurados después:
  - selección y «Deshacer» de favoritos;
  - colecciones con «Aceptar», con «Cancelar» y con giro de pantalla;
  - el ciclo del guion;
  - Atrás;
  - la vista de lista;
  - elegir una foto, volver a sus libros, eliminar con y sin «Deshacer», y salir con el aviso a la vista.
- La migración a v15 se probó con tu base de datos real: todo igual, con la columna nueva vacía.

**Límites conocidos:**
- Si Android cierra la app mientras dura el aviso de «Deshacer», la imagen de la colección eliminada queda en la carpeta sin uso (unos 10 a 60 KB). No se ve ni molesta.
- La imagen no se puede recortar a mano (P-3).
- Las copias de seguridad tendrán que incluir `files/collection-covers/` (P-6, `03` §5).

## Colecciones a juego con la biblioteca y encuadre de la portada (2026-12-22, APK 0.3.5)
**Pedido del usuario (2026-12-22),** después de probar la 0.3.4 en el teléfono sin problemas:
1. Que la pantalla «Colecciones» vaya a juego con la biblioteca.
2. Que el usuario pueda elegir qué parte de la imagen queda de portada.

### Decisiones aprobadas
Se aprobaron las recomendadas (usuario, cuestionario del 2026-12-22).

| # | Tema | Decisión |
|---|---|---|
| A-1 | **Cabecera** | Título grande con el filete doble de la biblioteca, más la flecha para volver. La flecha se quitó al pasar Colecciones a la barra (T-1). |
| A-2 | **Fichas y opciones** | Nombre y «N libros» bajo la portada, como el título y el autor de un libro, sin el ⋮. Mantener pulsada una colección abre una hoja con iconos como la del libro: «Cambiar nombre», «Elegir portada», «Usar las portadas de sus libros» (solo con imagen elegida) y «Eliminar» («Sus libros siguen en la biblioteca»). |
| A-3 | **Colección vacía** | Tela con su nombre, como un libro sin portada, en lugar de la caja gris con el icono. |
| A-4 | **Cuadrícula o lista** | La misma elección que la biblioteca, con el mismo botón arriba. Sin ajustes nuevos. |
| R-1 | **Encuadre** | Al elegir la foto se abre «Ajustar portada»: un marco fijo con forma de portada; la foto se mueve con un dedo y se amplía con dos. «Usar» sin tocarla la deja centrada, como antes. Pantalla propia, sin bibliotecas nuevas (uCrop y CanHub usan vistas antiguas que no combinan con el diseño). Sustituye a P-3. |
| R-2 | **Reencuadrar** | Volviendo a «Elegir portada». No se guarda la foto original. |

### Resultado (2026-12-22)
- **Colecciones:** cabecera, fichas, hoja, tela y lista como se acordó.
  - `SectionTopBar` acepta la flecha de volver.
  - La tela de los libros (`ClothCover`) y las filas de la hoja (`Option`) se comparten con las colecciones.
- **Encuadre:**
  - La foto se lee una vez, reducida a 2048 px por el lado largo (`CollectionCovers.load`), y queda en el ViewModel mientras se ajusta. Así, girar el teléfono no la vuelve a leer, y el encuadre se conserva.
  - Se puede ampliar hasta que el recorte mida 200 px de ancho, para que la portada no salga borrosa. El marco nunca sale de la imagen.
  - Lo que queda en el marco se guarda como antes: JPEG de 400 × 600 (`CollectionCovers.save`).
  - La cuenta del encuadre está en `CoverFrame` y se prueba sin Android.
- La ventana de «Ajustar portada» pone los iconos de la barra de estado acordes con el tema, como `MainActivity`.

**Verificación:**
- 83 pruebas unitarias pasan, 4 de ellas nuevas (`CoverFrameTest`):
  - centrado;
  - límites de la imagen;
  - límite de ampliación;
  - el punto bajo los dedos no se mueve al ampliar.
- Las 32 pruebas instrumentadas pasan. `CollectionDaoTest` ahora comprueba la lectura reducida y que la portada sea la parte elegida (lado azul o rojo de una foto partida).
- Lint sin errores.
- En el emulador, con tus datos copiados antes y restaurados después (md5 comprobado):
  - cabecera, tela y hoja;
  - una foto vertical arrastrada hasta abajo, girada en los dos sentidos y usada: la portada guardada es la parte elegida;
  - «Cancelar» sin cambios;
  - «Usar las portadas de sus libros»;
  - la lista compartida con la biblioteca.

**Sin probar en el emulador:** ampliar con dos dedos, porque `adb` no simula dos dedos. La cuenta está cubierta por las pruebas unitarias; falta el teléfono.
**Límite:** con TalkBack no se puede mover el encuadre; «Usar» deja la portada centrada.

## Llenar una colección vacía (2026-12-22, APK 0.3.5)
**Pedido del usuario (2026-12-22):** con una colección vacía abierta, que el botón «Importar» pase a «Seleccionar libros» y permita elegir libros para ponerlos en ella.

**Decisiones mías, pequeñas y revisables:**
- El botón se llama «Seleccionar libros», como lo pidió el usuario, y solo cambia con la colección vacía. Con libros sigue siendo «Importar».
- Abre una pantalla «Añadir a «nombre»» con toda la biblioteca, sin filtros, en el orden y la vista (cuadrícula o lista) elegidos. Cada toque marca o quita un libro con la ✓ de la selección de varios (etapa 8).
- Arriba se ve cuántos hay elegidos. «Añadir» se activa con uno o más; la ✕ o Atrás cierran sin cambiar nada.
- Al añadir, la colección muestra sus libros y avisa «Se añadieron N libros a la colección.».
- El mensaje de la colección vacía ahora dice «Toca «Seleccionar libros» para elegir los que van en ella.».

**Código:**
- `AddBooksDialog`, que es nuevo.
- `BookCollection` acepta `picking`.
- `LibraryViewModel`: `library` y `addToCollection`.
- `DialogSystemBars` en `SectionTopBar.kt`, compartido con «Ajustar portada».

**Verificación:**
- En el emulador, con tus datos copiados antes y restaurados después (md5 comprobado):
  - colección vacía → «Seleccionar libros» y el mensaje nuevo;
  - «Añadir» desactivado sin libros elegidos;
  - dos libros elegidos, con «2 libros» arriba, también tras girar en los dos sentidos;
  - «Añadir» → el aviso, los dos libros en la colección y otra vez «Importar».
- 83 pruebas unitarias pasan; lint sin errores.

**Sugerencia (no pedida):** el mismo botón en una colección que ya tiene libros, mostrando solo los que faltan. Se hizo dentro de la pantalla de una colección (T-6).

## Colecciones en la barra y fijadas en la biblioteca (2026-12-22, APK 0.3.5)
**Pedido del usuario (2026-12-22):** que las colecciones estén en la parte de abajo y tengan una opción para fijarlas; las fijadas salen como los filtros que hay ahora en la biblioteca.

### Decisiones aprobadas
Del cuestionario del 2026-12-22. T-2 y T-3 no son la opción que yo recomendaba.

| # | Tema | Decisión |
|---|---|---|
| T-1 | **Pestaña** | Colecciones vuelve a la barra inferior: Biblioteca, Colecciones, Notas y Ajustes. Deshace lo pedido el 2026-12-18 (`08`). Como pestaña, ya no lleva la flecha de volver. |
| T-2 | **Abrir una colección** | Desde su pestaña, en una pantalla propia con sus libros, sin salir de Colecciones. Yo recomendaba abrirla en la biblioteca como filtro. |
| T-3 | **Fijadas al actualizar** | Ninguna. Tras actualizar, la biblioteca solo tiene «Todos» y «Favoritos» hasta que se fije alguna. Las nuevas también empiezan sin fijar. |
| T-4 | **Chip «Colecciones»** | Se quita de la fila de filtros: la pestaña ya lleva a ellas. |
| T-5 | **Mantener pulsado un libro dentro de una colección** | La hoja de siempre, con «Quitar de esta colección» y sin «Seleccionar varios». |
| T-6 | **Añadir libros dentro de una colección** | «Seleccionar libros» siempre, con solo los libros que faltan. No sale si ya están todos. |

**Decisiones mías, pequeñas y revisables:**
- Se fija y se deja de fijar desde la hoja de la colección: «Fijar en la biblioteca» («Sale como filtro junto a Favoritos») o «Dejar de fijar».
- Si se deja de fijar la colección cuyo filtro está puesto, su chip sigue hasta que se quita el filtro. Así no desaparece de golpe un filtro activo.
- En la biblioteca, el chip de una colección fijada y vacía sigue cambiando «Importar» por «Seleccionar libros» («Llenar una colección vacía»).
- La pantalla de la colección usa el orden y la vista (cuadrícula o lista) de la biblioteca, sin búsqueda ni filtros. La barra inferior no se ve en ella, como en las demás pantallas que se abren desde una pestaña.
- Tras «Quitar de esta colección» no hay aviso ni «Deshacer»: el libro desaparece de la vista y se puede volver a añadir.

### Resultado (2026-12-22)
- **Base de datos v16:** `collections.pinned`, con migración automática; las existentes quedan sin fijar.
- **Pantalla nueva** `CollectionBooksScreen`, con la ruta `Route.CollectionBooks`.
- **Hoja de un libro y sus diálogos** (colecciones, estado, mover, eliminar, recuperar notas): pasaron de `LibraryScreen` a `BookActions`, que comparten la biblioteca y la colección. También se comparten los avisos breves (`LibraryNotices`) y el botón de cuadrícula o lista (`GridToggle`).
- **Se quitó lo que ya no se usa:** el paso de la colección elegida de su pantalla a la biblioteca (`pendingCollection`, `openCollection`) y el chip «Colecciones».

### Verificación
- 83 pruebas unitarias y 33 instrumentadas pasan; lint sin errores. La prueba nueva comprueba que una colección empieza sin fijar y que la marca sobrevive a deshacer su eliminación.
- **Migración 15 → 16 con tus datos del emulador:** todas las tablas tienen las mismas filas que la copia, y las 2 colecciones quedan sin fijar.
- **En el emulador:**
  - la barra tiene cuatro pestañas, y la biblioteca solo «Todos» y «Favoritos»;
  - fijar «gsdrfg» → aparece su chip;
  - abrir «fefewfew» → sus libros y «Seleccionar libros»;
  - mantener pulsado un libro → hoja sin «Seleccionar varios» y con «Quitar de esta colección»; quitarlo → el estado vacío;
  - añadir uno → aviso;
  - girar en los dos sentidos;
  - abrir un libro y volver: lector → colección → Colecciones → Biblioteca;
  - dejar de fijar con su filtro puesto → el chip sigue hasta tocar «Todos».
- Tus datos, copiados antes y restaurados después (md5 comprobado).

### Sugerencias (no pedidas; no aprobadas, no se hicieron)
- Una marca de chincheta en las colecciones fijadas, en la pestaña Colecciones. **Pedida por el usuario el 2026-12-22**; hecha en la 0.3.7 (`08`, M-23).
- Las opciones de la colección (nombre, portada, fijar) también dentro de su pantalla.

## Carpeta de Atril y varios libros a la vez (aprobado el 2026-12-24; se empieza el 2026-12-25)

**Pedido por el usuario:**
1. Una carpeta de Atril con esta estructura:
   ```
   metanoia-atril/
   ├── libros/
   └── respaldos/
   ```
2. Que mover un libro al almacenamiento de la app lo lleve a `libros`.
3. Elegir varios libros y moverlos a la carpeta.
4. Elegir varios libros y eliminarlos.

**Lo que ya existe:** «Seleccionar varios» en la biblioteca, con favoritos y colecciones (V-1 a V-6); mover y eliminar de uno en uno (`BookMover`, `BookFiles.delete`); una carpeta para los libros y otra para las copias, que se eligen por separado en Ajustes.

**Decidido (usuario, cuestionario del 2026-12-24):**

| Tema | Decisión |
|---|---|
| **Dónde está** | A la vista, en la raíz del teléfono, con el nombre `metanoia-atril`. |
| **Almacenamiento privado** | Desaparece como opción: lo que hoy va ahí irá a `libros`. **Cambia RF-IMP-002.** |
| **Copias de seguridad** | Las que se crean van a `respaldos`; también la que se elige para restaurar. |
| **Libros y copias de ahora** | Al crear la carpeta, Atril pregunta una sola vez si los mueve, con avance y cancelar. Si no, se quedan donde están. |
| **Eliminar varios** | Una casilla sin marcar para borrar también los archivos de la carpeta, como con un solo libro (E-2). |

**Cuándo se crea (usuario, 2026-12-24):** en una pantalla, la primera vez que se abre Atril. Al instalar no se puede: una app no hace nada hasta que se abre.

**Con un botón, sin escribir nada:** «Crear carpeta» abre el selector en la raíz con el nombre `metanoia-atril` ya puesto (`ACTION_CREATE_DOCUMENT` con el tipo de carpeta) y el usuario pulsa «Guardar». Después se abre dentro de ella (`ACTION_OPEN_DOCUMENT_TREE` con `EXTRA_INITIAL_URI`) y pulsa «Usar esta carpeta» y «Permitir». Atril crea `libros` y `respaldos`. Los dos pasos probados en el emulador (API 37) lanzando los selectores a mano, no desde Atril. Crear una carpeta así no está descrito en la documentación de Android: si en algún teléfono falla, se crea a mano en el selector. Si la carpeta ya existe, por ejemplo al reinstalar, hay que ofrecer «Ya la tengo» para ir directo al segundo paso.

**Comprobado en el emulador (API 37, 2026-12-24):** el selector no deja usar la raíz, pero sí crear `metanoia-atril` en ella y usarla; el permiso queda solo sobre esa carpeta. Mover un libro ahí funciona con la 0.3.27. Falta comprobar que Atril cree dentro `libros` y `respaldos`.

**A tener en cuenta:** la búsqueda de libros nuevos y la carpeta de las copias (`12`, C-7) tendrían que apuntar a las nuevas. Si el usuario borra la carpeta o retira el permiso, hay que volver a pedirla, porque ya no habrá almacenamiento privado al que recurrir. Mover varios necesita avance, poder cancelar y pararse si no hay espacio.

**Encontrado al dibujar la maqueta (2026-12-24):** los ajustes solo recuerdan una carpeta de copias. Al pasar a `respaldos` (0.3.28), las copias de la carpeta anterior dejarían de salir en la lista y la pregunta de moverlas (0.3.34, K-5) no sabría dónde buscarlas. La etapa 1 tiene que guardar cuál era la carpeta anterior; hasta la 0.3.34, esas copias se restauran con «Elegir un archivo».

**Maqueta aprobada (usuario, 2026-12-24):** `diseno/atril-aves.html`, sección «Carpeta de Atril», y en Biblioteca, mover y eliminar varios. **Confirmado el mismo día:** «Ya la tengo» y «Elegir otra…» admiten una carpeta con otro nombre o en la tarjeta SD; Atril crea dentro `libros` y `respaldos`.

### Plan por etapas (aprobado, usuario, 2026-12-24; la etapa 2 se añadió el mismo día y corre las demás)

| Etapa | Contenido | APK |
|---|---|---|
| 1 | **La carpeta. Hecha en la 0.3.28;** pruebas del teléfono 122 a 129 pasadas, la 130 (tarjeta SD) pendiente. Maqueta de las pantallas nuevas y comprobar desde Atril los selectores, crear `libros` y `respaldos`, y que el permiso siga tras reiniciar. Después: la pantalla de la primera vez («Crear carpeta», «Ya la tengo», «Ahora no»); importar guarda en `libros` y las copias en `respaldos`; el almacenamiento privado sale de Ajustes y de mover; aviso para crearla o elegirla otra vez si se borra o se pierde el permiso. | 0.3.28 |
| 2 | **Hojas de opciones, libros parecidos y archivos que faltan.** **Hecha en la 0.3.29;** pruebas del teléfono 131 a 138 pasadas (usuario, 2026-12-24); de la 132 sale un cambio en RF-NOT-006, para la 0.3.30. Detalle en «Etapa 2», más abajo. | 0.3.29 |
| 3 | **Mover varios.** **Hecha en la 0.3.34;** pruebas del teléfono 163 a 169 pasadas (usuario, 2026-12-24). «Mover» en la barra de «Seleccionar varios», con «Moviendo 2 de 5…» y «Cancelar» entre un libro y otro; se para si no hay espacio y dice cuántos movió. Con lo mismo, la pregunta de una sola vez para pasar los libros y las copias que ya hay. | 0.3.34 |
| 4 | **Eliminar varios.** **Hecha en la 0.3.35;** pruebas del teléfono 170 a 175 pasadas (usuario, 2026-12-24). «Eliminar» en la misma barra, con el número de libros y la casilla sin marcar. | 0.3.35 |

Las 0.3.30 a 0.3.33 van entre la 2 y la 3: cambian las notas (`10`, tres últimas secciones), ordenan Ajustes y añaden el tamaño de la letra de la app (`08`, M-40 y M-41) (usuario, 2026-12-24).

Cada etapa se entrega con sus pruebas de teléfono y no empieza la siguiente hasta que pasen.

**Aprobadas (usuario, 2026-12-24):**

| # | Tema | Decisión |
|---|---|---|
| K-1 | **«Ahora no» en la primera pantalla** | Se puede entrar, leer y ver todo. Al importar o crear una copia se vuelve a pedir la carpeta, porque ya no hay otro sitio donde guardar. |
| K-2 | **La carpeta de libros elegida hoy** | Deja de vigilarse: Atril solo busca libros nuevos en `libros`. Los que ya se añadieron siguen abriéndose desde donde están, aunque no se muevan (V-8). |
| K-3 | **Mover un libro a otra carpeta** | «Elegir carpeta…» se conserva al cambiar la ubicación de uno o varios libros. Ya existe y no estorba. |
| K-4 | **Restaurar un archivo de otro sitio** | Al pulsar «Restaurar» se guarda una copia en `respaldos`, si no estaba. Con solo mirar la vista previa, no. |
| K-5 | **La pregunta de mover lo que ya hay** | Tres casillas marcadas, cada una con su número: libros dentro de Atril, libros de otras carpetas y copias de seguridad. Así se pueden dejar los de otras carpetas donde están. |
| K-6 | **Eliminar varios, con alguno todavía dentro de Atril** | Su archivo se borra siempre, como hoy (E-2), y la confirmación dice cuántos son. |

**Cómo se hará:**
- Sin cambios en la base de datos, permisos ni bibliotecas. `libros` y `respaldos` se guardan en ajustes nuevos, que tampoco van en las copias. Los dos de antes no se reutilizan (cambio sobre lo previsto): el de las copias hace falta para la pregunta de la 0.3.34 (K-5).
- `BookFiles`, `BookFolder` y `BackupStore` suponen que la carpeta es la que eligió el usuario. Tendrán que aceptar una de dentro.
- Mover varios repite `BookMover.move`, que ya copia, comprueba y solo entonces borra. Las copias de seguridad se mueven igual.
- `StorageLocation.PRIVATE` se queda en la base: lo usan los libros que no se muevan y los que vienen de una copia sin su archivo.

**Riesgos:**
- Crear la carpeta con el nombre ya puesto funciona en los emuladores de Android 10 y 17 (2026-12-27), pero Android no lo documenta. Si en algún teléfono falla, se crea a mano en el selector.
- Un archivo a la vista lo puede borrar o cambiar otra app o el propio usuario. El libro sale entonces como «Falta el archivo».

### Resultado de la etapa 1 (0.3.28, 2026-12-24)

- **Primera vez:** pantalla completa al abrir, también al actualizar. Si se sale después de crear la carpeta y antes de permitirla, la siguiente vez dice «Falta un paso» y va directo al permiso.
- **Se comprueba al abrir Atril, al importar y al crear una copia.** Si faltan solo `libros` o `respaldos`, se crean otra vez sin preguntar. Si falta la carpeta, «No encuentro tu carpeta»; su dirección no se olvida, porque puede ser una tarjeta SD que se ha sacado.
- **Lo que se estaba haciendo sigue después:** importar, crear la copia o el libro recibido con Compartir o Abrir con, también al girar la pantalla.
- **Si ya hay una `metanoia-atril`** y se pulsa «Crear carpeta», Android crea `metanoia-atril (1)`. Atril no puede saberlo antes de tener permiso; para eso está «Ya la tengo».
- **Hasta la 0.3.34,** las copias hechas en la carpeta anterior no salen en la lista: se restauran con «Elegir un archivo».
- Código: `data/book/AtrilFolder.kt` (estado y preparación) y `ui/folder/` (pantalla y diálogo de Ajustes). `StorageLocationDialog` desaparece.

**Verificación:** 67 pruebas instrumentadas, con las nuevas de la carpeta, importar y mover a `libros`, y guardar en `respaldos`. En el emulador (API 37), con los selectores reales abiertos desde Atril: crear, salir antes del permiso, permitir, importar, crear una copia, mover un libro de dentro de Atril, reiniciar el teléfono, perder y recuperar la carpeta, compartir un libro sin carpeta, «Ya la tengo» con otro nombre, restaurar una copia de otro sitio, «Ahora no», letra al 200 %, pantalla girada y tema oscuro. El APK firmado se instaló encima de la 0.3.27: conserva el libro que tenía, crea la carpeta, lo mueve, detecta un EPUB dejado en `libros` y hace una copia. 125 pruebas unitarias pasan y lint no da errores. **Sin probar:** tarjeta SD y Android 10 a 16.

### Etapa 2 (0.3.29): hojas de opciones, libros parecidos y archivos que faltan

**Confirmado (usuario, 2026-12-24, al probar la 0.3.28):**
1. El menú de «Importar» y los dos menús desplegables de Mis notas pasan a ser una hoja inferior con iconos, como las opciones de un libro.
2. Varios libros parecidos: una sola lista al final, con casillas sin marcar y «Marcar todos». Con uno solo, el aviso actual. Cambia D-3.
3. Al revisar la carpeta se detectan también los libros cuyo archivo ya no está, incluidos los guardados fuera de `libros`:
   - Salen con «Falta el archivo», sin borrar su progreso ni sus notas.
   - Al tocarlos se explica qué pasó y se ofrece «Buscar el archivo».
   - Si el archivo vuelve, aunque tenga otro nombre, se vincula solo.
   - Si no se puede leer la carpeta entera, no se marca ningún libro: solo «No encuentro tu carpeta».
   - La revisión no puede hacer lenta la biblioteca.

**Aprobado con la maqueta (usuario, 2026-12-24), en `diseno/atril-aves.html`:**
- «Buscar el archivo» solo acepta el mismo EPUB, comparado por su contenido. Lo guarda en `libros` y abre el libro donde iba. Otra edición no vale: las notas podrían quedar fuera de sitio, y «Sustituir» (D-4 a D-9) sigue aplazado.
- La explicación cambia según el caso: ya no está en `libros`, ya no está en otra carpeta (dice cuál) o llegó con una copia de seguridad, que no guarda los EPUB.

**Decidido (usuario, 2026-12-24), las dos según lo recomendado:**

| # | Tema | Decisión |
|---|---|---|
| P-1 | **Otra carpeta que no se puede leer,** por ejemplo en una tarjeta SD que se ha sacado | Marcar sus libros. «No encuentro tu carpeta» solo habla de la carpeta de Atril; sin la marca no habría aviso. Se quita sola al volver. |
| P-2 | **Archivo que cambia de nombre fuera de `libros`** | No buscarlo solo: habría que leer enteros los EPUB de esas carpetas, que ya no se vigilan (K-2). Vuelve con «Buscar el archivo», dejándolo en `libros` o con su nombre y sitio de antes. |

**Cómo se hará:**
- Sin cambios en la base de datos: qué archivos faltan se calcula en cada revisión y no se guarda, así que una marca equivocada no puede quedarse.
- Para `libros` basta comparar con la lista que la revisión ya lee, sin abrir nada más. Para los demás, una consulta por libro, en segundo plano y con la biblioteca ya a la vista.
- La explicación y «Buscar el archivo» van en la pantalla que ya sale al no poder abrir un libro; así sirven también al llegar desde una nota.

**Límite:** si otra app cambia el EPUB por dentro (Calibre, al editar los datos del libro), ya no es el mismo archivo y Atril no lo reconoce.

### Resultado de la etapa 2 (0.3.29, 2026-12-24)

- **Hojas:** `OptionsSheet` y `Option` (`ui/library/BookOptionsSheet.kt`) sirven para «Importar», Mis notas y una nota. No queda ningún menú desplegable en esas pantallas.
- **Libros parecidos:** la importación guarda todos y pregunta una vez al final (`LibraryViewModel.resolveSimilar`).
- **Archivos que faltan:** `BookFolder.refresh` los calcula y `BookFiles.missing` los tiene en memoria. La marca se quita al guardar el archivo, sin esperar a otra revisión. Un libro sin su archivo no ofrece «Cambiar la ubicación del archivo».
- **Al tocarlos:** `ui/reader/MissingFileScreen.kt`. Si lo que falta es la carpeta de Atril entera, sale «No encuentro tu carpeta», y el libro se abre en cuanto vuelve.
- **Libro en otra carpeta:** la explicación añade que quizá esa carpeta no se puede abrir ahora, como la de una tarjeta SD que se ha sacado (P-1).

**Medido en el emulador (API 37):** 300 libros en `libros`, 0,25 s; con otros 300 en otra carpeta, 1,2 s; con otros 300 cuyo archivo falta, 3,2 s. Todo en segundo plano. Se pregunta si el archivo existe en vez de abrirlo: cuesta menos de la mitad.

**Verificación:** 73 pruebas instrumentadas, 6 de ellas nuevas (marcar y volver con otro nombre, carpeta ilegible, fuera de `libros`, buscar el archivo, quitar la marca y varios parecidos), y 125 unitarias; lint sin errores. En el emulador, con los selectores reales: las tres hojas, varios parecidos, elegir un archivo equivocado y el bueno, un libro en otra carpeta y otro dentro de Atril, carpeta entera perdida y recuperada, y letra al 200 % con la pantalla girada. El APK firmado se instaló encima de la 0.3.28, y con él se buscó el archivo de un libro perdido, el de uno llegado con una copia y el de otro abierto desde una nota, también en un tema de noche. **Sin probar:** tarjeta SD y Android 10 a 16.

### Resultado de la etapa 3 (0.3.34, 2026-12-24)

- **Mover varios:** `LibraryViewModel.moveAll` repite `BookMover.move` libro por libro. Se para si no hay espacio o no se puede escribir en el destino; si un archivo no se puede leer, sigue con los demás. Al terminar, un aviso breve; si algo no fue bien, una ventana con cuántos pasaron y por qué no los otros.
- **La pregunta de una sola vez (K-5):** sale en la biblioteca con la carpeta ya lista. No cuenta los libros cuyo archivo falta. Si no hay nada fuera, se da por hecha. Tocar fuera de la ventana no es una respuesta: vuelve a salir al abrir Atril.
- **Copias de seguridad:** se mueven antes que los libros, porque después no hay otra forma de hacerlo desde Atril. Solo se borra la anterior con la nueva comprobada; si ya estaba en `respaldos`, no se repite (`BackupStore.moveHere`).
- El ajuste de que ya se preguntó no va en las copias de seguridad.

**Verificación:** 83 pruebas instrumentadas, 6 de ellas nuevas (los que ya están en el destino, sin espacio, un archivo ilegible, cancelar, lo de antes y nada que preguntar), y las unitarias; lint sin errores. En el emulador (API 37), con los selectores reales: actualizar la 0.3.24 con tres libros dentro de Atril, cerrar la pregunta sin responder, moverlos, mover dos a otra carpeta y devolverlos. Con el APK firmado, encima de la 0.3.33: tres libros de 250 MB, con el avance y «Cancelar». **Sin probar:** mover copias de seguridad desde una carpeta real (solo con la de prueba), tarjeta SD y Android 10 a 16.

### Resultado de la etapa 4 (0.3.35, 2026-12-24)

- **Eliminar varios:** `LibraryViewModel.deleteSelection` repite `BookRepository.delete`, con las reglas de un solo libro (E-1 a E-4). Con uno elegido sale la ventana de siempre. Un aviso dice cuántos se eliminaron, o cuántos archivos no se pudieron borrar; el que ya faltaba no cuenta como fallo.
- **Corregido de la etapa 3:** la pregunta de mover lo que ya hay, cerrada sin responder, volvía a salir al girar la pantalla.

**Verificación:** 126 pruebas unitarias y 84 instrumentadas (1 nueva); lint sin errores. En el emulador (API 37): un libro en `libros` y otro dentro de Atril eliminados sin marcar la casilla, volver a añadir el que quedó en la carpeta, con su progreso, y letra al 200 %. **Sin probar:** tarjeta SD y Android 10 a 16.
