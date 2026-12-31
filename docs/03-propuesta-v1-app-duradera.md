# Propuesta v1: revaloración de requisitos y plan para una app duradera

Fecha: 2026-11-05 · Complementa `02-informe-revision-especificacion.md`. Donde difieren (sobre todo traducción y actualizaciones), este documento tiene prioridad. **Nombre, applicationId y Fase 0: prevalece `04-estado-fase-0.md`** (el applicationId de abajo, `...lectorepub`, fue sustituido por `io.github.guscoria.metanoiaatril`). Todo lo marcado **Propuesta** requiere aprobación del usuario; lo marcado **Confirmado** ya fue aprobado.

## 1. Dirección indicada por el usuario (registro)
- Prioridad: **TTS**, **display del lector** y **área de notas**.
- Diccionario offline para palabras: hasta **2 o 3 palabras**.
- Traducción de frases: **no se integra WordReference ni modelos locales**; se usa una **app externa ya instalada** (la de WordReference o Google Translate) que hace su propia petición.
- Distribución por **APK** (propio o espejo, lo que sea mejor).
- Preferencia por herramientas **gratuitas**, sin costo para los usuarios.

### 1.1 Decisiones confirmadas por el usuario
- **Copias de seguridad: solo datos** (no incluyen los EPUB; desde la 0.3.36 se pueden incluir con un interruptor, apagado al principio: `12`) y **diseño simplificado de la sección 5**, que sustituye a las cadenas incrementales (RF-BCK-002, 005 y 010 quedan modificados).
- **Marcas de eliminado en las copias: se conservan 30 días** (igual que la papelera de notas).
- **applicationId:** basado en el usuario de GitHub (github.com/GusCoria; minúsculas, sin guiones). Debe mantenerse sin cambios después del primer lanzamiento. Valor vigente: ver `04-estado-fase-0.md`.
- **WordReference:** la prueba en el teléfono del usuario **funcionó** (aparece en el menú de selección de texto). Se usará `ACTION_PROCESS_TEXT`. Falta anotar modelo y versión de Android donde se probó.
- **Libro terminado (cierra el pendiente 1 de la especificación):**
  - **Automático:** al llegar al final del libro y pasar a la página siguiente se marca como terminado. En desplazamiento vertical continuo cuenta el intento de avanzar estando ya en el final.
  - **Aviso con Deshacer** tras el marcado automático.
  - **Manual:** opción en el menú, con confirmación, para marcarlo como terminado.
  - **TTS:** al llegar al final del libro, la lectura **se detiene y no marca** el libro.
  - **Libro ya terminado:** el menú **no ofrece quitar la marca por sí sola**, sino **"Empezar a leer de nuevo"**: quita la marca de terminado y **reinicia el progreso y la posición guardados**. Se conservan notas, marcadores y resaltados (RF-LECT-003).

## 2. Distribución y actualizaciones

| Opción | Costo | Actualizaciones | Valoración |
|---|---|---|---|
| **A. APK propio en GitHub Releases + Obtainium** | Gratis | Obtainium revisa versiones en segundo plano; con Android 12+ puede actualizar automáticamente | **Recomendada como canal principal** |
| B. APKMirror | Gratis | Manual para el usuario | Comunidad muy curada, sin garantía de publicar tu app. No sirve como canal principal |
| C. F-Droid / IzzyOnDroid | Gratis | Automáticas desde la tienda | Buena opción posterior; exige código abierto y dependencias libres |
| D. Google Play | Cuota de registro (no gratis) | Automáticas | Fuera de lo "gratuito"; obliga a cumplir el target API vigente |

**Consecuencias (Propuesta):**
- RF-UPD-001 (revisión mensual propia, últimas cuatro versiones) **se retira de la app**: la actualización la gestiona Obtainium o la tienda. RF-UPD-002 (respaldo antes de migrar) se mantiene.
- Sin servidor propio y sin comprobar versiones desde la app → la app **no necesita permiso INTERNET**.
- **Clave de firma:** guardar copias de la keystore en lugar seguro; si se pierde, los usuarios no podrán actualizar sobre su instalación.
- Publicar el hash SHA-256 de cada APK en la página de la versión.

