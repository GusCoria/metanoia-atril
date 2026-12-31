# Fase 6: buscar en el libro, marcadores y «Mis marcadores»

Base: RF-MAR-001 a 010 (`01`, §5) y «Buscar dentro del libro», pedido por el usuario el 2026-12-28 (`03`, §9). Maqueta: `diseno/atril-aves.html`, secciones «Buscar en el libro», «Marcadores y Mis marcadores» y, en «Lector», «Color propio».
**Estado:** pantallas y decisiones MA-1 a MA-14 **aprobadas (usuario, 2026-12-28)**. Etapa 1 hecha en la 0.3.51 y probada en el teléfono; etapa 2 hecha en la 0.3.57 y probada en el teléfono; etapa 3 hecha en la 0.3.58 y probada en el teléfono; etapa 4 hecha en la 0.3.59 y probada en el teléfono; etapa 5 (TalkBack) hecha en la 0.3.60 y la 0.3.61, y probada en el emulador. **Fase cerrada y subida a `develop` el 2026-12-29.**

## Ya decidido

| Tema | Decisión | Dónde |
|---|---|---|
| Pestaña | «Marcadores», la quinta de la barra inferior | `08`, M-1 |
| Barra del lector | Seis iconos: índice, nueva nota, cinta, escuchar, marca y «Aa» | `08`, M-2 |
| Aspecto | Cinta para los marcadores; bandera para la marca «dónde me quedé». La cinta roja sale solo en páginas marcadas | `08`, M-4 |
| Colores propios | «+» con rojo, verde, azul y código; hasta cinco; mantener pulsado uno lo quita de la lista | `08`, M-6 |
| Eliminar | Sin papelera, con Deshacer unos segundos | RF-MAR-008 |
| Varios a la vez | Solo eliminar; no se exportan | RF-MAR-009 |
| Libro eliminado o sin su archivo | Sus marcadores y resaltados se ocultan, y vuelven con él | RF-MAR-007 |
| Resaltados | Ya existen en el lector: crear, cambiar el color, crear nota y eliminar con Deshacer | `10`, etapa 4 |

## Lo que encontré al preparar el plan

Medí el buscador que trae Readium (`StringSearchService`) con una prueba temporal, ya borrada, en el emulador de Android 17. Los libros eran inventados. Un teléfono puede tardar más.

| Libro | Una palabra que sale una vez | Una frecuente | Primer resultado de la frecuente |
|---|---|---|---|
| 2,2 millones de letras, 130 capítulos (como el Quijote) | 1,9 s | 5420 resultados en 5 s | 0,04 s |
| 5,3 millones, 300 capítulos | 4,1 s | 12 836 en 12,5 s | 0,03 s |
| 2,1 millones en un solo capítulo | 0,6 s | 5182 en 4,8 s | 4,8 s |

- **Va por capítulos,** así que los resultados pueden ir saliendo mientras busca.
- **Lo lento es cada resultado, no el libro:** «de» no terminó en 25 s. Hace falta un tope (MA-4).
- **No distingue mayúsculas ni acentos,** y sí la «ñ» de la «n» en un libro en español. En la Biblioteca y en Mis notas, «n» encuentra también «ñ»; aquí no.
- **Encuentra** palabras partidas por cursivas o guiones ocultos, con cualquier apóstrofo y también dentro de otras. **No** cambia unas comillas por otras: «"» no encuentra «“».
- **El salto exacto,** que era la duda, funciona: ver «Etapa 1», al final.

## Decisiones aprobadas (2026-12-28)

