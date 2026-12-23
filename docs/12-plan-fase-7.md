# Fase 7: copias de seguridad

Base: RF-BCK-001 a 012 y RF-UPD-002 (`01`), con el diseño simplificado de `03`, §5. Este documento manda donde difieran.
**Estado:** decisiones C-1 a C-8, contraseña y etapas aprobadas (usuario, 2026-12-23). Etapa 1 hecha en la 0.3.22. Cómo se combina al restaurar sigue como propuesta, para la etapa 3.

## Decisiones confirmadas (usuario, 2026-12-23)

| # | Tema | Decisión |
|---|---|---|
| C-1 | **Lo borrado hace menos de 30 días** | No vuelve por sí solo. La vista previa dice cuántas cosas son y ofrece un interruptor, apagado, para recuperarlas. Pasados los 30 días la marca caduca y lo que esté en la copia sí vuelve. |
| C-2 | **Deshacer** | «Deshacer la última restauración» deja todo como estaba justo antes, con la copia protectora. Es lo único que reemplaza en lugar de combinar, y avisa de que se pierde lo hecho después. |
| C-3 | **Cuándo se hacen las automáticas** | Al abrir Atril por primera vez cada mes. Sustituye a la tarea periódica (`03`, §5.7): sin WorkManager ni el permiso de arrancar con el teléfono. Si Atril no se abre, los datos no cambian. |
| C-4 | **Programar una copia manual** (RF-BCK-004) | Retirado. |
| C-5 | **Ajustes al restaurar** | Interruptor: encendido si Atril está vacío, apagado si ya tiene datos. Las letras importadas se recuperan siempre. |
| C-6 | **Contraseña** | Opcional. Cambia RF-BCK-001 y `03`, §5.10, que decían «sin contraseña». |
| C-7 | **Automáticas en la carpeta** | Al elegir carpeta para las copias se guardan también ahí, y se puede apagar. Se conservan las 4 últimas; las manuales nunca se borran solas. Sin carpeta, la pantalla avisa de que desinstalar las borra. |
| C-8 | **Detectar diferencias** | Se compara todo el contenido, no la fecha: hoy la papelera, la asociación, las etiquetas y los libros de una colección cambian sin tocar `modified_at`. La fecha solo marca la versión más reciente. |

## Contraseña (aprobada, usuario, 2026-12-23)

- **Qué protege:** lo que sale de Atril (carpeta y Compartir). Las copias internas ya las aísla Android.
- **Una sola**, para todas las copias, escrita dos veces al ponerla. Atril la recuerda en el teléfono, para que las automáticas no la pidan; en otro teléfono hay que escribirla.
- **Si se olvida**, las copias cifradas con ella no se pueden abrir. Se avisa antes de ponerla.
- Ponerla, cambiarla o quitarla no afecta a las copias ya hechas: cada una conserva la suya.
- La fecha se ve sin contraseña, para la lista; la vista previa la pide.
- Sin contraseña, un texto recuerda que quien tenga el archivo puede leer las notas.
- Cifrado de Android (AES-GCM, con la clave derivada de la contraseña por PBKDF2), sin biblioteca nueva.

## Contenido de la copia (hecho en la etapa 1)

Un ZIP con la base de datos, las portadas de las colecciones (`files/collection-covers`), las letras importadas (`files/fonts`) con su nombre, los ajustes, las notas en Markdown y un manifiesto (versiones, fecha, conteos y SHA-256 de cada archivo).

Fuera: los EPUB, las portadas de los libros (salen del EPUB al reimportarlo), la lista de archivos vistos en la carpeta y los permisos de carpetas, que Android no deja trasladar.

## Cómo se combina (propuesta)