## 3. Revaloración de requisitos por módulo

| Módulo | Propuesta | Cambios y razones |
|---|---|---|
| **Importación (RF-IMP)** | Mantener, por etapas | v1: SAF, Compartir, Abrir con, importación múltiple, duplicados por hash del contenido, metadatos y portada. La **reparación automática** (RF-IMP-004) queda pendiente de definir qué errores son "recuperables"; en v1: validar que Readium abre el archivo, avisar y conservar el original. Sustitución con recuperación de anotaciones: etapa posterior |
| **Biblioteca (RF-BIB)** | Mantener | Riesgo bajo. Recuperación de colecciones al reimportar: sigue pendiente |
| **Lector (RF-LECT)** | Mantener, con ajustes | Cuatro márgenes por padding del contenedor Compose. Quitar "Justificación" del panel. Regla de "terminado" **confirmada** (sección 1.1). Añadir: enlaces internos y notas al pie con botón de volver |
| **Selección contextual (RF-SEL)** | Mantener, cambia "Traducir" | "Traducir" pasa a **Consultar en otra app** (sección 4) |
| **TTS (RF-TTS)** | Mantener completo | Núcleo del proyecto. Readium + sesión Media3 (ver informe). Se detiene al final del libro |
| **Mis notas (RF-NOT)** | Mantener | Importación Markdown (RF-NOT-022) en una versión posterior (alta complejidad); la exportación sí en v1 |
| **Marcadores y resaltados (RF-MAR)** | Mantener | El resaltado básico se adelanta porque las notas pueden crearse desde un resaltado (RF-NOT-003/005). Superposición permitida, sin recorte |
| **Traducción (RF-TRA)** | **Reemplazar** | Se retira casi todo RF-TRA-001..009; ver sección 4 |
| **Diccionarios (RF-DIC)** | Mantener, ajustes | StarDict primero; DSL después (parser propio). Instalación por SAF, copia a almacenamiento privado e índice SQLite. Sin diccionarios incluidos por defecto en v1. "Descargar/Actualizar" se reduce a **instalar desde archivo** |
| **Copias de seguridad (RF-BCK)** | **Simplificado (confirmado)** | Datos únicamente; diseño de la sección 5 |
| **Sistema (RF-SYS)** | Reducir | SYS-001/002 solo al copiar diccionarios (espacio y limpieza de parciales). SYS-003 (guardado de progreso) se mantiene |
| **Actualizaciones (RF-UPD)** | Retirar UPD-001 | Delegado a Obtainium o tienda |
| **Técnica (RF-TEC)** | Ajustar | Se retiran Retrofit/OkHttp y cualquier ML de traducción |

## 4. Traducción simplificada
- **Palabra o hasta 3 palabras:** consulta en el diccionario offline instalado. Si no hay entrada exacta: "No encontrado" y la opción de consultar en otra app. *(Propuesta; el límite de 2 o 3 palabras está confirmado.)*
- **Más de 3 palabras:** se ofrece **Consultar en otra app** directamente. *(Propuesta.)*
- **Consultar en otra app (mecanismo confirmado):** la app envía el texto con `ACTION_PROCESS_TEXT`, solo lectura, a través del selector del sistema. WordReference lo acepta en el teléfono del usuario; Google Translate también se registra para esa acción. Requiere declarar `<queries>` para esa acción.
- **Plan B** si en otro teléfono no aparece: abrir la URL de WordReference con `ACTION_VIEW`.
- **Privacidad:** el texto sale únicamente cuando el usuario elige una app en el selector del sistema.
- Efecto: desaparecen modos de traducción, panel propio, historial de proveedores, descargas de modelos y la dependencia de servicios externos.