| # | Tema | Decisión | Alternativa descartada |
|---|---|---|---|
| MA-1 | **Dónde va la lupa** | Arriba a la derecha, junto al título, cuando se ven los controles. En la barra de abajo no cabe un séptimo icono en un teléfono de ancho normal. | Dentro del índice: un toque más y menos a la vista. |
| MA-2 | **Cuándo busca** | Al pulsar la lupa del teclado, desde dos letras; desde una con «Palabra completa» (0.3.54). | Mientras escribes, como en la Biblioteca: cada letra leería otra vez el libro entero. |
| MA-3 | **Qué encuentra** | Sin importar mayúsculas ni acentos, y también partes de palabras: «gigante» en «gigantes». Con «Palabra completa», solo palabras enteras (0.3.53). | Solo palabras enteras: dejaría fuera los plurales. |
| MA-4 | **Tope** | Los primeros 500 resultados, con un aviso para escribir algo más. | Sin tope: con «de», más de medio minuto y una lista inútil. |
| MA-5 | **Al tocar un resultado** | El libro se abre ahí, con la palabra marcada y una barra: lista, anterior, «3 de 41», siguiente y ✕. «Volver a la página 18» te devuelve adonde leías. | Solo saltar, como el índice: perderías tu página. |
| MA-6 | **Si suena la voz** | Se pausa al abrir un resultado. | Que salte contigo, como desde el índice: con cada flecha empezaría a leer en otro sitio. |
| MA-7 | **Poner y quitar la cinta** | Un toque en la cinta marca la página; otro la quita, con Deshacer. Guarda el principio de lo que se ve, así que al cambiar la letra la cinta sale en la página donde haya quedado ese texto. | Abrir siempre una hoja para escribir el título: interrumpe la lectura. |
| MA-8 | **Título y descripción** | Opcionales, desde «Editar» en el aviso o en los tres puntos. Sin título sale el principio de la página. | Un título automático con el capítulo: todos los de un capítulo se llamarían igual. |
| MA-9 | **Los del libro abierto** | El índice gana una pestaña, «Marcadores», con las cintas y los resaltados de ese libro. **La especificación no lo pide:** sin ella habría que salir del libro para ir de una cinta a otra. | Solo en «Mis marcadores». |
| MA-10 | **Marca «dónde me quedé»** (pendiente de `03`, §9) | «Quitar la marca», con Deshacer, en la hoja de la bandera. No sale en «Mis marcadores»: es una por libro y la mueve la voz. | Sacarla también en la lista. |
| MA-11 | **Tocar uno en «Mis marcadores»** | Abre el libro ahí sin mover tu página de lectura, igual que desde una nota. | Abrirlo y mover la página de lectura. |
| MA-12 | **Vista y filtros** | Color, arriba. Vista (recientes o por libro), fecha y libro, en una hoja. Fechas: última semana, mes o año. No se guardan al cerrar, como en la Biblioteca. | Elegir dos fechas en un calendario. |
| MA-13 | **Eliminar varios** | Sin preguntar y con Deshacer para todos, como en Mis notas. | Preguntar antes. |
| MA-14 | **Copias de seguridad** | Los marcadores y la lista de colores propios entran en la copia. Al restaurar se combinan como los resaltados. | — |

## Cómo se hará

- **Buscar:** con Readium, sin biblioteca nueva ni guardar nada. La búsqueda vive con el libro abierto: girar la pantalla no la repite.
- **Marcadores:** una tabla nueva, `bookmarks` (base de datos, versión 21, migración automática que solo añade): identificador estable, huella del libro, ubicación, principio de la página, título, descripción, capítulo, página y fechas. Antes de migrar, Atril ya guarda una copia de la base.
- **Borrados:** su disparador en `DeletionMarks`, para que al restaurar una copia no vuelva lo que eliminaste (`12`, C-1).
- **Copias:** las de antes se restauran igual. Una copia nueva no se abre en un Atril más antiguo, que avisa; ya funciona así.
- **«Mis marcadores»:** se apoya en lo que ya hay para Mis notas (tarjetas, selección, búsqueda) y en los chips de la Biblioteca. La golondrina, que solo está en la maqueta, se añade a la app.
- **Barra con seis iconos:** mide 332 dp; en pantallas de 320 dp se quita la separación entre iconos.
- **Sin** permisos, dependencias ni Internet.

## Etapas

Cada una termina con un APK y tus pruebas en el teléfono.

| Etapa | Contenido |
|---|---|
| 1 | **Buscar en el libro** (MA-1 a MA-6). **Hecha en la 0.3.51;** pruebas 251 a 260 pasadas en el teléfono (usuario, 2026-12-29). Después, «Palabra completa» en la 0.3.53 y dos correcciones en la 0.3.54: pruebas 263 a 267 pasadas en el teléfono (usuario, 2026-12-29). |
| 2 | **Marcadores en el lector** (MA-7 a MA-10 y MA-14): la cinta, editar, la pestaña del índice, quitar la marca y las copias. **Hecha en la 0.3.57;** pruebas 272 a 284 pasadas en el teléfono (usuario, 2026-12-29). |
| 3 | **«Mis marcadores»** (MA-11 a MA-13): la pestaña, vistas, búsqueda, filtros, opciones y eliminar varios. **Hecha en la 0.3.58;** pruebas 285 a 296 pasadas en el teléfono (usuario, 2026-12-29). |
| 4 | **Colores propios** (M-6). **Hecha en la 0.3.59;** pruebas 297 a 306 pasadas en el teléfono (usuario, 2026-12-29). |
| 5 | **Cierre:** TalkBack en lo nuevo, commit y, si lo apruebas, subirlo. **TalkBack hecho en la 0.3.60;** pruebas 307 a 316 pasadas en el emulador (2026-12-29), la 314 con la 0.3.61; la 317 y la 318, pasadas en el teléfono (usuario, 2026-12-29). |

