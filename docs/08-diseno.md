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
| Estadísticas, metas y cronómetro | Requisito nuevo, aprobado. Conviene registrar pronto las sesiones: ese tiempo no se puede recuperar después |
| Portadas | Las reales, con un lomo sutil como mucho. Sin portada: el título sobre un color liso (RF-IMP-003) |
| Página del libro | Sin letra capital ni adornos: el contenido es del EPUB |
| Cinta roja | Solo en páginas con marcador, no en la biblioteca |
| Iconos | "Resaltar" tendrá uno distinto de "Marcador". "Terminado" conserva el libro cerrado |
| Barra inferior | Llega con las notas. Hasta entonces, un botón de Ajustes en la biblioteca |

**Etapa 1, hecha:** seis temas nuevos (Tinta azul de inicio) y selector con muestras en Ajustes y en "Aa"; Newsreader en los títulos; pantalla de Ajustes, con la ubicación de los libros; cuervo en la biblioteca vacía; icono; arranque sin destello blanco.
- Quien ya hubiera cambiado algún ajuste conserva su tema: la app los guarda todos juntos.
- El arranque oscuro requiere Android 12 o superior. En Android 10 y 11 la ventana inicial siempre es clara.

**Pendiente de decidir:**
1. En qué fase entran las estadísticas, y si se abren desde un icono en la biblioteca.
2. Qué es una "página" para el cronómetro (se proponen las posiciones de Readium) y si la voz suma a la meta de tiempo.
3. Colores de resaltado: amarillo, verde, azul, rosa y naranja, más los personalizados.

**Pendiente de hacer:** portadas sin imagen con su título; imágenes de las aves en mayor tamaño (miden entre 344 y 496 px de ancho).