## 5. Copias de seguridad: diseño (Confirmado)
**Modificado el 2026-12-23** en `12-plan-fase-7.md`: puntos 5 (lo borrado se puede recuperar), 7 (automáticas al abrir Atril, sin tarea periódica) y 10 (contraseña opcional). Se añaden las letras importadas y «Deshacer la última restauración».

Con copias de **solo datos**, pesan poco: las cadenas incrementales dejan de justificarse. El diseño aprobado es:
1. **Un archivo por copia**, comprimido, con: instantánea de la base de datos, imágenes de portada de las colecciones (`files/collection-covers/`, desde el 2026-12-21), preferencias en JSON, manifiesto (versión de la app y del esquema, fecha, conteos, suma SHA-256) y una **exportación legible de las notas en Markdown**.
2. **Escritura atómica:** archivo temporal, verificación y solo entonces renombrar. Nunca queda una copia parcial válida; cancelar siempre es seguro.
3. **Identificadores estables** (UUID + fecha de modificación) en notas, marcadores, resaltados, etiquetas y colecciones, para fusionar sin duplicar (RF-BCK-008).
4. **Libros por huella del contenido** más metadatos: al restaurar sin los EPUB, aparecen como "no disponibles" y se reconectan al reimportarlos.
5. **Eliminaciones:** se conserva la marca de eliminado **30 días** para que restaurar no resucite lo borrado.
6. **Restauración:** validar → vista previa con conteos → copia protectora → restaurar en una base temporal, migrarla al esquema actual y fusionar → resolver conflictos individualmente (notas, marcadores, resaltados). Una app antigua avisa si la copia es de un esquema más nuevo.
7. **Automáticas:** tarea periódica que comprueba si la última copia es anterior al mes actual; últimas 4; almacenamiento privado más **copia opcional en carpeta SAF** (lo privado se borra al desinstalar).
8. **Manuales:** sin límite, en la carpeta externa elegida; compartir con el menú Compartir si el usuario lo desea.
9. **Secciones del módulo:** Automáticas, Manuales, Restaurar, Informe de actividad (se elimina "Cadenas importadas"; "importar copia" pasa a ser una acción de Restaurar).
10. Contraseña opcional desde la 0.3.37 (cambia RF-BCK-001; `12`).

## 6. Pila tecnológica gratuita (Propuesta, sin confirmar)
| Área | Elección | Nota de durabilidad |
|---|---|---|
| Lenguaje / UI | Kotlin, Jetpack Compose, Material 3 | Respaldo de Google |
| Lector EPUB | Readium Kotlin Toolkit (BSD) | Mantenido; minSdk 23 |
| Datos | Room con `exportSchema` y migraciones probadas | Evita perder datos al actualizar |
| Preferencias | DataStore | |
| Segundo plano | WorkManager | Copias y limpieza de papelera |
| TTS | `TextToSpeech` de Android vía Readium, sesión Media3 | Sin costo |
| Editor de notas | compose-rich-editor, **detrás de una interfaz propia** | Aún en versión rc; sustituible sin tocar el resto |
| Diccionarios | StarDict + DSL, con lectores propios | La biblioteca encontrada es GPL-3 (`13`) |
| DI | Hilt | |
| Red | **Ninguna** (sin permiso INTERNET) | Se retiran Retrofit/OkHttp |

Fuente de diccionarios gratuitos sugerida (no incluida): FreeDict (140+ diccionarios, ~45 idiomas, StarDict); la mayoría bajo GPL, por lo que **no conviene empaquetarlos** en la app.

## 7. Prácticas para que la app dure
1. **Datos:** Room con esquemas versionados y pruebas de migración desde la primera versión; copia automática antes de migrar.
2. **Formatos abiertos:** notas en Markdown, copias con manifiesto documentado, EPUB originales sin modificar.
3. **Sin servidores.**
4. **Plataforma:** subir `targetSdk` cada año y probar en cada versión nueva de Android.
5. **Dependencias:** pocas, fijadas en el catálogo, y las inestables (editor, parser DSL) detrás de interfaces.
6. **Pruebas automáticas** para la lógica pura: título automático, normalización de etiquetas, límites, coincidencia de ubicaciones, restauración combinada, migraciones.
7. **Permisos mínimos:** sin INTERNET, sin almacenamiento global. Necesarios: notificaciones (TTS) y servicio de primer plano de reproducción.
8. **Sin telemetría.** Errores en el informe de actividad local.
9. **Documentación viva.**