**Riesgo:** saber si la página que se ve tiene cinta cuando cambian la letra o el modo (etapa 2). Si falla, lo consulto antes de cambiar el diseño. **Resuelto en la etapa 2:** ver las medidas al final.

## Fuera de esta fase

- Buscar en todos los libros a la vez y buscar lo seleccionado: no están pedidos.
- Exportar marcadores: la especificación lo descarta (RF-MAR-009).
- Ampliar un resaltado con tiradores (`10`, N-18): Readium no deja poner una selección desde la app. Sigue como hoy: eliminar, Deshacer si hace falta y volver a resaltar.

## Etapa 1: buscar en el libro (0.3.51, 2026-12-29)

**El salto.** Readium encuentra el texto, pero al saltar elegía a veces otra aparición cercana: en capítulos con guiones ocultos o sangrías en el archivo, y en frases repetidas, como un estribillo. Atril busca ahora el pasaje en la propia página (`FOUND_TEXT_JS`), sin contar espacios ni guiones ocultos, y sabe cuál de los repetidos es. Medido en Android 17, abriendo cada resultado:

| | Paginado | Continuo |
|---|---|---|
| Libro normal de prueba | 63 de 63 | 42 de 42 |
| Una frase repetida 28 veces | 28 de 28 | — |
| Casos raros (cursivas, tablas, guiones ocultos…) | 27 de 28 | 27 de 28 |
| Una novela real | 45 de 45 | 26 de 26 |

El que falla es un texto que el propio libro esconde: se encuentra, pero no hay nada que enseñar.

**Cómo se comporta, además de MA-1 a MA-6:**
- **La página de lectura no se mueve mientras miras un resultado:** si cierras el libro, vuelve adonde leías. Pasa a ser la nueva si sigues leyendo desde ahí (pasas de página o la palabra deja de verse) o si terminas la búsqueda con la ✕ o con Atrás.
- Al girar la pantalla o cambiar la letra del teléfono, la palabra marcada sigue a la vista.
- La barra va abajo; si taparía la palabra, sube bajo la cabecera, y si la taparía la cabecera, se esconde la cabecera. Un toque en el centro oculta y muestra todo.
- La lista se abre otra vez por donde ibas. Una búsqueda nueva conserva la página a la que vuelve «Volver a la página N».

