# Propuesta de la Fase 1: núcleo de lectura (2026-12-07)

**Estado:** el desarrollador aprobó el 2026-12-07 la sección 2 tal como se propone (Readium 3.4.0, Room 2.8.5, DataStore 1.3.0, lifecycle 2.11), con la reserva de verificar los requisitos de Readium en la primera compilación. Lo demás (secciones 3 y 4) sigue siendo **Propuesta**. No se ha escrito código de la Fase 1. Alcance según la hoja de ruta (`03-propuesta-v1-app-duradera.md`, sección 8): importar (SAF, Compartir), abrir con Readium, ajustes visuales, posición persistente y lista mínima de libros. Los requisitos exactos salen de `01-especificacion-funcional-maestra.md`.

## 1. Versiones comprobadas en fuentes (consulta del 2026-12-07)
| Biblioteca | Última estable encontrada | Observaciones |
|---|---|---|
| Readium Kotlin Toolkit | 3.4.0 (12 sep 2026); anteriores 3.3.0 (3 jun) y 3.2.0 (14 may) | minSdk 24 (compatible con nuestro 29). Las versiones menores pueden traer cambios incompatibles pequeños |
| Room | 2.8.5 (9 sep 2026) y, en paralelo, Room 3.0.3 (paquete `androidx.room3`) | Room 3 se centra en Kotlin Multiplatform, solo usa KSP y cambia el paquete; deja de admitir SupportSQLite salvo con un módulo de compatibilidad |
| DataStore | 1.3.0 (21 oct 2026) | |
| AndroidX core | 1.19.1 | Readium 3.4.0 depende de core 1.19 |

**Requisitos de Readium 3.4.0.** Según dos proyectos de terceros (no la documentación oficial de Readium, que no los lista en la página de versiones): AGP 9.1 o superior, compileSdk 37, desugaring de la biblioteca base de Java, metadatos de Kotlin 2.3 o superior, lifecycle 2.11 y Media3 1.11. Nuestra configuración ya cumple AGP, compileSdk y Kotlin; faltaría activar el desugaring. **Por verificar en la primera compilación con Readium.**

## 2. Dependencias propuestas para la Fase 1
| Dependencia | Versión propuesta | Por qué |
|---|---|---|
| `readium-shared`, `readium-streamer`, `readium-navigator` | 3.4.0 | Abrir EPUB, leer metadatos y mostrar el lector. Es la versión más reciente y nuestra cadena de herramientas ya coincide. Alternativa conservadora: 3.3.0 |
| Room (`room-runtime`, `room-ktx`, `room-compiler` con KSP) y plugin de Room | **2.8.5** | Biblioteca y posición se guardan en SQLite. Recomiendo 2.x porque la app es solo Android; Room 3 aporta Multiplatform, que no necesitamos, y cambia la API. Se activa `exportSchema` desde el inicio |
| DataStore Preferences | 1.3.0 | Ajustes visuales del lector |
| lifecycle (viewmodel-compose, runtime-compose) | 2.11.x | ViewModel y estado en Compose (MVVM) |
| Desugaring (`desugar_jdk_libs`) | por verificar | Lo pide Readium 3.4.0, según los terceros |

**No se añaden todavía:** WorkManager (Fase 7), Media3 como dependencia propia (Fase 2; Readium puede traerlo de forma transitiva), editor de notas (Fase 3), carga de imágenes para portadas y navegación entre pantallas (pendientes de investigar, ver sección 4).

## 3. Decisiones de la hoja de ruta que esta fase necesita (siguen siendo propuestas)
- D-LEC-1: alojar el navegador de Readium (Fragment) dentro de Compose.
- D-LEC-2: ajustes con `EpubPreferences` de Readium, guardados con DataStore.
- D-LEC-3: cuatro márgenes con relleno del contenedor Compose, porque `pageMargins` de Readium solo es horizontal. **Revisión necesaria:** confirmar en prototipo.
- D-LEC-5: justificación fija; quitar "Justificación" del panel (contradicción RF-LECT-008/009).
- D-LEC-9: guardar el `Locator` completo en la posición.
- Importación por SAF sin permisos globales; duplicados por huella del contenido (propuesta ya listada en la sección 3 del doc 03).

