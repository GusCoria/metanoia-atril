# Dirección de diseño (2026-12-17)

Ideas propuestas con la skill `mobile-android-design` (Material Design 3) y **aprobadas por el usuario**. No están implementadas salvo que se indique.

| Idea | Qué es | Estado |
|---|---|---|
| **Tema global** | El tema elegido (los 8 de lectura) se aplica a toda la app: biblioteca, barras, panel y diálogos. Un solo lugar para elegir el aspecto | Hecho |
| **Lector más inmersivo** | Barra superior solo con el título; controles con iconos (índice, marcadores, TTS, ajustes) en una barra inferior flotante | Hecho (Fase 2, etapa 2), salvo el icono de marcadores, que llegará con su función (Fase 6) |
| **Seguir leyendo** | Los libros que se están leyendo van primero, del leído más recientemente al más antiguo; después, los no abiertos | Hecho (2026-12-17). El usuario descartó la tarjeta aparte porque puede leer varios libros a la vez |
| **Cuadrícula de portadas** | Portadas grandes con el progreso encima, alternable con la lista (RF-BIB-001, adelanta parte de la Fase 4); se adapta a tableta y horizontal | Hecho (2026-12-17). Se recuerda la última vista; la primera vez, cuadrícula (propuesta, revisable) |
| **Identidad propia** | Paleta cálida de papel y tinta, títulos en serif e icono definitivo, en lugar del color dinámico del sistema | Pendiente. El tema global ya retira el color dinámico. Conocido: al arrancar, la ventana es clara un instante aunque el tema sea oscuro |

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
**Confirmado por el usuario (2026-12-17), sin implementar:**
- Tema predeterminado: **Tinta azul**. Letra de los títulos: **Newsreader**.
- Las tres paletas (Tinta azul, Lacre y Nogal) quedan como temas elegibles, y el selector enseña la paleta de cada uno.
- El icono se diseñará después, con una skill de diseño específica.

| Tema | Fondo | Texto | Acento |
|---|---|---|---|
| Tinta azul | `#FBF7EE` | `#1F2733` | `#24476B` (selección: `#CFDDEC`) |
| Tinta azul noche | `#14191F` | `#E6E0D2` | `#8FB4D9` |
| Lacre | `#FAF5EA` | `#2B2622` | `#8C2F26` |
| Lacre noche | `#1C1815` | `#EADFCB` | `#E5917A` |
| Nogal | `#F5EFE3` | `#2E2418` | `#7A4E24` |
| Nogal noche | `#1A1510` | `#E9DCC3` | `#D9A25F` |

## Diseño completo (propuesta, pendiente de aprobar)
`diseno/diseno-completo.html` (se abre en el navegador) reúne todas las pantallas previstas, con cualquiera de los temas, e indica cuáles existen y en qué fase llegan las demás. Falta decidir:
1. Navegación con cuatro secciones abajo (lateral en tableta): Biblioteca, Notas, Marcadores y Ajustes.
2. Conservar los ocho temas actuales en el grupo "Más temas".
3. Mover la ubicación de los libros a Ajustes.
4. Colores de resaltado: amarillo, verde, azul, rosa y naranja, más los personalizados.
5. Marca de lectura (única) y marcadores (varios), ambos en la barra del lector.

`diseno/identidad-opciones.html` conserva las opciones que se compararon.