## 8. Hoja de ruta sugerida
| Fase | Contenido |
|---|---|
| 0 | Cimientos: proyecto, tema M3, catálogo de versiones, Hilt (Room/DataStore llegan en su fase) |
| 1 | Núcleo de lectura: importar (SAF, Compartir), abrir con Readium, ajustes visuales, posición persistente, lista mínima de libros |
| 2 | **TTS completo**: reproducción, resaltado de párrafo, notificación, interrupciones, temporizador |
| 3 | **Notas** + selección contextual + resaltado básico + etiquetas + papelera + exportar Markdown |
| 4 | Biblioteca completa: colecciones, filtros, duplicados, eliminación y reimportación, marca de terminado y "Empezar a leer de nuevo" |
| 5 | Diccionarios StarDict + "Consultar en otra app" |
| 6 | Mis marcadores y resaltados (gestión completa) |
| 7 | Copias de seguridad, restauración y migraciones protegidas |
| 8 | Importación Markdown, DSL, accesibilidad, pulido y publicación (GitHub + Obtainium) |
| 9 | Estadísticas y metas: tiempo leído y escuchado, libros terminados y metas, desde un icono en la Biblioteca (`08`, M-15 a M-18). Va después de la 6 y antes de la 8 |

**Orden aprobado (usuario, 2026-12-21)**, con las Fases 1 a 4 terminadas:
1. Arreglos pequeños en un solo APK: aviso de falta de espacio, «Cancelar» al importar y prueba automática del importador. **Hecho** (APK 0.3.3, `11`, «Arreglos pequeños»). Las portadas sin imagen ya tenían su título.
2. Fase 7, copias de seguridad, **antes** del diccionario. Primera etapa: copia manual a una carpeta elegida y restauración con vista previa.
3. Fase 5 (diccionario) y después la Fase 6.

**Orden revisado (usuario, 2026-12-22, `08`, M-13, M-18 y M-19):** antes de la Fase 7, lo pequeño: voces fijadas, contacto y donaciones, el interruptor de «Poner marca» y el cronómetro del lector. Después, Fases 7, 5, 6, 9 y 8. Se suman a lo pequeño M-20 a M-23 y, tras las voces fijadas, las letras (M-24; M-25, propuesta).

Después de los arreglos y antes de las copias (usuario, 2026-12-21): elegir varios libros a la vez y la portada de las colecciones (`11`, etapa 8). **Hecho** (2026-12-21).

