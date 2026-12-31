# Dirección de diseño (2026-12-17)

Ideas propuestas con la skill `mobile-android-design` (Material Design 3) y **aprobadas por el usuario**. No están implementadas salvo que se indique.

| Idea | Qué es | Estado |
|---|---|---|
| **Tema global** | El tema elegido (los 8 de lectura) se aplica a toda la app: biblioteca, barras, panel y diálogos. Un solo lugar para elegir el aspecto | Hecho |
| **Lector más inmersivo** | Barra superior solo con el título; controles con iconos (índice, marcadores, TTS, ajustes) en una barra inferior flotante | Hecho (Fase 2, etapa 2), salvo el icono de marcadores, que llegará con su función (Fase 6) |
| **Seguir leyendo** | Los libros que se están leyendo van primero, del leído más recientemente al más antiguo; después, los no abiertos | Hecho (2026-12-17). El usuario descartó la tarjeta aparte porque puede leer varios libros a la vez |
| **Cuadrícula de portadas** | Portadas grandes con el progreso encima, alternable con la lista (RF-BIB-001, adelanta parte de la Fase 4); se adapta a tableta y horizontal | Hecho (2026-12-17). Se recuerda la última vista; la primera vez, cuadrícula (propuesta, revisable) |
| **Identidad propia** | Paleta cálida de papel y tinta, títulos en serif e icono definitivo, en lugar del color dinámico del sistema | Hecho (2026-12-17), ver "Diseño aprobado" |

| **Estado de lectura en la biblioteca** | Sin empezar: no mostrar nada. Terminado: cambio de color en la interfaz (RF-BIB-002) | Sin empezar: hecho (2026-12-17). Terminado: hecho (2026-12-17), ver abajo |

**Requisitos nuevos** (confirmados por el usuario): "Seguir leyendo" y el tema global no estaban en la especificación.

## Libros terminados (2026-12-17)
Reglas: docs/03, §1.1 y RF-LECT-003. Columna `finished_at` (base de datos, versión 3, con migración automática).

| Regla | Cómo queda |
|---|---|
| Marcado automático | Al intentar pasar de la última página: deslizando, tocando el borde o con las teclas. En continuo, al deslizar hacia arriba estando al final. La voz no marca |
| Aviso | "Libro terminado" con Deshacer, durante unos segundos. Deshacer conserva la posición |
| A mano | Biblioteca: mantener pulsado el libro, "Marcar como terminado", con confirmación |
| Empezar a leer de nuevo | En el mismo menú, si está terminado. Quita la marca, borra el progreso, la posición y la marca "dónde me quedé", y abre el libro por el principio |
| Aspecto (RF-BIB-002) | Etiqueta "Terminado" con un libro cerrado, en el color de acento; borde de ese color en la cuadrícula y fondo en la lista |
| Orden | Los terminados van al final |

**Propuestas aplicadas (revisables):** el menú al mantener pulsado (la especificación no dice dónde va); confirmar también "Empezar a leer de nuevo", porque borra el progreso; y que se borre la marca "dónde me quedé".

**Corregido el mismo día:** en modo continuo, deslizar hacia un lado pasaba de capítulo y abría a la vez el panel de ajustes. Ahora solo pasa de capítulo.

## Identidad visual
**Confirmado por el usuario e implementado (2026-12-17):**
- Tema predeterminado: **Tinta azul**. Letra de los títulos: **Newsreader**.
- Las tres paletas (Tinta azul, Lacre y Nogal) quedan como temas elegibles, y el selector enseña la paleta de cada uno.
- Icono: el cuervo en negro sobre blanco, con versión de un color para los iconos temáticos de Android. El icono y las aves de ahora están creados con IA y son provisionales (`diseno/DISENO.md`).

| Tema | Fondo | Texto | Acento |
|---|---|---|---|
| Tinta azul | `#FBF7EE` | `#1F2733` | `#24476B` (selección: `#CFDDEC`) |
| Tinta azul noche | `#14191F` | `#E6E0D2` | `#8FB4D9` |
| Lacre | `#FAF5EA` | `#2B2622` | `#8C2F26` |
| Lacre noche | `#1C1815` | `#EADFCB` | `#E5917A` |
| Nogal | `#F5EFE3` | `#2E2418` | `#7A4E24` |
| Nogal noche | `#1A1510` | `#E9DCC3` | `#D9A25F` |

## Diseño aprobado (2026-12-17)
Referencia visual: `diseno/atril-aves.html`; temas y color de las aves: `diseno/DISENO.md`. `diseno/diseno-completo.html` es la propuesta anterior, sin aves.

**Cambios sobre la maqueta, aprobados por el usuario.** Prevalecen sobre ella:

| Asunto | Decisión |
|---|---|
| Archivos de los libros | Se siguen copiando (RF-IMP-002), no se guarda solo la referencia. "Libro que no está" es para la carpeta externa |
| Fichas de notas | Siguen el tema elegido, no son siempre oscuras. Sin DM Sans |
| Guardar notas | Automático, sin botón (RF-NOT-010); desde la 0.3.31, con «Guardar» (`10`). La ficha muestra el capítulo. Sin texto propio, el título sale de la cita |
| Estadísticas, metas y cronómetro | Requisito nuevo, aprobado. Las sesiones ya se registran (`09-sesiones-de-lectura.md`); faltan las pantallas. El cronómetro llega con lo pequeño (M-19); el resumen y las metas, en la Fase 9, desde un icono en la Biblioteca (M-15, M-18) |
| Portadas | Las reales, con un lomo sutil como mucho. Sin portada: el título sobre un color liso (RF-IMP-003) |
| Página del libro | Sin letra capital ni adornos: el contenido es del EPUB |
| Cinta roja | Solo en páginas con marcador, no en la biblioteca |
| Iconos | "Resaltar" tendrá uno distinto de "Marcador". "Terminado" conserva el libro cerrado |
| Barra inferior | Biblioteca, Colecciones, Notas, Marcadores (desde la 0.3.58) y Ajustes; lateral en pantallas anchas (M-1) |
| Colecciones | A juego con la biblioteca: cabecera con filete doble, cuadrícula o lista, fichas con nombre y número de libros, hoja de opciones al mantener pulsada (con «Fijar en la biblioteca»); tocar una muestra sus libros en una pantalla propia. Es una pestaña de la barra inferior desde el 2026-12-22. Portada: la imagen elegida y encuadrada por el usuario o una pila de las de sus libros; vacía, tela con su nombre (`11`, etapa 8 y «Colecciones a juego», 2026-12-22) |

