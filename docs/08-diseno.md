# Dirección de diseño (2026-12-17)

Ideas propuestas con la skill `mobile-android-design` (Material Design 3) y **aprobadas por el usuario**. No están implementadas salvo que se indique.

| Idea | Qué es | Estado |
|---|---|---|
| **Tema global** | El tema elegido (los 8 de lectura) se aplica a toda la app: biblioteca, barras, panel y diálogos. Un solo lugar para elegir el aspecto | En curso |
| **Lector más inmersivo** | Barra superior solo con el título; controles con iconos (índice, marcadores, TTS, ajustes) en una barra inferior flotante | Hecho (Fase 2, etapa 2), salvo el icono de marcadores, que llegará con su función (Fase 6) |
| **Seguir leyendo** | Los libros que se están leyendo van primero, del leído más recientemente al más antiguo; después, los no abiertos | Hecho (2026-12-17). El usuario descartó la tarjeta aparte porque puede leer varios libros a la vez |
| **Cuadrícula de portadas** | Portadas grandes con el progreso encima, alternable con la lista (RF-BIB-001, adelanta parte de la Fase 4); se adapta a tableta y horizontal | Hecho (2026-12-17). Se recuerda la última vista; la primera vez, cuadrícula (propuesta, revisable) |
| **Identidad propia** | Paleta cálida de papel y tinta, títulos en serif e icono definitivo, en lugar del color dinámico del sistema | Pendiente. El tema global ya retira el color dinámico. Conocido: al arrancar, la ventana es clara un instante aunque el tema sea oscuro |

| **Estado de lectura en la biblioteca** | Sin empezar: no mostrar nada. Terminado: cambio de color en la interfaz (RF-BIB-002) | Sin empezar: hecho (2026-12-17). Terminado: pendiente del estado "terminado" (reglas en docs/03, §1.1) |

**Requisitos nuevos** (confirmados por el usuario): "Seguir leyendo" y el tema global no estaban en la especificación.
