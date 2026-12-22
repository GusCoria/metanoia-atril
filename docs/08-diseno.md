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
- Icono: el cuervo en negro sobre blanco, con versión de un color para los iconos temáticos de Android.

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
| Guardar notas | Automático, sin botón (RF-NOT-010). La ficha muestra el capítulo. Sin texto propio, el título sale de la cita |
| Estadísticas, metas y cronómetro | Requisito nuevo, aprobado. Las sesiones ya se registran (`09-sesiones-de-lectura.md`); faltan las pantallas |
| Portadas | Las reales, con un lomo sutil como mucho. Sin portada: el título sobre un color liso (RF-IMP-003) |
| Página del libro | Sin letra capital ni adornos: el contenido es del EPUB |
| Cinta roja | Solo en páginas con marcador, no en la biblioteca |
| Iconos | "Resaltar" tendrá uno distinto de "Marcador". "Terminado" conserva el libro cerrado |
| Barra inferior | Biblioteca, Notas y Ajustes (docs/10); lateral en pantallas anchas. Marcadores llegará en la Fase 6 |
| Colecciones | Cuadrícula con portadas grandes, como la biblioteca: la imagen elegida o una pila de las portadas de sus libros (`11`, etapa 8, 2026-12-21) |

**Etapa 1, hecha:** seis temas nuevos (Tinta azul de inicio) y selector con muestras en Ajustes y en "Aa"; Newsreader en los títulos; pantalla de Ajustes, con la ubicación de los libros; cuervo en la biblioteca vacía; icono; arranque sin destello blanco.
- Quien ya hubiera cambiado algún ajuste conserva su tema: la app los guarda todos juntos.
- El arranque oscuro requiere Android 12 o superior. En Android 10 y 11 la ventana inicial siempre es clara.

## Ajuste a la maqueta (2026-12-18)
El usuario pidió que la app se parezca a `diseno/atril-aves.html`. Se comparó pantalla por pantalla, por bloques.

**Bloque 1, hecho:**
- Cabecera de las pestañas con título grande y filete doble; iconos de la barra inferior como en la maqueta.
- Portadas encuadernadas: lomo, canto y sombra. Sin portada: tela lisa con el título y filete dorado, sin dibujo (RF-IMP-003).
- Chips: Todos, Favoritos y las colecciones. «Ordenar y filtrar» en una sola hoja; sustituye al menú de orden y al chip «Filtros».
- Opciones del libro en una hoja con iconos, en lugar de un menú.
- Colecciones: se quita de la barra inferior (petición del usuario) y se abre desde el último chip.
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
- «Cambiar libro o capítulo», «Quitar libro» y «Asociar a un libro» pasan al menú ⋮ del detalle. «Ir a la página» y «Etiquetas» siguen a la vista.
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
1. En qué fase entran las estadísticas, y si se abren desde un icono en la biblioteca.
2. Si la voz suma a la meta de tiempo.
3. Colores de resaltado: amarillo, verde, azul, rosa y naranja, más los personalizados.

**Pendiente de hacer:** imágenes de las aves en mayor tamaño (miden entre 344 y 496 px de ancho). Las portadas sin imagen ya muestran su título en la cuadrícula desde el 2026-12-18 (tela con filete, arriba).