## 9. Pendientes
1. Anotar modelo de teléfono y versión de Android de la prueba de WordReference.
2. Reglas abiertas de la especificación: recuperación de colecciones al reimportar, qué errores de EPUB son reparables, límites de DSL, accesibilidad y pruebas en distintas versiones de Android.
3. Propuestas de las secciones 2, 4 (umbral de más de 3 palabras) y 6 aún sin aprobar.
4. **Marca de lectura «dónde me quedé»** (usuario, 2026-12-19; por revisar, sin fecha): se puede poner, pero no quitar ni ver en una lista. Hoy hay una sola por libro (`07`, D-TTS-4). Por decidir: cómo quitarla y si la lista muestra esa marca de cada libro o es la de los marcadores de la Fase 6 (RF-MAR-005/006), que aún no existen. Desde el 2026-12-21 también se pone desde la hoja de selección (`07`, D-TTS-4). **Decidido en `14`, MA-10 (aprobado el 2026-12-28): se podrá quitar desde la hoja de la bandera; no sale en «Mis marcadores». Hecho en la 0.3.57.**
5. **Buscar dentro del libro** (pedido por el usuario, 2026-12-28; **hecho en la 0.3.51** y probado en el teléfono): una barra de búsqueda en el lector para encontrar texto en el libro abierto. La especificación no lo incluye: RF-BIB-004 busca libros en la biblioteca. Usa el buscador de Readium. **Decisiones, medidas y límites en `14`, MA-1 a MA-6 y «Etapa 1».**
6. **Los marcadores funcionan raro en modo continuo** (usuario, 2026-12-29): el marcador queda en un renglón distinto del que se estaba leyendo, y no se sabe qué parte del texto se marca. **Hecho en la 0.3.69 y probado en el teléfono** (373 a 380, usuario, 2026-12-30). Eran tres cosas:
   - **Se guardaba un renglón que no se veía:** para tocar la cinta hacen falta los controles, y en continuo la cabecera tapa los dos o tres primeros renglones. **Aprobado por el usuario (2026-12-30):** al tocar la cinta, Atril pide tocar el renglón que se quiere marcar. Descartado: marcar sin preguntar el primero que se vea debajo de la cabecera.
   - **Al volver al marcador, su renglón quedaba otra vez tapado,** desde el índice y desde «Mis marcadores»; también con los resaltados.
   - **La cinta salía arriba.** Ahora, en continuo, va al lado del renglón marcado y se mueve con él.
   - Los detalles, en [docs/14](14-plan-fase-6.md), etapa 2.
7. **Pantallas de tableta** (usuario, 2026-12-29): las de ahora no le convencen. En la maqueta, sección «Tableta y horizontal», **aprobado (usuario, 2026-12-29):** la biblioteca de «Todo a la vista» con el lector de «Estantería». Las demás propuestas se guardan en la maqueta, por si se usan más adelante. Sin programar. El usuario tiene una tableta Huawei; en ella, las opciones «Marcadores» y «Resaltados» salen torcidas (**por revisar**, sin reproducir). Causa posible, leída en el código: en `SavedScreen.kt` esas opciones miden 480 dp como mucho y van pegadas a la izquierda, mientras las tarjetas ocupan todo el ancho.

## 10. Decisiones sobre la publicación (usuario, 2026-12-29)
- **Cuándo:** cuando esté todo, es decir, al terminar la Fase 8 completa, con Markdown y DSL.
- **Dónde:** primero GitHub con Obtainium; **Google Play, después**. Cambia la recomendación de la sección 2, que la dejaba fuera.
- **Aves e icono:** no se publica hasta tener **todos** los definitivos, hechos por una persona.
- **Importar Markdown (RF-NOT-022):** lo exportado por Atril vuelve completo, con libro, fechas y etiquetas; de otras apps, cada archivo entra como una nota con su texto y su formato.
- **Compartir una sola nota como imagen:** idea del usuario, **por definir**; no está en la especificación. Falta decidir qué lleva la imagen y en qué fase va.
- **Licencia:** **GPL-3.0**. Falta añadir el archivo `LICENSE` al repositorio.
- **Traducción:** se decide más adelante. No impide publicar.

**Lo que pide Google** (páginas oficiales de ayuda, leídas el 2026-12-29; volver a mirarlas antes de publicar):
- Cuenta de Play: 25 dólares, una vez, con documento de identidad. Muestra en público el nombre legal, el país y el correo; si la app gana dinero en Play, también la dirección completa.
- Una cuenta personal nueva necesita una prueba cerrada con 12 personas durante 14 días seguidos antes de publicar.
- **Donaciones:** Google no exige su sistema de pago si el 100 % llega al creador y no se da nada a cambio. El enlace de Atril parece encajar, pero ninguna página habla de un enlace así en una app gratuita. **Revisión necesaria** antes de publicar.
- **También fuera de Play:** en 2027, los móviles Android con certificación de Google solo dejarán instalar apps nuevas de desarrolladores verificados. Afecta al APK de GitHub. Hay una cuenta gratuita, sin documento, con un máximo de dispositivos (una página de Google dice 20 y otra 50). México no tiene fecha publicada.