| Dato | Regla |
|---|---|
| Solo en la copia / solo aquí | Se añade / se queda. |
| Notas y resaltados distintos | Se elige uno a uno, con la versión más reciente ya marcada y un botón para aplicarla a todos (RF-BCK-009). |
| Libros | Por su huella. Gana la posición de la lectura más reciente; sesiones y libros terminados se unen sin duplicar. Sin EPUB salen como «no disponible» y se reconectan al importarlo, que además tendrá que recuperar la portada. |
| Colecciones | Se unen sus libros. Se conserva la portada de aquí; si no hay, entra la de la copia. Las rutas se rehacen: la base guarda la ruta completa. |
| Etiquetas | Por su nombre normalizado, que es único y no se puede cambiar. No hace falta el UUID previsto en `03`, §5.3. |
| Letras | La misma no se duplica. Si otra tiene el mismo nombre de archivo, se guardan las dos. |

Todo en una sola transacción: o se combina entero, o no cambia nada. El archivo se trata como no fiable: se validan las rutas del ZIP, los tamaños, la base, las letras y las imágenes.

## Etapas (aprobadas, usuario, 2026-12-23)

| Etapa | Contenido |
|---|---|
| 1 | **Copia manual:** elegir carpeta, crear, verificar, lista, compartir y eliminar. **Hecha en la 0.3.22.** |
| 2 | **Marcas de eliminado:** base de datos versión 17, con copia previa a la migración (RF-UPD-002). |
| 3 | **Restaurar:** vista previa, copia protectora, conflictos, libros no disponibles y deshacer. |
| 4 | **Contraseña opcional.** |
| 5 | **Automáticas** e informe de actividad (RF-BCK-012). |

La maqueta ya recoge las cinco (`diseno/atril-aves.html`, «Ajustes y copias»). «Marcadores» no sale hasta la Fase 6.

## Etapa 1: copia manual (0.3.22)

- **Dónde:** Ajustes › Copias de seguridad. Sin carpeta elegida, «Crear copia ahora» la pide y después crea la copia. La fila de Ajustes enseña la fecha de la última.
- **Nombre:** `Atril 2026-12-23 16.42.zip`. La lista lee la fecha de ahí y solo enseña archivos con ese nombre; los demás de la carpeta ni se muestran ni se tocan.
- **Base de datos:** se copia con una transacción abierta, para que nadie escriba entretanto. En la copia se quita la lista de archivos vistos en la carpeta y se compacta, para que no queden restos de lo borrado.
- **Comprobación:** el ZIP se verifica con el manifiesto. En la carpeta se escribe como `.parcial`, se relee entero y solo entonces recibe su nombre; un `.parcial` olvidado se borra al crear la siguiente. Exige que la carpeta permita renombrar, como las de Android, SD y USB; si no, avisa y no deja copia.
- **Ajustes:** van todos salvo los permisos de carpetas y el último archivo recibido. Uno nuevo entra solo.
- Sigue aunque se salga de la pantalla, y se puede cancelar hasta que empieza a escribir en la carpeta.
- Código: `data/backup/` y `ui/settings/BackupScreen.kt`. Sin bibliotecas ni permisos nuevos.

## Cuánto ocupan

Medido en el emulador con textos inventados y el código real, sin letras ni portadas:

| Uso | Datos | Copia |
|---|---|---|
| Medio | 50 libros, 300 notas, 800 resaltados, 1500 sesiones | 0,65 MB |
| Muy intenso | 300 libros, 2000 notas, 5000 resaltados, 10 000 sesiones | 4,3 MB |

Se suma cada letra importada, de 0,1 a 0,8 MB ya comprimida (seis letras de Windows), y cada portada de colección, que apenas se comprime. Las manuales no tienen límite: por eso la pantalla enseña cuánto ocupan todas.

**Se mantiene una copia completa por archivo.** Guardar solo los cambios ahorraría pocos MB y una copia dañada estropearía las siguientes. **Propuesta, solo si algún día pesan de más:** guardar las letras una sola vez en la carpeta; a cambio, un archivo suelto ya no bastaría para restaurarlo todo.