**Limitaciones:**
- La página de la lista puede diferir en una de la del pie: Readium da la del texto por su fracción del capítulo, no por la pantalla.
- Las comillas hay que escribirlas como en el libro («"» no encuentra «“»).
- Con TalkBack, al deslizar desde la barra hacia el texto se empieza por el principio del capítulo. Desde la 0.3.60, activar «N de M» lleva a la palabra marcada; ver la etapa 5.

**Palabra completa (0.3.53, 2026-12-29).** Pedido por el usuario: «si buscas he te devuelve noche, hecho y que tal si yo estoy buscando he del verbo hacer». Aprobado por el usuario en la sesión de escritorio: un interruptor en la pantalla de búsqueda, apagado al principio. Afina MA-3 sin quitarla.
- Encendido, lo buscado tiene que empezar y acabar en palabra; en una frase, sus extremos. En una novela, «he» pasa de más de 500 resultados a 32, todos «he». El tope cuenta solo los que valen.
- Al cambiarlo se repite la búsqueda. *Decisión técnica:* dura mientras el libro está abierto y no se guarda; no se habló de recordarlo más.
- **No** distingue significados ni busca otras formas del verbo.
- **Límite:** un apóstrofo no separa palabras: en inglés, «he» no encuentra «he's».
- Usa `wholeWord` de Readium, comprobado con acentos, «ñ», rayas, comillas y guiones ocultos (`WholeWordSearchTest`) en Android 17, y a mano con el APK firmado en Android 10.

También en la 0.3.53: si haces otra búsqueda desde un resultado y sales sin abrir ninguno, la página que se ve pasa a ser la de lectura.

**Correcciones de la 0.3.54 (2026-12-29).** El usuario buscó «he», escribió «a» y siguió viendo los resultados de «he»; y pidió que con «Palabra completa» se pueda buscar «a», «porque es una palabra completa de una sola letra».
- La lista solo enseña los resultados de lo que dice el campo, con el interruptor como está. Si no coinciden, pone «Pulsa la lupa del teclado para buscar»; al volver a escribir lo mismo, reaparecen sin buscar otra vez.
- Con «Palabra completa» basta una letra (ajusta MA-2). Al apagarlo con una sola letra no se busca: sale el aviso de las dos letras. Al encenderlo, el aviso se va y se busca.
- El interruptor repite solo lo que ya se había mandado buscar; lo que aún se está escribiendo espera a la lupa.
- **Confirmado por el usuario:** salir de la lista con la flecha conserva la búsqueda; solo la termina la ✕ de la barra o cerrar el libro.
- «a» llega enseguida al tope de 500 (MA-4): en un libro largo solo salen las primeras.

**Comprobado:** 151 pruebas unitarias y 113 de Android sin fallos (109 en la 0.3.51); lint, 0 errores. A mano, en Android 17: temas claro y oscuro, horizontal, letra del sistema al doble en 320 dp, voz (se pausa y no arrastra la página) y TalkBack. En Android 10, con el APK firmado instalado sobre la 0.3.50: buscar, saltar, girar y reabrir. En el emulador, 439 resultados de una novela tardaron 2,35 s.

## Etapa 2: marcadores en el lector (0.3.57, 2026-12-29)

**Cómo se sabe qué página lleva cinta.** Al marcar se guardan las primeras palabras que se ven, con el texto de antes y su párrafo (`PAGE_START_JS`). En cada página se mira si la primera letra de algún marcador cae dentro (`ON_PAGE_JS`). Por eso la cinta sigue al texto cuando cambian la letra, los márgenes, el giro o el modo. En una página sin texto se guarda la imagen y, si tampoco hay, la fracción del capítulo.

**Cómo se comporta, además de MA-7 a MA-10 y MA-14:**
- Si con una letra más pequeña caen dos cintas en la misma página, un toque quita las dos («2 marcadores quitados») y Deshacer las devuelve.
- **En continuo se marca un renglón, no la página (0.3.69; aprobado por el usuario, 2026-12-30).** La cinta de la barra pide tocarlo («Toca el renglón que quieres marcar»; «Cancelar» o Atrás lo dejan). También vale una imagen.
  - Corregido en la 0.3.70 (pedido por el usuario, 2026-12-30): el cartel que pide el renglón se confundía con el texto y ahora lleva los colores de los avisos; y el aviso de «Deshacer» sale encima del cartel, no tapándolo. Vale también para «Elegir frase» y la marca de lectura, que usan el mismo cartel.
  - La cinta queda al lado de ese renglón y se mueve con el texto (`LineRibbon`, una decoración de Readium en el margen de la página). La de arriba es solo de paginado.
  - Con algún renglón marcado a la vista, la cinta de la barra lo quita, como en paginado; si hay varios, los quita todos, con Deshacer. Lo que tapa la cabecera no cuenta. Para poner dos en la misma pantalla hay que desplazar el texto hasta que el primero no se vea.
  - Al ir a un marcador, a un resaltado o a la cita de una nota, el renglón queda debajo de la cabecera y no detrás.
  - Los puestos en continuo antes de la 0.3.69 se conservan, pero pueden señalar unos renglones más arriba de lo que se leía.
  - Con TalkBack se marca el renglón donde se toca; al ir de párrafo en párrafo deslizando, puede ser uno de en medio. Se mira en la etapa 3 de la Fase 9.
- Con los controles ocultos, la cinta es más corta, para no tapar el texto.
- El icono del índice sale siempre: un libro sin índice también necesita la pestaña «Marcadores». En «Capítulos» pone «Este libro no trae índice.».
- Ir a un marcador desde la lista mueve la página de lectura, como el índice. MA-11 (abrir sin moverla) es para «Mis marcadores».
- Los avisos del lector salen ahora por encima de la barra, también los que ya existían.
- Deshacer «Marca quitada» no pisa una marca puesta después.

**Decisiones técnicas** (la especificación no dice nada): el título admite 100 letras y la descripción, 2000.

**Limitaciones:**
- En el lector, un marcador solo se edita desde «Editar», en el aviso que sale al ponerlo; después, en «Mis marcadores».
- Si un párrafo repite lo mismo durante páginas («¡socorro!», en *Solenoide*), la cinta puede salir en otra de esas páginas.

**Medidas.** El mismo código de la app, en un navegador sin conexión y con capítulos de 321 novelas (hasta tres por libro, 949 en total):

| | Resultado |
|---|---|
| La cinta sale en la página donde se pone | 3655 de 3657 (las 2 que fallan, en *Solenoide*) |
| Saltar a un marcador con otro tamaño de letra acaba en su página | 6658 de 6658 |
| Con otro tamaño, sale en una sola página | 6620 de 6630 (las otras 10, portadas más altas que la pantalla de la prueba, que no llevaba los estilos de Readium) |

**Comprobado:** 155 pruebas unitarias y 116 de Android (en Android 17), sin fallos; lint, 0 errores. A mano:
- Android 10, con el APK firmado instalado sobre la 0.3.56: poner, quitar, Deshacer, editar, la lista, saltos con cuatro tamaños de letra, continuo, un libro sin índice y una página con solo una imagen; 320 dp con la letra del sistema al doble.
- Android 17, con la base de una 0.3.24 migrada: con la voz sonando, giro, teclado y «Quitar la marca».

**Sin comprobar:** TalkBack (etapa 5) y restaurar a mano una copia con marcadores (sí con pruebas automáticas).

## Etapa 3: «Mis marcadores» (0.3.58, 2026-12-29)

La pestaña «Marcadores», entre Notas y Ajustes, con las cintas o los resaltados de todos los libros (`ui/saved/`).

**Cómo se comporta, además de MA-11 a MA-13:**
- **Color:** se elige uno; otro toque lo quita. Solo salen los colores usados. **Libro:** se pueden elegir varios, como los autores en la Biblioteca.
- **Fecha:** «Última semana» empieza el mismo día de la semana pasada; igual con el mes y el año.
- Los filtros y la búsqueda siguen al cambiar de pestaña y se pierden al cerrar la app, como en la Biblioteca. «Quitar filtros» no borra la búsqueda.
- **Por libro:** libros por título y, dentro, en orden de página. Dos capítulos que se llaman igual en partes distintas («I» y «I») salen separados.
- La hoja de un marcador enseña también su descripción entera: en la lista se corta a dos renglones. No estaba en la maqueta.
- Al cambiar el color con un filtro puesto, la hoja sigue abierta aunque el resaltado salga de la lista.
- Al volver del libro, la lista sigue donde estaba.
- Se ocultan los de libros eliminados o sin su archivo, y vuelven con él (RF-MAR-007). Si lo que falta es la carpeta entera, siguen en la lista: no se sabe qué libros faltan, y al abrir uno sale el aviso de siempre.

**También:** en horizontal, en pantallas pequeñas con los tres botones de Android, los iconos de la derecha de las pestañas quedaban debajo de esos botones. Ya ocurría en las demás pestañas; corregido.

**Límite:** con la letra de Android al doble en un teléfono estrecho, el título «Mis marcadores» se corta con puntos.

**Comprobado:** 162 pruebas unitarias (7 nuevas) y 116 de Android, sin fallos; lint, 0 errores. A mano:
- Android 10, con el APK firmado instalado sobre la 0.3.57: abrir un resaltado sin que se mueva la página de lectura (14 antes y después), buscar, filtrar, opciones, eliminar dos con Deshacer, horizontal, 320 dp con la letra normal y al doble; eliminar un libro oculta sus cinco marcadores y reimportarlo los devuelve.
- Android 17: cambiar el color, crear una nota y verla, eliminar con Deshacer, y una lista con 3000 resaltados de prueba, que se desplaza sin tirones.

**Sin comprobar:** TalkBack (etapa 5) y tableta.

## Etapa 4: colores propios (0.3.59, 2026-12-29)

El «+», al final de los colores, abre la hoja «Color propio»: una frase de muestra, las tres barras y el código (`ui/reader/HighlightColors.kt`).

**Cómo se comporta, además de M-6:**
- **«Guardar» solo lo añade a la lista.** La selección sigue ahí, y un toque en el color nuevo resalta, como en la maqueta.
- **El «+» sale también al cambiar el color de un resaltado,** en el lector y en «Mis marcadores». La maqueta solo lo dibujaba al seleccionar; sin él, para cambiar uno a un color nuevo habría que seleccionar otro texto.
- **En horizontal,** los propios van en la misma fila: dos taparían media página.
- La hoja dice que un color se quita manteniéndolo pulsado y, con cinco, que el nuevo sustituirá al más antiguo. No estaba en la maqueta: ese gesto no se adivina.
- Un color repetido, o igual que uno de los cinco de siempre, no se añade otra vez.
- En «Mis marcadores», sobre un color oscuro el texto sale en blanco.
- TalkBack los llama por su código: «color #9FD3C7».

**Guardado:** en los ajustes (`highlight_own_colors`), sin cambiar la base de datos. Entran en la copia y, al restaurar, se combinan aunque no se restauren los ajustes: los de este teléfono se quedan, y los de la copia ocupan los sitios libres.

**Teclado físico:** al escribir el código con uno, el libro puede perder la selección. La hoja sigue abierta y el color se guarda; hay que volver a seleccionar el texto.

**Comprobado:** 165 pruebas unitarias (3 nuevas) y 117 de Android (1 nueva), sin fallos; lint, 0 errores. A mano:
- Android 17: barras, código con el teclado de pantalla, resaltar, filtrar por él, lista llena, quitar uno que usa un resaltado, girar con la hoja abierta y horizontal.
- Android 10, con el APK firmado sobre la 0.3.58: crear cinco, resaltar, cambiar el color de un resaltado, y 320 dp con la letra al doble.

**Sin comprobar:** TalkBack (etapa 5) y tableta.

## Etapa 5: TalkBack en lo nuevo (0.3.60, 2026-12-29)

Se recorrió con TalkBack, en el emulador de Android 17, todo lo de esta fase y «Contacto y donaciones». Sin TalkBack no cambia nada a la vista.

**Corregido en el libro** (`ui/reader/ScreenReader.kt`; solo actúa con TalkBack encendido):
- **Se perdía la página.** Al abrir un libro o un resultado, al resaltar y al cerrar la búsqueda, TalkBack se quedaba en el libro entero, y el siguiente deslizamiento iba al principio del capítulo. Ahora sigue por el párrafo encontrado, por el seleccionado o, si no hay, por el primero de la página.
- **Medias páginas.** Un párrafo partido entre dos páginas dejaba a la vista media de cada una. Ocurría desde antes de esta fase. Ahora se queda siempre en una entera.

**Corregido en las pantallas:**
- **Hojas del lector** (índice, «Aa», temporizador y marca): TalkBack seguía en el libro de detrás y no llegaba a ellas. Ahora dice su nombre y entra; al cerrarlas vuelve al botón de antes.
- **Barra de resultados:** las flechas leen el pasaje sin salir de la barra, y activar «N de M» lleva a ese párrafo («Leer desde aquí»). En la lista, el capítulo y su cuenta son una sola parada.
- **Barras de «Color propio» y de «Aa»:** no decían qué eran («159.0»). Ahora, «159, Rojo», en una sola parada. Al moverlas en «Color propio», leía antes el cambio del campo «Código»; desde la 0.3.61, el campo se crea de nuevo tras cada movimiento y solo se oye el valor.
- **Colores:** el que ya tiene el resaltado se anuncia como elegido, y la lista del índice y «Mis marcadores» dicen de qué color es cada uno.

**Límites con TalkBack:**
- Al deslizar desde la barra de abajo o la cabecera hacia el texto, no se entra por la página que se ve, sino por el principio del capítulo o por el capítulo vecino, que Readium tiene cargado al lado. Para seguir leyendo, tocar la página. Corregirlo exige interceptar el foco de TalkBack en toda la pantalla.
- Al girar la pantalla o volver de otra, y al pasar página con las teclas de volumen, el foco no va a la página nueva: hay que tocarla.
- La hoja de selección se anuncia, pero hay que buscarla con el dedo, como desde la 0.3.49.
- En una de cinco pruebas al resaltar, justo después de instalar, el foco no volvió al párrafo.

**Comprobado:** 165 pruebas unitarias y 118 de Android (1 nueva), sin fallos; lint, 0 errores. En Android 10, con el APK firmado sobre la 0.3.59 y sin TalkBack: índice, «Aa», resaltar y buscar, como antes.

**Sin comprobar:** tableta, y TalkBack en Android 10 (esa imagen no lo trae).