**Etapa 1, hecha:** seis temas nuevos (Tinta azul de inicio) y selector con muestras en Ajustes y en "Aa"; Newsreader en los títulos; pantalla de Ajustes, con la ubicación de los libros; cuervo en la biblioteca vacía; icono; arranque sin destello blanco.
- Quien ya hubiera cambiado algún ajuste conserva su tema: la app los guarda todos juntos.
- El arranque oscuro requiere Android 12 o superior. En Android 10 y 11 la ventana inicial siempre es clara.

## Ajuste a la maqueta (2026-12-18)
El usuario pidió que la app se parezca a `diseno/atril-aves.html`. Se comparó pantalla por pantalla, por bloques.

**Bloque 1, hecho:**
- Cabecera de las pestañas con título grande y filete doble; iconos de la barra inferior como en la maqueta.
- Portadas encuadernadas: lomo, canto y sombra. Sin portada: tela lisa con el título y filete dorado, sin dibujo (RF-IMP-003).
- Chips: Todos, Favoritos y las colecciones fijadas (`11`, T-3, desde el 2026-12-22; antes, todas). «Ordenar y filtrar» en una sola hoja; sustituye al menú de orden y al chip «Filtros».
- Opciones del libro en una hoja con iconos, en lugar de un menú.
- Colecciones: se quita de la barra inferior (petición del usuario) y se abre desde el último chip. **2026-12-22:** vuelve a la barra y el chip se quita (`11`, T-1 y T-4).
- Ajustes: lista con iconos y los temas en «Aspecto». Solo salen los apartados que ya existen.
- Búsqueda sin resultados con el carpintero; Notas vacía con su botón.

**Bloque 2, lector, hecho:**
- Cabecera con autor y parte del libro en cursiva; línea de progreso en el color de acento.
- Índice con línea de puntos, página y capítulo actual marcado; se abre por él. Si varias entradas comparten archivo, solo la primera lleva página: dónde empiezan las demás no se sabe.
- Índice, «Aa» y selección como hojas pegadas abajo. El botón «Cerrar» pasa a ser el asa (tocarla o deslizarla). «Aa» sigue ocupando el 45 % como máximo.
- Temas de «Aa» de cuatro en cuatro; los demás salen deslizando. Los deslizadores conservan el valor, que la maqueta no muestra.
- Al escuchar, la fila de la maqueta con el botón grande de pausa; debajo siguen Índice, Nueva nota, Elegir frase y «Aa», que la maqueta no tiene.
- Avisos con el halcón; «Libro terminado» con el cuervo, que puede tapar unos segundos el final de una página llena. En horizontal no sale.
- La frase escuchada es más intensa que en la maqueta: Readium pinta el color sobre el texto, y va unido a los resaltados (docs/10, N-20).

**Texto del lector (peticiones del usuario, 2026-12-18), en `epub/PageFit.kt`:**
- En horizontal el texto llena el ancho. ReadiumCSS lo limitaba a 40 letras por renglón. Quedan el margen elegido y el hueco de la cámara.
- Con letra muy grande (menos de unas 30 letras por renglón) deja de justificar, porque se abrían huecos. Al bajarla o girar vuelve a justificar. El ajuste «Justificado» no cambia.
- Se hace al servir cada página, sin tocar el archivo ni la numeración. Los libros de maquetación fija no cambian.

**Bloque 3, notas, hecho:**
- Fichas con el libro arriba, la cita, página y fecha, y «Mi texto» debajo de una línea. «Por libro»: una cabecera por libro y las citas separadas por líneas, en una columna.
- La papelera pasa de la cabecera al menú ⋮ de Mis notas, porque la maqueta solo deja tres iconos.
- Detalle: una cita recién guardada muestra solo la cita y «Añadir un texto». El título automático, que la repite, sale con el lápiz (Editar). La barra de formato aparece con el texto.
- «Cambiar libro o capítulo», «Quitar libro» y «Asociar a un libro» pasan al menú ⋮ del detalle. Desde la 0.3.30, solo en las notas creadas en Mis notas; en las creadas desde un libro, el menú tiene «Exportar» (RF-NOT-006, usuario, 2026-12-24). «Ir a la página» y «Etiquetas» siguen a la vista.
- Selección: filas con casilla y título. Conserva «Quitar etiquetas», que la maqueta no tiene.
- Papelera: «Restaurar» y «Eliminar» en cada nota y «Vaciar la papelera» abajo. Los borrados definitivos siguen pidiendo confirmación.
- Las fechas de las notas salen siempre en español, como el resto de los textos.

**Bloque 4, importar y libro que no está, hecho** (solo el aspecto de lo que ya funcionaba):
- Importando: el pelícano a pantalla completa con la biblioteca vacía; con libros, en una franja arriba, para seguir usando la biblioteca. La barra muestra el avance real si hay más de un archivo.
- Un solo archivo que falla: la urraca, con «Elegir otro archivo» si el problema es del archivo. Varios: la lista, con un icono por resultado. Si todos entraron bien, no hay lista: solo el aviso «Se importaron los N libros.» (`11`, «Aviso al importar»).
- Libro que no está: el carpintero. El mismo aviso sirve para un EPUB dañado.
- **Sin hacer, porque es una función nueva:** «Buscar el archivo» (hoy se repone importando el mismo archivo otra vez). «Sustituir» sigue aplazado (docs/11, D-4). «Cancelar» la importación, hecho el 2026-12-21 (`11`, «Arreglos pequeños»).

