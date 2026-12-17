# Propuesta de la Fase 1: núcleo de lectura (2026-12-07)

**Estado: dependencias de la sección 2 aprobadas (2026-12-16): Readium 3.4.0, Room 2.8.5, DataStore 1.3.0, lifecycle 2.11.** Las decisiones de la sección 3 siguen siendo propuestas hasta el prototipo. Alcance según la hoja de ruta (`03-propuesta-v1-app-duradera.md`, sección 8): importar (SAF, Compartir), abrir con Readium, ajustes visuales, posición persistente y lista mínima de libros. Los requisitos exactos salen de `01-especificacion-funcional-maestra.md`.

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

## 4. Pendientes antes de implementar
1. ~~Aprobación de la sección 2~~: aprobada el 2026-12-16.
2. Investigar y proponer: librería de navegación entre pantallas, carga de portadas, y el reparto en paquetes (`data`, `domain`, `service`) que justifique esta fase.
3. Revisar en la especificación los requisitos de importación, biblioteca y lector que entran en la Fase 1 y marcar cuáles quedan para fases posteriores.
4. Primer prototipo, aislado: abrir un EPUB con Readium y comprobar desugaring, márgenes y posición. Hasta entonces, ninguna decisión del punto 3 es firme.

## 5. Resultado del prototipo (2026-12-16)
Código: `app/src/debug/.../prototype/ReaderPrototypeActivity.kt`. Está **solo en debug** y el APK release no lo incluye. Se lanza con
`adb shell am start -n io.github.guscoria.metanoiaatril/.prototype.ReaderPrototypeActivity` (añadir `--ez pick true` para elegir otro libro).
Probado en emulador (API 37) con un EPUB sintético y tres EPUB reales (Camus, Hugo, Dostoievski).

| Comprobación | Resultado |
|---|---|
| Compilar con Readium 3.4.0 + desugaring 2.1.5 | Correcto. **Requirió Hilt 2.61**: Readium usa metadatos de Kotlin 2.4 (no 2.3 como decían los terceros de la sección 1) y Hilt 2.59.2 falla al procesarlos |
| Permisos | Readium no pide INTERNET. Media3 (transitivo) añade `ACCESS_NETWORK_STATE` y `WAKE_LOCK`: se eliminan en el manifiesto. Revisar `WAKE_LOCK` en la Fase 2 (TTS) |
| Abrir por SAF sin permisos globales | Correcto, con permiso persistente sobre la URI. Portadas, CSS de la editorial y paginación correctos en los tres libros reales |
| D-LEC-3: cuatro márgenes con relleno del contenedor | **Funciona** en vertical y horizontal. Pendiente de diseño: el color de fondo del contenedor debe coincidir con el del tema del lector |
| D-LEC-9: guardar y restaurar el `Locator` completo | **Funciona**: se restaura exacto al cerrar y reabrir. Al rotar se recoloca en la página más cercana, porque cambia la paginación, y vuelve a la misma progresión al regresar a vertical |
| Muerte del proceso | El prototipo cierra el lector, como indica la guía de Readium. En la Fase 1 se reabrirá desde la posición guardada |

Observaciones para la Fase 1: hacen falta `fragment-ktx` o la API estándar de `FragmentManager` (el prototipo usa la estándar). Readium se monta en una `FragmentActivity`. Alojarlo dentro de Compose (D-LEC-1) aún no se ha probado.