## 4. Investigación adicional (2026-12-07)
- **Navegación:** Navigation 3 tiene versión estable 1.2.2 (2 dic 2026), con una 1.3.0-alpha en paralelo. Propuesta: Navigation 3 estable, añadida solo cuando haya más de una pantalla real (lista de libros y lector).
- **Portadas:** Coil 3 (`coil-compose`, 3.5.0 es la versión listada en Maven Central). Propuesta: usar solo `coil-compose` **sin** el módulo de red, para no incorporar acceso a Internet. Alternativa: decodificar la portada a `Bitmap` sin biblioteca. Pendiente de decidir cuando se defina la vista de biblioteca.

## 5. Requisitos de la especificación y su relación con la Fase 1 (Propuesta)
| Requisito | Fase 1 | Nota |
|---|---|---|
| RF-IMP-001 importación nativa | Sí | SAF, Compartir y Abrir con |
| RF-IMP-002 ubicación de almacenamiento | Sí | Hay que decidir copia privada frente a referencia SAF antes de implementar |
| RF-IMP-003 metadatos | Sí | Con Readium |
| RF-IMP-005 duplicados | Sí | Por huella del contenido |
| RF-IMP-007 formatos incompatibles | Sí | Rechazo con aviso |
| RF-IMP-004 EPUB dañados, RF-IMP-006 eliminación | Parcial | Validar que Readium abre el archivo y avisar; la eliminación completa va con la Fase 4 |
| RF-LECT-001 modos, 002 tabla de contenidos, 003 continuidad | Sí | La marca de terminado va con la Fase 4 |
| RF-LECT-004 interfaz, 005 temas, 006 tipografía, 007 márgenes, 008 formato, 009 organización de ajustes | Sí, mínimo | Contradicción abierta RF-LECT-008/009 (ver sección 3) |
| RF-LECT-010 pantalla encendida | Sí | |
| RF-BIB-001..006 biblioteca completa, colecciones, filtros | No | Fase 1 solo tiene una lista mínima; el resto va con la Fase 4 |

Esta asignación es una lectura mía de los títulos de los requisitos; antes de implementar hay que revisar el texto completo de cada uno.

## 6. Decisión sobre RF-IMP-002 (2026-12-07)
El desarrollador decidió que los libros importados **solo guarden la referencia** (permiso persistente de SAF), sin copiar el EPUB. La especificación lista como **Confirmado** que el usuario elige entre almacenamiento privado y carpeta externa; esta decisión **modifica ese requisito** y la especificación debe actualizarse. Consecuencias a resolver (**Revisión necesaria**):
- **Compartir y Abrir con (RF-IMP-001):** esos intents suelen dar un permiso temporal que no se puede volver persistente (por verificar con el prototipo). Opciones: copiar el archivo solo en esos casos, o pedir al usuario que lo elija desde el selector.
- **RF-IMP-004 (reparación):** conservar el original y usar una versión corregida exige guardar un archivo. Con referencias solo, la reparación tendría que hacerse en memoria o guardar una copia aparte.
- **RF-IMP-002 (cambio de ubicación posterior):** pasa a ser "reasignar la referencia" a otro archivo.
- **Archivo movido o borrado:** el libro queda "no disponible" mientras no se reasigne; las copias de seguridad ya contemplan ese estado.

## 7. Prototipo (rama `prototipo/readium-abrir-epub`, sin compilar)
Una actividad aparte, a la que se llega con un botón en la pantalla inicial. Elige un EPUB con el selector nativo, intenta tomar el permiso persistente, lo abre con Readium y muestra `EpubNavigatorFragment` dentro de Compose. Sin base de datos. Qué debe comprobarse al ejecutarlo:
1. Que compile con Readium 3.4.0 y el desugaring (la API se escribió a partir de la documentación de Readium 3.3.0; puede haber diferencias).
2. Que el EPUB se muestre y se pueda pasar de página.
3. Que el texto "Permiso persistente" diga "sí".
4. Que al girar el teléfono no se cierre la app.

## 8. Pendientes antes de implementar
1. Ejecutar el prototipo (sección 7); además faltan por probar márgenes, fuentes y posición. Hasta entonces, ninguna decisión de la sección 3 es firme.
2. Resolver las consecuencias de la sección 6.
3. Confirmar la sección 5 tras leer el texto completo de los requisitos.
4. Primera compilación con Readium en la laptop del desarrollador: yo no puedo compilar.