**Varios libros a la vez (2026-12-21):** la biblioteca usa la barra de selección de Mis notas. El libro elegido se tiñe y lleva una ✓, sin borde, porque el borde marca los terminados (`11`, etapa 8).

**Sonidos al tocar (petición del usuario, 2026-12-18):** interruptor en Ajustes, encendido al principio. Quita el clic de Android en toda la app, también en diálogos y hojas; no afecta a la voz. Usa un indicador experimental de Compose, porque la función estable no alcanza los diálogos: si al actualizar Compose deja de compilar, ver `MainActivity.setTouchSounds`.

**Siguen en pie** las diferencias de la tabla «Cambios sobre la maqueta».

**Pendiente de decidir:**
1. Cómo se pausa el cronómetro a mano (M-19). Propuesta: tocar el tiempo en el pie del lector.
2. Los datos de contacto (M-12): **resuelto el 2026-12-29.**

**Pendiente de hacer:** las aves y el icono definitivos, creados por una persona, y en mayor tamaño (las aves de ahora miden entre 344 y 496 px de ancho). Las portadas sin imagen ya muestran su título en la cuadrícula desde el 2026-12-18 (tela con filete, arriba).

## Maqueta v2 del usuario y decisiones (2026-12-22)
El usuario añadió a la maqueta Voz en Ajustes, Voces desplegadas, Contacto y donaciones y la pestaña Voz del lector con solo las voces fijadas (`diseno/atril-aves-v2.html`). Se comparó pantalla por pantalla con la app 0.3.5 y se decidió por cuestionario. Las decisiones con «(R)» son las que yo recomendé.

| # | Tema | Decisión |
|---|---|---|
| M-1 | **Barra inferior** | Con Mis marcadores (Fase 6), cinco pestañas: Biblioteca, Colecciones, Notas, Marcadores y Ajustes (R). Comprobar que los nombres caben en un teléfono estrecho. |
| M-2 | **Barra del lector** | Con la cinta de marcadores, seis iconos: índice, nueva nota, cinta, escuchar, marca y «Aa» (R). |
| M-3 | **«Poner marca»** | Interruptor en Ajustes, «Poner la marca al seleccionar texto», encendido al principio (R). Apagado, la marca solo se pone desde la bandera de la barra. Con el diccionario (Fase 5), la selección tiene siete acciones en dos filas, de 4 y 3; sin «Poner marca», seis en dos filas de 3. **Hecho en la 0.3.15**; las siete, desde la 0.3.45. Desde la 0.3.47, «Diccionario» solo sale cuando sirve (`13`, D-17): sin él, seis en dos filas de 3. |
| M-4 | **Aspecto de la marca** | Bandera para la marca «dónde me quedé»; cinta (listón) para los marcadores de la Fase 6 (R). |
| M-5 | **Hoja de un resaltado** | La de la app (botones como en la selección, «Ver nota» si ya tiene una). La maqueta se actualiza (R). |
| M-6 | **Colores propios de resaltado** (RF-MAR-003) | El «+» abre un selector con barras R, G y B y el código (#RRGGBB), con una frase resaltada de muestra (R). Hasta cinco propios, en una segunda fila; uno nuevo con la fila llena sustituye al más antiguo; mantener pulsado uno lo quita de la lista, sin cambiar sus resaltados (R). Sin bibliotecas nuevas: el color ya se guarda como un valor cualquiera y Readium lo pinta. Entra con la Fase 6. |
| M-7 | **Voz** | Se adopta el diseño del usuario (R): Ajustes › Voz con los idiomas desplegables, probar y fijar con alfiler; en el lector, velocidad, tono (si el motor lo admite) y chips con las voces fijadas. |
| M-8 | **Voz: al actualizar** | La voz ya elegida en cada idioma queda fijada y elegida (R). |
| M-9 | **Voz: chip «Del sistema»** | Primero entre las fijadas, para volver siempre a la voz predeterminada (R). |
| M-10 | **Voz: propuestas de la maqueta** | Aprobadas las tres (R): al cambiar de voz mientras se escucha, la frase en curso se repite con la voz nueva; nombre propio para cada voz desde Ajustes; frase de prueba fija por idioma y, para un idioma sin frase, su nombre en ese idioma («Deutsch»). |
| M-11 | **«Lectura» en Ajustes** | No por ahora (R): se crea cuando tenga algo propio, como «Sumar la voz al tiempo leído». Llega con la Fase 9 (M-16). |
| M-12 | **Contacto y donaciones** | GitHub (`GusCoria/metanoia-atril`, público), un enlace de donación de PayPal y un correo creado solo para la app. La pantalla se prepara ya; el enlace de PayPal (`paypal.me/AtrilApp`) y el correo (`metanoia.atril@outlook.com`) los dio el usuario el 2026-12-29. **Hecho en la 0.3.52:** cada fila abre otra app, así que Atril sigue sin permiso de Internet. **Añadido en la 0.3.69 (usuario, 2026-12-30):** un texto que invita a mandar opiniones, ideas o errores al correo. |
| M-13 | **Orden** | Actualizar la maqueta; luego lo pequeño (voz fijada, contacto y donaciones, interruptor de la marca y cronómetro, M-19); después Fase 7 (copias), Fase 5 (diccionario), Fase 6 (Mis marcadores, con los colores propios) y Fase 9 (estadísticas y metas, M-18) (R). |
| M-14 | **Archivo de referencia** | Los cambios de la v2 pasan a `diseno/atril-aves.html`, que sigue siendo la referencia, y la v2 se borra. |
| M-15 | **Dónde entran las estadísticas** | Un icono de gráfica arriba en la Biblioteca, junto a buscar, filtrar y vista (R). |
| M-16 | **La voz y las metas de tiempo** | Ajuste «Sumar la voz al tiempo leído», apagado al principio: apagado, las metas cuentan solo la lectura (R). El resumen enseña siempre lo leído y lo escuchado por separado. Con él llega «Lectura» a Ajustes (M-11). |
| M-17 | **Nombre de una voz** | Mantenerla pulsada en Ajustes › Voz, con una línea que lo explica: «Mantén pulsada una para ponerle nombre» (R). |
| M-18 | **Cuándo, las estadísticas y metas** | Después de la Fase 6 (R), como **Fase 9**: la Fase 8 ya era importación Markdown y DSL, accesibilidad y publicación (`03`, §8). Va antes de la Fase 8. El número lo puse yo al ver el choque. |
| M-19 | **Cronómetro de lectura** (petición del usuario) | Cuenta solo mientras se lee dentro de Atril, sin la voz, y también se pausa a mano. Se pausa solo tras 10 minutos en la misma página (`09`). Enseña esta sesión, tiempo y páginas, en el pie, junto a la página (R). Se hace ahora, con lo pequeño (R). **Pausa a mano, confirmada (usuario, 2026-12-22) y hecha:** tocar el tiempo del pie pausa y otro toque reanuda; pasar de página también reanuda, por si se olvidó, pero un salto (índice, marca, barra) no. En pausa cambia el icono y se resalta, sin aviso encima del texto. Lo pausado no cuenta en las estadísticas; una pausa de diez minutos o más empieza otra sesión (`09`). Mientras suena la voz no avanza, porque ese tiempo es escuchado. |

**Cambia un requisito:** RF-TTS-002 y RF-TTS-003 siguen (probar voces con la misma velocidad y tono, sin elegir la probada), pero la elección pasa a ser entre voces fijadas (M-7 a M-9), aprobado por el usuario.

**Voces fijadas, hechas en la 0.3.8 (2026-12-22): M-7 a M-10 y M-17.** Detalles que faltaban:
- **Regiones (S-5):** en español se siguen ofreciendo solo México y Estados Unidos, aunque la maqueta dibuja voces de España como ejemplo. Una voz ya fijada de otra región sale siempre, al final de la lista. **Revisión necesaria:** si el usuario quiere las de España.
- **Dejar de fijar la voz elegida** vuelve a la del sistema.
- **Número de una voz:** el mismo en Ajustes y en el lector. Por eso ya no va primero la región del libro en otros idiomas.
- **Frases de prueba:** español, inglés y francés; los demás idiomas dicen su nombre.
- **Tocar la fila** prueba la voz, y otro toque la detiene. Si un libro está sonando, se pausa.
- **Ajustes de voz de Android** pasa del lector a Ajustes › Voz; en el lector solo sale si no hay voz para el idioma del libro.

**Maqueta actualizada (2026-12-22):** `diseno/atril-aves.html` ya muestra lo que tiene la app 0.3.5 con el estado «Ya existe» y dibuja M-1 a M-12: colecciones en su pestaña, con sus opciones y su pantalla; varios libros a la vez; la barra del lector con seis iconos; la marca; la selección con siete acciones; la hoja de un resaltado de la app; el selector de color propio; la voz con «Del sistema» y nombre propio; Ajustes con sus interruptores; y Contacto. Las notas siguen el tema y la biblioteca ya no lleva cinta, como en la tabla de arriba. Con M-15 a M-19 (2026-12-22) se añadieron la gráfica de la Biblioteca, el cronómetro y la Fase 9. En «Lo que falta decidir» quedan la pausa a mano del cronómetro y los datos de contacto.

**Detalle encontrado (sin investigar):** con la hoja de un resaltado abierta, un deslizamiento hacia arriba abrió además el panel «Aa» y quedaron los dos superpuestos.

## Cronómetro, colecciones fijadas y letras (2026-12-22)
**Diseño aprobado por el usuario.** M-20 a M-23, hechas en la 0.3.7 (2026-12-22); M-26 a M-28, en la 0.3.9; M-29, en la 0.3.10; M-24, en la 0.3.11; M-30, en la 0.3.13; M-31 y M-32, en la 0.3.14; M-3 y M-33, en la 0.3.15; M-34, en la 0.3.16; M-35 y M-36, en la 0.3.17; M-37, en la 0.3.18; M-38, en la 0.3.19; M-39, en la 0.3.20; M-25, en la 0.3.21.

| # | Tema | Decisión |
|---|---|---|
| M-20 | **Cronómetro automático o manual** | Ajustes › Lectura: «Al abrir un libro» y «Al leer con voz», cada uno Automático o Manual; los dos en Automático al principio. En Manual, el pie enseña «Empezar» y pasar de página no lo pone en marcha. Sin «Empezar», ese rato queda fuera de las estadísticas y metas, como lo pausado. Adelanta «Lectura» (M-11). |
| M-21 | **Cronómetro con la voz** | Mientras suena, el pie enseña el icono de los audífonos, el tiempo escuchado y las páginas («5 min · 3 págs.»). Al parar vuelve el de lectura. Cambia M-19, que lo dejaba parado; se sigue guardando aparte de lo leído (M-16). |
| M-22 | **Horas** | A los 60 minutos, los dos cronómetros pasan a horas para ahorrar espacio: «1 h». Después, «1 h 05», sin «min» (el formato de los minutos es propuesta mía). |
| M-23 | **Colecciones fijadas** | Un alfiler sobre la portada y, en la lista, a la derecha. Solo informa; se fija donde siempre (`11`, T-3). TalkBack dice «fijada». |
| M-24 | **Letra del lector** | Ajustes › Letra: sugeridas (las cinco de hoy y Newsreader) y «Tus letras», con «Importar letra» (TTF u OTF), muestra antes de añadir, nombre y alfiler. El lector enseña «Del libro» y las fijadas. Al actualizar quedan fijadas las cinco de hoy; una importada, también. Para eliminar la que está en uso, antes se elige otra. Retoma lo aplazado de RF-LECT-006. |
| M-25 | **Letra de la app** | Opción para cambiar la tipografía de toda la app, aparte de la del libro, con las letras que ya trae. Por defecto quedan las de hoy, «De Atril»: Newsreader en los títulos y la del sistema en lo demás (usuario, 2026-12-23). Usar también las importadas es una idea para más adelante, no aprobada. Detalle propuesto por mí: entra en Ajustes › Letra. **Hecho en la 0.3.21.** |
| M-26 | **Voces repetidas** | Fallo encontrado por el usuario en la 0.3.8: cada voz sale una sola vez. Causa y arreglo, debajo de la tabla. |
| M-27 | **Voces fijadas por idioma** | En el lector, las voces fijadas se separan por idioma, y una opción decide si salen todas, sea cual sea el idioma del libro (pedido por el usuario). Diseño aprobado por el usuario (2026-12-22): el interruptor «Mostrar todas las fijadas» va en Ajustes › Voz, empieza apagado y, al encenderlo, el idioma del libro sale primero. La voz elegida se sigue guardando por idioma del libro. |

| M-28 | **Panel «Aa» hasta arriba** (petición del usuario, 2026-12-22) | Arrastrar el asa hacia arriba lo sube hasta la barra de estado, para ver más ajustes a la vez. Hacia abajo vuelve a su altura de siempre (45 %) y, otra vez hacia abajo, se cierra. Siempre abre a su altura de siempre. TalkBack ofrece expandir y contraer. En horizontal no cambia: ya ocupa toda la altura. |
| M-29 | **Bordes que pasan de página** (petición del usuario, 2026-12-22) | Al tocar para mostrar los controles, a veces pasaba de página sin querer: cada borde ocupaba el 30 % del ancho. Ahora lo elige el usuario, **del 10 al 30 %** (usuario, 2026-12-22), en «Aa» › Pantalla, con una muestra que enseña cómo queda mientras se mueve. Detalles propuestos por mí: va de 5 en 5 y empieza en el 20 %. Solo cuenta en paginado; en continuo los bordes no pasan de página (S-6). Deslizar y las teclas siguen igual. **Hecho en la 0.3.10.** |
| M-30 | **Temporizador en el pie** (usuario, 2026-12-22) | Con la voz sonando y el temporizador puesto, el pie enseña lo que queda, junto a lo escuchado. Ponerlo no reinicia el tiempo. Al cumplirse queda a la vista lo escuchado, en pausa, hasta pasar de página, reanudar o detener la voz; antes pasaba al de lectura y parecía un reinicio (F-1, opción A). En la pausa a mano sigue M-21. Detalles propuestos por mí: con el temporizador puesto se ocultan las páginas de la sesión, porque no cabe todo; con la letra del sistema a más de 1,5 sale solo la cifra; al cumplirse, tocar el tiempo no hace nada. La regla de los diez minutos (`09`) no cambia. **Hecho en la 0.3.13.** |
| M-31 | **Tiempo leído y escuchado, juntos** (usuario, 2026-12-22) | Con «Sumar la voz al tiempo leído» (M-16) encendido, el pie enseña un solo tiempo, leído más escuchado: empezar, pausar o detener la voz no lo cambia por otro. Apagado, como empieza, sigue M-21. El ajuste estaba en la Fase 9 y se adelantó a Ajustes › Lectura. Detalles propuestos por mí: también se suman las páginas; el icono dice qué se está contando (audífonos o reloj); en la base de datos se siguen guardando aparte, así que se puede apagar sin perder nada. **Hecho en la 0.3.14.** Reglas, debajo de la tabla. |
| M-32 | **Ir a las voces desde el lector** (usuario, 2026-12-22) | En «Aa» › Voz, el enlace a Ajustes › Voz solo salía sin voces fijadas en el idioma del libro; al fijar una desaparecía. Debe salir siempre. Textos propuestos por mí: «Más voces en Ajustes» si hay fijadas, como «Más letras en Ajustes», y «Fijar voces en Ajustes» si no. **Hecho en la 0.3.14.** Si el teléfono no tiene ninguna voz para el idioma del libro, sigue el aviso con el enlace a los ajustes de voz de Android. |
| M-33 | **Otro tiempo en el temporizador** (usuario, 2026-12-23) | El usuario decide los minutos: «Otro tiempo…», debajo de 15, 30, 45 y 60, abre un cuadro para escribirlos, de 1 a 180. Recuerda el último número (el temporizador en sí sigue sin recordarse). Lo demás no cambia (`07`, §10; M-30). Detalle propuesto por mí: la primera vez sale 20. **Hecho en la 0.3.15.** Con el teléfono en horizontal, el teclado tapa los botones: se acepta con su tecla ✓. |
| M-34 | **Temporizador en una hoja** (usuario, 2026-12-23) | El menú del temporizador no iba a juego con la app: era el estándar de Android y tapaba el botón de pausa. Ahora se abre en la misma hoja que «Aa» y el índice (`ReaderSheet`), con las duraciones en chips («15 min»), lo que queda y «Quitar temporizador» si hay uno. Diseño propuesto por mí. La voz sigue sonando con la hoja abierta. **Hecho en la 0.3.16.** |
| M-35 | **Marca en una hoja** (usuario, 2026-12-23) | La bandera abre también una hoja, «Marca de lectura», con «Ir a la marca» y «Poner la marca en una frase», cada una con su icono, como «Opciones del libro». Detalle propuesto por mí: «Ir a la marca» solo sale si el libro tiene marca; antes salía en gris. **Hecho en la 0.3.17.** |
| M-36 | **Temas de fondo negro** (usuario, 2026-12-23) | En «Nocturno ámbar» las hojas, líneas y contornos se perdían. Causa: los tonos se mezclan con el fondo en porcentajes pequeños, que sobre negro puro siguen siendo negro (hoja/fondo 1,00; en los demás temas, 1,1), y allí tampoco se ve la sombra. Ahora, solo con fondo `#000000` («Nocturno ámbar» y «Negro puro»), esos tonos suben y las hojas que flotan sobre el libro llevan un filo (`Theme.kt`, `sheetEdge`). El fondo de lectura sigue en negro puro. `ThemeContrastTest` lo vigila en los 14 temas. **Hecho en la 0.3.17.** |
| M-37 | **Texto secundario en «Gris pizarra»** (usuario, 2026-12-23) | Sobre las hojas tenía un contraste de 4,46 y en los diálogos de 4,17; el mínimo recomendado (WCAG AA) es 4,5. Solo en ese tema, el texto secundario se mezcla al 80 % en vez de al 75 %. `ThemeContrastTest` exige 4,5 en hojas y diálogos de los 14 temas. **Hecho en la 0.3.18.** |
| M-38 | **Acento de «Sepia»** (usuario, 2026-12-23) | Pasa de `#8B5E34` a `#875B32`, un poco más oscuro: los botones de texto de los diálogos tenían un contraste de 4,37 y ahora 4,59. `ThemeContrastTest` exige 4,5 en los 14 temas. **Hecho en la 0.3.19.** |
| M-39 | **Aviso de tiempo no válido** (usuario, 2026-12-23) | En «Otro tiempo…», con 0 o con 181 debe avisar de que el tiempo no es válido. Antes el campo se ponía en rojo y «Aceptar» se apagaba, pero el texto seguía diciendo «De 1 a 180». Detalle propuesto por mí: ese texto pasa a «Tiempo no válido: escribe de 1 a 180 minutos», también para TalkBack; con el campo vacío no avisa, solo no deja aceptar. **Hecho en la 0.3.20.** |
| M-40 | **Ajustes › App** (usuario, 2026-12-24) | «Sonidos al tocar» y «Poner la marca al seleccionar texto» estaban sueltos al final de Ajustes, sin apartado, y rompían la lista. Pasan a una sección nueva, «App», con su icono, como las demás. Los interruptores no cambian. **Hecho en la 0.3.31.** |
| M-41 | **Tamaño de la letra de la app** (usuario, 2026-12-24) | Cinco tamaños en Ajustes › Letra › Letra de la app: Muy pequeña (85 %), Pequeña (92 %), Normal, Grande (115 %) y Muy grande (130 %). Normal es el de hoy. Multiplica al que se haya elegido en Android y, como M-25, no cambia el texto de los libros. Va en las copias de seguridad con los demás ajustes. **Hecho en la 0.3.32.** |
| M-42 | **Letra igualada** (pedido por el usuario, 2026-12-30) | **Aprobada la maqueta (usuario, 2026-12-30). Hecha en la 0.3.67 y probada en el teléfono.** Con la letra grande, cada palabra de una fila encogía por su cuenta: en la barra de abajo salían de tamaños distintos y «Colecciones» se cortaba. Regla: las palabras de una misma fila, siempre del mismo tamaño. Barra: hasta «Normal», los cinco nombres iguales; desde «Grande», aquí o en Android, solo el nombre de la pestaña elegida (el usuario pidió las dos formas según el tamaño). Con la letra normal o pequeña, un ajuste para activar o desactivar que salga solo el nombre de la elegida (usuario, 2026-12-30). Detalles propuestos por Claude: apagado al principio, en Ajustes › Letra › Letra de la app; con la letra grande sale encendido y no se puede cambiar. Botones de elegir: encogen juntos y, si quedaran más pequeños que la letra normal, uno debajo del otro. Maqueta: sección «Letra igualada». |
| M-43 | **Coma negra en AccessibleDfA** (visto en una foto del usuario, 2026-12-30) | **Aprobado corregirlo (usuario, 2026-12-30). Hecho en la 0.3.67 y probado en el teléfono.** El archivo de esa letra, que trae Readium, pinta la coma de negro fijo (tablas `COLR` y `CPAL`): en los temas de noche casi no se ve. Es de la letra, no de un tema. En los libros pasaba igual: en «Nocturno ámbar» la coma no se veía, y el signo «∅» salía como una raya azul (comprobado en Chrome, que dibuja como el lector). Su licencia (SIL OFL 1.1) deja modificarla si la versión corregida conserva la licencia y no usa el nombre reservado «Accessible-Dfa» como nombre principal. **Cómo se hizo:** el APK lleva solo el archivo original de Readium, con su licencia. Al usarla, la app esconde en memoria esas dos tablas (`withoutColors`, en `FontStore.kt`) y el signo toma el color del texto, en los menús y en los libros. El nombre que se ve no cambia. **Revisión necesaria:** si esa copia que se hace en el teléfono cuenta como «versión modificada» de la licencia; se mira en la Fase 8, antes de publicar. |
| M-44 | **Revisión de encuadres y letras** (usuario, 2026-12-30) | **Hecha en la 0.3.67 y probada en el teléfono.** Chequeo de las pantallas, porque algunas se veían asimétricas: que las palabras de una misma fila tengan el mismo tamaño y los márgenes sean simétricos, con todas las letras y tamaños. Lo que cambiaba el diseño aprobado se propuso aparte: cuatro cambios, **aprobados (usuario, 2026-12-30) y hechos en la 0.3.68, probada en el teléfono.** Detalle, debajo de la tabla. |

**M-44, la revisión (2026-12-30, emulador).** 35 combinaciones que cubren cada letra con cada tamaño, la letra de Android normal y grande (130 %), 320, 360 y 411 dp, en vertical y en horizontal. Un programa abrió las pantallas y midió cada texto: cortes, palabras partidas y tamaños distintos en una fila. Los márgenes se midieron en las fotos, con la letra normal.

Corregido:
- **Mis marcadores:** el selector quedaba pegado a la izquierda en pantallas anchas.
- **Títulos:** con letra grande ocupaban dos líneas y se montaban sobre la hora o el contenido; ahora van en una.
- **Pie del lector:** si no cabe todo, se quita entero lo que menos importa, sin cortar palabras. Lo último que queda es el número de la página (0.3.71).
- **Filas que encogían por separado:** cifras y barras de Estadísticas, meses de las metas, −10/+10, distintivos de las portadas y botones de «Color propio».
- **Hoja al seleccionar texto:** «Diccionario» se partía con letra grande.
- **Textos que tocaban su interruptor o su icono,** y enlaces como «Más letras en Ajustes», 12 dp más adentro que su título.
- **Etiquetas:** la lista tenía otro fondo y otro margen que su hoja.
- **Barra lateral:** con letra muy grande, «Ajustes» quedaba fuera; ahora se desliza.
- **Diálogos con lista** (etiquetas y colecciones, de uno y de varios; novedades de la carpeta y recuperar notas): en horizontal con letra grande, el campo de arriba llenaba el diálogo y casi no se veía la lista; ahora se desliza todo junto. En «Etiquetar», los botones de elegir son los mismos que en el resto.
- **TalkBack:** con solo el nombre de la pestaña elegida, las otras cuatro se quedaban sin nombre; ahora lo dicen las cinco.

**Pantallas revisadas en las 35 combinaciones (45):** Biblioteca, sus filtros, búsqueda, selección y el menú y los diálogos de un libro; Colecciones; Estadísticas y la hoja de una meta; Mis notas y una nota; Mis marcadores; Ajustes y todos sus apartados; el lector con «Aa», índice y búsqueda.

**En 12 de ellas (20):** tu ritmo, terminados, metas pasadas, próximos meses y añadir libros; papelera, diálogos de etiquetas y de asociar; menú y edición de un marcador; carpeta de Atril, voces por idioma, informe de actividad y plan de restaurar; escuchando, temporizador, hoja al seleccionar y «Color propio».

**Revisadas solo en dos o tres combinaciones** (letra normal, y la más ancha en «Muy grande»): editar una nota, etiquetar varias, menú de un resaltado, resaltados y notas por libro, cambiar el nombre de una colección, editar una meta, resultados de la búsqueda dentro de un libro y novedades de la carpeta. Los diálogos de borrar una nota y vaciar la papelera, solo con la letra normal.

**Sin revisar en pantalla:** diccionarios (instalarlos y el panel con definiciones), recortar portadas, letras propias, avisos de progreso al importar, mover o borrar, recuperar notas (corregido sin verlo), carpeta perdida, conflictos al restaurar, libro cuyo archivo falta y pantalla dividida.

**Límite conocido:** con la letra de Android al doble y «Muy grande», las palabras largas se parten en la cuadrícula de portadas, en Colecciones y en las filas de Ajustes.

**Las cuatro propuestas, aprobadas (usuario, 2026-12-30) y hechas en la 0.3.68:**
1. **Títulos de las cinco secciones, del mismo tamaño.** Manda el que tiene menos sitio, casi siempre «Biblioteca», que comparte fila con cuatro iconos (`SECTION_ICONS` en `SectionTopBar.kt`: si una cabecera gana o pierde un icono, hay que cambiar ahí su número). Medido en diez combinaciones: los cinco, idénticos. En un teléfono de 320 dp encogen los cinco también con la letra normal (de 28 a 25), y con la de Android al doble y «Muy grande» quedan más pequeños que el texto de debajo.
2. **Tarjetas de Mis notas,** a 16 dp del borde, como lo demás. También la etiqueta por la que se filtra, que va alineada con ellas.
3. **«Crear copia ahora»,** a todo el ancho.
4. **Rayas entre idiomas de Ajustes › Voz,** con 16 dp a cada lado.

**Voces repetidas (M-26), comprobado el 2026-12-22 en el emulador con el motor de Google:** el motor ofrece una voz genérica por región (`es-US-language`) además de las que tienen nombre propio (`es-us-x-esc-local`). Al guardar la misma frase con las 46 voces instaladas, cada una de las 13 genéricas dio un audio idéntico, byte por byte, al de otra voz de su región. No se comprobó en el teléfono del usuario ni en coreano y portugués, que no están instalados en el emulador.
- La genérica se reconoce por la característica `legacySetLanguageVoice` (`Voice.getFeatures()`), que solo llevaban ellas. Propuesta: `ofLanguage` no la ofrece si hay otra voz de su misma región; `InstalledVoice` tiene que guardar ese dato.
- «Del sistema» no cambia: `defaultVoiceId` puede seguir siendo la genérica.
- Si la genérica ya está fijada, elegida o con nombre, no debe perderse sin avisar: la regla de hoy (una fijada sale siempre) la conserva hasta que el usuario le quite el alfiler.
- Los números cambian al quitarla: la «Voz 2» de hoy pasa a ser «Voz 1».

**Comprobado antes de M-27 (2026-12-22):** Readium 3.4.0 acepta leer un libro con una voz de otro idioma. Busca la voz elegida por su nombre, sin comparar idiomas (`AndroidTtsEngine.setupVoice`), y en el emulador leyó un libro en español con una voz inglesa. **Límite:** exige que el idioma del libro tenga alguna voz instalada; si no, sale el aviso de siempre (RF-TTS-002), aunque haya voces fijadas de otros idiomas.

**M-29, encontrado al probarlo:** no bastaba con pasarle otro valor a `DirectionalNavigationAdapter` (Readium), porque mide los bordes sobre el texto y no cuenta los márgenes laterales. Los toques en el margen tampoco llegaban al libro: con el máximo, 64 dp, el filo de la pantalla no respondía. Ahora `ReaderFragment.turnPageAt` mide sobre toda la pantalla y el margen lateral cuenta como el texto. El adaptador queda solo para las teclas.

**M-31, con el ajuste encendido** (las tres primeras, elegidas por el usuario, 2026-12-22):
- **Inicio Manual:** un solo «Empezar» vale para leer y escuchar mientras el libro siga abierto. Lo que esté en Automático cuenta sin él. Si ya hay tiempo sumado, se enseña en pausa en lugar de «Empezar».
- **Pausa a mano:** una sola para los dos. Sigue aunque empiece o pare la voz; la quita otro toque o pasar de página sin la voz.
- **Diez minutos:** vuelve a cero solo tras diez minutos sin leer ni escuchar. Escuchar mucho rato no reinicia lo leído.
- **Temporizador:** al cumplirse, sigue el mismo tiempo y cuenta como lectura mientras el libro esté a la vista, igual que en cualquier pausa de la voz; si nadie pasa de página en diez minutos, ese rato se descuenta. Lo de M-30 (dejarlo en pausa) es solo para el ajuste apagado.
- **Páginas:** la que acaba de sumar la voz no se cuenta otra vez al pasarla a mano.
- El ajuste se aplica al abrir el libro. En la base de datos no cambia nada (`JointSession` solo es para el pie).

**M-26 y M-27, hechas en la 0.3.9.** Detalles que faltaban:
- **Una voz con nombre** sale siempre, como una fijada, aunque sea genérica o de otra región: así no se pierde el nombre. Para que deje de salir hay que quitarle el alfiler y el nombre.
- **Al apagar «Mostrar todas las fijadas»,** los libros que usaban una voz de otro idioma vuelven a «Del sistema»; si no, sonaría una voz que el lector ya no enseña.
- **Otros motores:** la marca de voz genérica es del motor de Google. En otro que no la use, pueden seguir saliendo repetidas.

**Reglas que faltaban (usuario, 2026-12-22):** en Manual, una vez tocado «Empezar», pasar de página reanuda una pausa como en Automático. La pausa del cronómetro de la voz solo la quita otro toque, y es independiente de la de lectura. Con la voz en pausa se enseña el de lectura (salvo si la pausó el temporizador, M-30). Empezar la voz de nuevo tras detenerla aplica otra vez el ajuste.

**Orden:** M-20 a M-23 ahora, con lo pequeño. M-24 después de las voces fijadas (M-7), porque funciona igual. M-25 no tiene momento fijado; propuesta: junto a M-24.

**Visto en el código (sin tocar nada):**
- `SessionMeter` reanuda al pasar de página. La voz pasa páginas sola: si el cronómetro de la voz se pausa a mano, esa regla lo reanudaría sin querer.
- `TtsController` guarda el medidor de la voz en privado; el pie necesita poder leerlo.
- Newsreader está puesta directamente en `BookCover`, `NotesScreen` (dos sitios) y `ReaderScreen`, además de `Typography.kt`. Desde M-25, esos sitios usan la letra de los títulos del tema.
- OpenDyslexic, AccessibleDfA e iA Writer Duo vienen dentro de Readium, en `assets/readium/`: no hay que descargarlas.

**M-24, hecha en la 0.3.11 (2026-12-22).** Lo que había que comprobar antes:
- **Cargar una letra del teléfono:** Readium solo da a las páginas los archivos del libro y los de la app. `EpubOpener` añade las letras a los del libro (`WithFonts`), con el mismo origen que las páginas, y `ReaderFragment` las declara. Sin permisos ni dependencias nuevas.
- **Negrita y cursiva con un solo archivo:** el WebView las imita, y se leen bien. Newsreader es variable y tiene su propia negrita; la cursiva también se imita, porque la app no trae la suya.

Detalles que faltaban:
- La letra se copia en `files/fonts`. Las copias de seguridad (Fase 7) deben incluir esa carpeta.
- Vale por su contenido, no por su extensión. Las colecciones (TTC) y las WOFF no se admiten. Dos archivos con el mismo nombre conviven (`-2`).
- Newsreader empieza sin fijar. Dejar de fijar la letra en uso vuelve a «Del libro», como en Voz.
- Una letra que no está en uso se elimina sin preguntar; el archivo del teléfono no se toca. La que está en uso pide elegir otra (RF-LECT-006).
- Tocar una de «Tus letras» abre las mismas opciones que mantenerla pulsada.
- De una letra variable importada se usa solo su grosor normal; la negrita se imita.
- La fila «Letra de la app» de la maqueta llegó con M-25.

**M-25, hecha en la 0.3.21 (2026-12-23).** Detalles que faltaban:
- **Dónde se aplica:** en toda la app, incluidos el índice, las hojas y el pie del lector, los títulos de las portadas sin imagen y el texto de tus notas. No cambia el texto de los libros ni el teclado.
- **Dónde está:** `atrilTypography` (`ui/theme/Typography.kt`) pone la letra en todos los estilos de Material. El editor de notas es un campo de Android y la recibe aparte (`NoteEditor.kt`).
- **Negrita y cursiva:** OpenDyslexic, AccessibleDfA e iA Writer Duo solo traen el grosor normal, y Newsreader no trae cursiva: Android las imita.
- **Letras anchas:** los nombres de las pestañas y «Terminado» se encogen si no caben en una línea (`shrinkToFit`). Con OpenDyslexic y la letra del sistema al 130 % se partían o se cortaban.
- **Cabecera del lector:** con OpenDyslexic ocupa unos 4 dp más y, con las barras a la vista, roza la primera línea del libro.

**M-41, hecha en la 0.3.32 (2026-12-24).** Detalles que faltaban:
- **Dónde está:** el mismo `atrilTypography` multiplica todos los estilos (`AppTextSize`), así que llega también a hojas y diálogos. Las citas de las notas tenían un tamaño fijo y ahora siguen al tema.
- **Cuando no cabe:** el pie del lector y las pestañas del panel «Aa» se acortaban solo con la letra grande de Android; ahora cuentan las dos juntas (`textScale`).
- **Caso extremo,** Android al 200 % con «Muy grande»: los nombres de las pestañas y «Aa» se encogen para no cortarse, y en las portadas sin imagen los títulos largos se parten.
- **Cabecera del lector:** con «Muy grande» y las barras a la vista tapa media línea del principio de la página, como ya hacen los botones de abajo con la última. Al esconder las barras se ve entera. El margen del libro no se cambia, para no mover las páginas.
- **Verificación:** 126 pruebas unitarias y 76 instrumentadas; lint sin errores. En el emulador (API 37), con el APK firmado: los tamaños menor y mayor en biblioteca, notas, colecciones, ajustes, hojas, diálogos y lector; el mayor, además, con Android al 200 %; el tamaño sigue al reiniciar. **Sin probar:** Android 10 a 16, tableta y restaurar una copia con otro tamaño.
