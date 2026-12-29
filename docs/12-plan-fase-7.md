# Fase 7: copias de seguridad

Base: RF-BCK-001 a 012 y RF-UPD-002 (`01`), con el diseño simplificado de `03`, §5. Este documento manda donde difieran.
**Estado:** decisiones C-1 a C-8, contraseña y etapas aprobadas (usuario, 2026-12-23). Cómo se combina al restaurar, aprobado el mismo día. Etapa 1 hecha en la 0.3.22, etapa 2 en la 0.3.23 y etapa 3 en la 0.3.24, con arreglos en la 0.3.25 y la 0.3.26. Etapa 4 hecha en la 0.3.36. Etapa 5 hecha en la 0.3.37. Etapa 6, la última, hecha en la 0.3.38 y probada en el teléfono (falta ver el cambio de mes, en enero).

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

### Resultado (0.3.37, 2026-12-24)

- **El archivo:** sigue siendo un ZIP con el mismo nombre. Por fuera solo se ve cuándo se hizo, con qué versión y cuántos libros lleva; dentro, `copia.cifrada` es la copia de siempre, cifrada entera, también los libros. Lleva el formato 3: una versión anterior pide actualizar.
- **El cifrado** (`BackupLock`): AES-GCM de 256 bits por bloques de 64 kB. El de Android no entrega nada hasta comprobar el final, y una copia con libros no cabe en memoria. Cada bloque lleva su número y si es el último: cambiar, quitar, reordenar o cortar se nota. Cada copia tiene su propia clave.
- **Lo que recuerda Atril** no es la contraseña, sino la clave que sale de ella (PBKDF2 con SHA-256, 600 000 vueltas). Está en los ajustes privados de la app, sin cifrar, junto a las notas que protege; nunca sale en una copia.
- **Al restaurar,** solo pregunta si la copia no se abre con la contraseña puesta en este Atril. Escribirla ahí no la pone para las copias nuevas.
- **Cambiarla o quitarla** no pide la anterior: quien ya puede abrir Atril ya puede leer las notas. Atril deja de recordar la anterior, y lo avisa al quitarla.
- **Límite conocido:** no se exige una longitud mínima. Una contraseña corta se puede adivinar probando.

**Verificación:** 126 pruebas unitarias y 93 instrumentadas (5 nuevas); lint sin errores. APK firmado, en el emulador (API 37): actualizar desde la 0.3.36, poner la contraseña, crear con y sin libros, restaurar en un Atril vacío con una contraseña mala y con la buena, la 0.3.36 ante una copia cifrada (pide actualizar) y letra al 200 %. Con unos 300 libros y 1 GB: 56 s en crearla (35 s sin contraseña) y 36 s en restaurarla. **Sin probar:** tarjeta SD, Android 10 a 16 y el tiempo en un teléfono real.

## Contenido de la copia (hecho en la etapa 1)

Un ZIP con la base de datos, las portadas de las colecciones (`files/collection-covers`), las letras importadas (`files/fonts`) con su nombre, los ajustes, las notas en Markdown y un manifiesto (versiones, fecha, conteos y SHA-256 de cada archivo).

Fuera: los EPUB, las portadas de los libros (salen del EPUB al reimportarlo), la lista de archivos vistos en la carpeta y los permisos de carpetas, que Android no deja trasladar.

## Cómo se combina (aprobado, usuario, 2026-12-23)

| Dato | Regla |
|---|---|
| Solo en la copia / solo aquí | Se añade / se queda. |
| Notas, resaltados y marcadores distintos | Se elige uno a uno, con la versión más reciente ya marcada y un botón para aplicarla a todos (RF-BCK-009). |
| Libros | Por su huella. Gana la posición de la lectura más reciente; sesiones y libros terminados se unen sin duplicar. Sin EPUB salen como «no disponible» y se reconectan al importarlo, que además tendrá que recuperar la portada. |
| Colecciones | Se unen sus libros. Se conserva la portada de aquí; si no hay, entra la de la copia. Las rutas se rehacen: la base guarda la ruta completa. |
| Etiquetas | Por su nombre normalizado, que es único y no se puede cambiar. No hace falta el UUID previsto en `03`, §5.3. |
| Letras | La misma no se duplica. Si otra tiene el mismo nombre de archivo, se guardan las dos. Las borradas vuelven siempre: no dejan marca. |

Todo en una sola transacción: o se combina entero, o no cambia nada. El archivo se trata como no fiable: se validan las rutas del ZIP, los tamaños, la base, las letras y las imágenes.

## Etapas (aprobadas, usuario, 2026-12-23)

| Etapa | Contenido |
|---|---|
| 1 | **Copia manual:** elegir carpeta, crear, verificar, lista, compartir y eliminar. **Hecha en la 0.3.22.** |
| 2 | **Marcas de eliminado:** base de datos versión 17, con copia previa a la migración (RF-UPD-002). **Hecha en la 0.3.23.** |
| 3 | **Restaurar:** vista previa, copia protectora, conflictos, libros no disponibles y deshacer. **Hecha en la 0.3.24.** |
| 4 | **Copias con los libros.** Plan aprobado el 2026-12-24, al final de este documento. **Hecha en la 0.3.36** para las manuales; pruebas del teléfono 176 a 184 pasadas (usuario, 2026-12-24). |
| 5 | **Contraseña opcional.** **Hecha en la 0.3.37;** pruebas del teléfono 185 a 192 pasadas (usuario, 2026-12-24). |
| 6 | **Automáticas** e informe de actividad (RF-BCK-012). También con los libros, si el interruptor está encendido (L-3). **Hecha en la 0.3.38;** pruebas del teléfono 193 a 200 pasadas (usuario, 2026-12-27); la 201 espera a enero. |

La maqueta ya recoge las seis (`diseno/atril-aves.html`, «Ajustes y copias»). «Marcadores» no sale hasta la Fase 6.

## Etapa 1: copia manual (0.3.22)

- **Dónde:** Ajustes › Copias de seguridad. Desde la 0.3.28 se guardan en `respaldos`, dentro de la carpeta de Atril (`11`, última sección); sin ella, «Crear copia ahora» la pide y después crea la copia. La fila de Ajustes enseña la fecha de la última.
- **Nombre:** `Atril 2026-12-23 16.42.zip`. La lista lee la fecha de ahí y solo enseña archivos con ese nombre; los demás de la carpeta ni se muestran ni se tocan.
- **Base de datos:** se copia con una transacción abierta, para que nadie escriba entretanto. En la copia se quita la lista de archivos vistos en la carpeta y se compacta, para que no queden restos de lo borrado.
- **Comprobación:** el ZIP se verifica con el manifiesto. En la carpeta se escribe como `.parcial`, se relee entero y solo entonces recibe su nombre; un `.parcial` olvidado se borra al crear la siguiente. Exige que la carpeta permita renombrar, como las de Android, SD y USB; si no, avisa y no deja copia.
- **Ajustes:** van todos salvo los permisos de carpetas y el último archivo recibido. Uno nuevo entra solo.
- Sigue aunque se salga de la pantalla, y se puede cancelar hasta que empieza a escribir en la carpeta.
- Código: `data/backup/` y `ui/settings/BackupScreen.kt`. Sin bibliotecas ni permisos nuevos.

## Etapa 2: marcas de eliminado (0.3.23)

Todavía no se nota al usar Atril: prepara la restauración de la etapa 3.

**Qué deja marca** (tabla `deletions`, base de datos versión 17): qué era, su identificador y cuándo se borró; nunca el texto.

| Se borra | Marca |
|---|---|
| Una nota, del todo | Su id. En la papelera no hace falta: la nota sigue existiendo, con su fecha. |
| Un resaltado | Su id. |
| Una etiqueta | Su nombre normalizado, que es como se reconoce al combinar. |
| Una colección | Su id. |
| Un libro de una colección | La colección y la huella del libro: al combinar se unen los libros, y sin marca volvería. |

- **No la necesitan:** los libros, que conservan su ficha con la fecha (`books.deleted_at`), ni quitar una etiqueta de una nota, que cambia la nota y saldrá como diferencia (C-8). Las letras tampoco: por C-5 se recuperan siempre.
- **Los 30 días** cuentan desde que se borra del todo, no desde que se envía a la papelera. Las marcas caducadas se quitan al abrir Atril.
- **Deshacer** no quita la marca: si lo borrado existe otra vez, la marca no cuenta. La etapa 3 debe mirarlo así.
- **Cómo:** un disparador de SQLite por tabla (`DeletionMarks`), una regla que la propia base ejecuta al borrar una fila. Frente a añadirlo en cada consulta, ningún borrado puede olvidarlo, tampoco los futuros. Room no los conoce: se crean al abrir la base, por si una migración rehace una tabla y se los lleva. **Los marcadores (Fase 6) necesitarán el suyo.** Si una migración futura rehace la propia tabla `deletions`, antes tendrá que quitar los disparadores.

**Copia previa a cada migración** (`CopyBeforeMigrating`, para todas las futuras):
- La base se copia tal como estaba en `databases/before-migration`, dentro de Atril. Se guarda solo la última, 30 días.
- Android migra dentro de una transacción: si algo falla, la base vuelve sola a como estaba. Atril no se abriría hasta instalar una versión corregida, pero no se pierde nada.
- La copia cubre lo que eso no ve: una migración que termina, pero deja mal los datos. **Hoy no hay ningún botón para recuperarla.**
- Si no hay espacio para copiarla, se migra igualmente: la transacción sigue protegiendo los datos.

**Verificación:** 7 pruebas nuevas (cada forma de borrar, caducidad, migración con lo último solo en el diario de SQLite y migración que falla). Con la base real del emulador, de la 16 a la 17, todas las tablas quedaron iguales.

## Etapa 3: restaurar (0.3.24)

**Dónde:** Ajustes › Copias de seguridad › Restaurar una copia. Salen las de la carpeta, «Elegir un archivo» y, tras restaurar, «Deshacer la última restauración». Desde la 0.3.28, un archivo de otro sitio se guarda también en `respaldos` al restaurarlo (`11`, K-4).

**Pasos:** se comprueba la copia sin cambiar nada → vista previa → conflictos, si hay → copia protectora → se combina todo en una transacción. Sigue aunque se salga de la pantalla y ya no se puede cancelar. Si algo falla, la base, los ajustes, las letras y las portadas quedan como estaban.

**Detalles técnicos que la tabla de arriba no fijaba** (decididos al programar; se pueden cambiar):

| Caso | Qué hace |
|---|---|
| Favorito | Queda si lo es en cualquiera de los dos sitios. |
| Libro nunca abierto aquí | Toma de la copia todo lo de la lectura. Con la misma fecha de última lectura, se queda lo de aquí. |
| Nota en la papelera de aquí y activa en la copia | Cuenta como borrada (C-1): solo vuelve con el interruptor. |
| Recuperar una etiqueta borrada | Vuelve a sus notas sin preguntar. |
| Nota de un libro que sigue eliminado | Llega sin asociar. Recuperar la asociación lo decide el usuario (RF-NOT-018). |
| Nota creada desde un libro que en la copia tiene otro, o ninguno | En las copias anteriores a la 0.3.30, vuelve a su libro y capítulo originales (`10`, última sección). |
| Marcas de borrado de la copia | No se usan: lo borrado en otro teléfono no borra nada aquí. |
| Copia de una versión más nueva de Atril | No se abre: pide actualizar. |

**Deshacer** reemplaza todo por la copia protectora (`files/before-restore.zip`), con un matiz de C-2: **los libros importados después se quedan**, porque su EPUB puede ser el único que tenga el usuario, pero solo con su archivo, su portada y sus datos: el favorito, el progreso, las posiciones y el terminado se quitan (usuario, 2026-12-23). Solo se guarda la última, y se borra al usarla. Lo avisan el diálogo de deshacer y, si ya hay una restauración sin deshacer, la vista previa.

**Libros sin su archivo:** en la lista, «No está el archivo. Toca para buscarlo y seguir en el 8 %»; en la cuadrícula, «Falta el archivo». Se reconectan con «Buscar el archivo», al importarlos o si aparecen en `libros`, y recuperan la portada. Desde la 0.3.29, igual para los que pierden su archivo (`11`, «Etapa 2»).

**La copia no es de fiar:** solo se aceptan los nombres que escribe Atril, hasta 512 MB en total y 4 MB por archivo de texto. Se comprueban las huellas, la base, el tipo de cada ajuste, las letras y las portadas. **No se comprueba** que el valor de un ajuste sea razonable, solo su tipo.

**Verificación:** 12 pruebas de la combinación, 8 de restaurar entre dos «teléfonos» simulados (otro teléfono, deshacer, fallo a la mitad, la misma copia dos veces, copias dañadas o manipuladas, copia de la base 16) y 1 de la portada. En el emulador: Atril vacío, conflictos, deshacer con las diez tablas iguales a antes, y libros reconectados al importar y por carpeta.

Código: `BackupRestore` (abre, combina, deshace), `BackupMerge` (las reglas, sin Android), `BackupDao` y `ui/settings/RestoreScreen.kt`. Sin bibliotecas ni permisos nuevos; la base sigue en la versión 17.

### Arreglos de la 0.3.25

Los dos primeros los encontró el usuario en el teléfono. Se reprodujeron con una prueba antes de corregirlos.

- **Deshacer dejaba los favoritos y el progreso** de los libros importados después. `booksAfterUndo` rehace ahora esa ficha solo con los datos del libro.
- **Vincular la carpeta parecía trabado.** `BookFolder.refresh` vincula cada libro en cuanto lo lee, con la portada sacada de la misma copia temporal. Un archivo ya leído en otra búsqueda se vincula sin volver a leerlo entero.
- **Tras importar a mano un libro que se vinculaba, la carpeta dejaba de ofrecer libros nuevos** hasta cerrar la app: Atril esperaba una pregunta sobre notas pendientes que no existía. Encontrado al comprobar lo anterior.
- **Avisa al terminar:** «Se vincularon N libros con su progreso y sus notas». También decía «Leyendo…» o «Vinculando…» con cada libro; se quitó en la 0.3.26.

40 EPUB de 2,2 MB en el emulador, con el proveedor de archivos de Android; tres vueltas, el mejor y el peor valor:

| | Total | Primer libro vinculado | Mayor tiempo sin avanzar |
|---|---|---|---|
| Carpeta, antes | 4,2 a 4,9 s | 4,2 a 4,9 s | 3,2 a 3,6 s |
| Carpeta, ahora | 2,1 a 2,3 s | 0,1 a 0,2 s | 0,04 a 0,13 s |
| A mano (no cambia) | 2,4 a 2,6 s | 0,06 a 0,07 s | 0,07 a 0,11 s |

**Importar a mano no tenía el problema:** ya vinculaba uno a uno y sacaba la portada de la copia temporal. En un teléfono todo será más lento; lo que no se ha medido ahí es cuánto.

**Verificación:** 3 pruebas instrumentadas nuevas y una unitaria ampliada. En el emulador: restaurar en un Atril vacío, 3 libros a mano, 37 por la carpeta, deshacer (40 libros con archivo y portada; ninguno con favorito, progreso ni fecha de lectura) y letra grande.

### Cambios de la 0.3.26

- **Sin «Leyendo…» ni «Vinculando…»** (petición del usuario, 2026-12-24): pasaban tan rápido que no se podían leer. Quedan la barra e «Importando 1 de 3…» o «Revisando tu carpeta: 3 de 40…». La velocidad, vincular uno a uno y el aviso final no cambian.
- **Sin espacio al leer la carpeta, Atril se cerraba,** y otra vez cada vez que se abría la biblioteca. Ahora dice «No hay espacio suficiente para revisar tu carpeta de libros…»; lo ya vinculado se queda y la siguiente búsqueda continúa donde iba.
- **Sin espacio, una portada podía quedar cortada** y darse por buena, porque `Bitmap.compress` no avisa de los fallos de escritura. Ahora se borra: por la carpeta, el libro se vincula en otra búsqueda; a mano, se queda sin portada. Encontrado al comprobar lo anterior.

**Verificación:** el cierre se reprodujo antes de corregirlo con una prueba instrumentada, con el disco del emulador lleno y sin poder crear más archivos.

## Etapa 6: automáticas e informe (0.3.38, 2026-12-24)

- **Cuándo** (`AutomaticBackups`): cada vez que Atril pasa a primer plano mira si falta la del mes; así también vale si se queda abierto de un mes a otro. Si Atril está vacío no la hace: en un teléfono nuevo gastaría la del mes antes de restaurar.
- **Dos copias:** dentro de la app, solo datos y sin contraseña; y en `respaldos`, con los libros y la contraseña que haya. Cada una recuerda su mes: si la carpeta falla, solo se repite esa parte. Si el usuario borra la de la carpeta, no vuelve ese mes.
- **Nombre:** «Atril auto 2026-12-24 22.24.zip». Es lo que las distingue de las manuales, que nunca se borran solas. Una versión anterior no las enseña en la lista, pero las abre con «Elegir un archivo».
- **Los libros, solo en la última (L-9):** la anterior se rehace sin ellos, con su misma contraseña, y se comprueba antes de borrar la grande. Android le añade «(1)» al nombre. Si la nueva no lleva libros, la anterior conserva los suyos. Si se cambió la contraseña, la anterior no se puede rehacer y se queda con sus libros hasta que le toque borrarse. Mientras se hace la nueva, hace falta espacio para las dos.
- **Tras un fallo** se vuelve a intentar al día siguiente, o al cerrar y abrir Atril.
- **Restaurar:** salen en su apartado. De las que están en los dos sitios se enseña una sola: la que lleve libros o, si no, la de dentro, que no pide contraseña. Restaurar una de dentro no la guarda otra vez en `respaldos`.
- **Informe** (`BackupLog`): las 200 últimas anotaciones, en un archivo de la app, fuera de la base de datos y de las copias. Filtros: con problemas, creadas, restauradas, traídas, compartidas y eliminadas. La validación (RF-BCK-012) no tiene filtro propio: va con lo que se creó o se intentó abrir. «Compartidas» dice que se abrió el menú de Compartir; Android no cuenta si se llegó a enviar.
- **Contraseña:** un botón enseña u oculta la de arriba al ponerla o cambiarla (usuario, 2026-12-24).
- Sin bibliotecas, permisos ni cambios en la base de datos.

**Verificación:** 127 pruebas unitarias y 97 instrumentadas (4 nuevas); lint sin errores. APK firmado, en el emulador (API 37): actualizar desde la 0.3.37, cuatro meses seguidos cambiando la fecha, con libros y contraseña, y letra al 200 %. Con 300 libros y 1 GB: cerrada a la mitad, borró lo que quedó, la repitió en 1 minuto y Atril se podía usar mientras. **Sin probar:** tarjeta SD, Android 10 a 16, falta de espacio real (solo simulada) y un teléfono real.

## Cuánto ocupan

Medido en el emulador con textos inventados y el código real, sin letras ni portadas:

| Uso | Datos | Copia |
|---|---|---|
| Medio | 50 libros, 300 notas, 800 resaltados, 1500 sesiones | 0,65 MB |
| Muy intenso | 300 libros, 2000 notas, 5000 resaltados, 10 000 sesiones | 4,3 MB |

Se suma cada letra importada, de 0,1 a 0,8 MB ya comprimida (seis letras de Windows), y cada portada de colección, que apenas se comprime. Las manuales no tienen límite: por eso la pantalla enseña cuánto ocupan todas.

**Se mantiene una copia completa por archivo.** Guardar solo los cambios ahorraría pocos MB y una copia dañada estropearía las siguientes. **Propuesta, solo si algún día pesan de más:** guardar las letras una sola vez en la carpeta; a cambio, un archivo suelto ya no bastaría para restaurarlo todo.

## Plan: copias con los libros (0.3.36)

**Aprobado (usuario, 2026-12-24),** con un cambio: si el interruptor está encendido, las automáticas también llevan los libros (L-3), así que se recuerda (L-1). Cambia «solo datos» (`03`, §1.1). Va después de mover y de eliminar varios, porque entonces los libros ya estarán juntos en `libros`, y antes de la contraseña, para que esta sirva también para las copias con libros. De ese cambio nacen L-9, aprobada, y L-10, para la etapa 6.

### Decisiones

| # | Tema | Decisión |
|---|---|---|
| L-1 | **Dónde se elige** | Un interruptor, «Incluir los libros», encima de «Crear copia ahora», con el número y el tamaño: «42 libros, 312 MB más». Al principio está apagado; después se queda como lo dejes. Cuando existan las automáticas sube al principio de la pantalla, porque vale para las dos. |
| L-2 | **Qué libros entran** | Todos los de la biblioteca que tengan su archivo, también los de fuera de `libros`. De los que no lo tienen van sus datos, como hoy, y al terminar se dice cuántos fueron sin archivo. |
| L-3 | **Automáticas** | **Cambiado por el usuario:** también llevan los libros si el interruptor está encendido. |
| L-4 | **Al restaurar** | Los EPUB que falten se guardan en `libros`, uno a uno y con avance. Los que ya tienen su archivo no se tocan. Los eliminados aquí solo vuelven con el interruptor de C-1. |
| L-5 | **Sin espacio, o «Cancelar» a la mitad** | Al crear, no queda ninguna copia a medias. Al restaurar, tus datos ya están y los libros guardados se quedan; el resto sale como «Falta el archivo», y restaurar otra vez sigue con los que faltan. |
| L-6 | **Deshacer** | Los libros que trajo la copia se quedan, sin progreso, igual que hoy los importados después. Borrar archivos al deshacer es más peligroso que dejar alguno de más. |
| L-7 | **Restaurar una de otro sitio** | No se guarda además en `respaldos` (excepción a K-4): ocuparía otra vez lo mismo que los libros que acaba de traer. |
| L-8 | **En la lista** | «Con 42 libros · 312 MB», para distinguirlas y saber cuál borrar. |
| L-9 | **Cuánto guardan las automáticas** (aprobado por el usuario, 2026-12-24) | Los libros van solo en la más reciente. Se conservan cuatro, dentro de Atril y en `respaldos` (C-7): con 312 MB de libros en todas serían unos 2,5 GB. Las de dentro de Atril llevan solo los datos; en `respaldos`, los libros van solo en la más reciente. Cuando la nueva está comprobada, la anterior se queda con sus datos. Total: 312 MB. A cambio, un libro que eliminaste hace más de un mes ya no está en ninguna automática. |
| L-10 | **Si una automática no puede llevarlos** (propuesto el 2026-12-24; aplicado en la 0.3.38 porque el usuario pidió seguir con las automáticas, sin responder a la pregunta) | Sin espacio, o con «Guardarlas también en la carpeta» apagado, se hace solo con los datos y el informe lo dice. Nunca se queda el mes sin copia por culpa de los libros. |

### Cómo se hará

- **El mismo ZIP,** con los EPUB al final, en `books/`, sin comprimir: ya lo están. Cada uno se llama como su huella, que Atril ya guarda, así que no hay que leerlos dos veces para el manifiesto. El manifiesto lleva también su nombre de archivo y su tamaño.
- **Se escribe directamente en `respaldos`,** con el nombre provisional de hoy, y se comprueba leyéndola entera antes de darle el suyo. Hoy la copia se prepara primero dentro de la app: con libros haría falta el doble de espacio libre.
- **La vista previa lee solo el principio,** hasta el primer libro. Hoy se trae la copia entera: con cientos de megas tardaría y ocuparía otro tanto.
- **Los datos primero y los libros después.** Los datos se combinan en una sola transacción, como hoy; cada libro se vincula en cuanto está escrito y comprobado.
- **El límite de 512 MB** sigue para los datos. Cada libro se corta si pasa del tamaño que dice el manifiesto, y nunca se confía en un nombre que venga de la copia.
- **Versiones anteriores:** las copias con libros llevan otro número de formato, así que una versión anterior a la 0.3.36 pide actualizar en vez de fallar. Las copias sin libros no cambian y siguen valiendo.
- **Automáticas:** se hacen mientras usas Atril, sin parar la lectura. Si se cierra a la mitad, no queda nada a medias y se repite al abrirlo otra vez.
- Sin bibliotecas, permisos ni cambios en la base de datos.

### Lo que había que comprobar (respuestas abajo)

- Tiempo y espacio reales con una biblioteca grande, por ejemplo 300 libros y 1 GB.
- Una tarjeta SD con formato FAT32 no admite archivos de más de 4 GB: hay que avisar antes de empezar.
- «Compartir» copia hoy el archivo dentro de la app antes de enviarlo. Con libros, ver si se puede compartir desde `respaldos` sin duplicarlo; muchas apps de mensajería y correo no aceptan archivos tan grandes.
- Saber el espacio libre de la carpeta elegida antes de empezar, también en una tarjeta SD.

### Orden

1. Crear la copia con libros y comprobarla. 2. Restaurarla en un Atril vacío y en uno con datos. 3. Cortes: sin espacio, cancelar, cerrar la app a la mitad, archivo dañado o manipulado. Los tres pasos van en un solo APK: una copia que no se puede restaurar no sirve.

**Mientras tanto:** crear una copia y pasar la carpeta `metanoia-atril` entera a la computadora se lleva también los libros que estén en `libros`. En el otro teléfono: «Ya la tengo», restaurar, y se vinculan solos.

**Maqueta:** `diseno/atril-aves.html`, «Copia con los libros», «Creando una copia con libros» y «Restaurar una copia con libros».

### Resultado (0.3.36, 2026-12-24)

- **Crear:** `BackupArchive.write` pone los libros al final; `BackupStore.save` escribe directamente en `respaldos`, relee la copia entera y solo entonces le da su nombre. Un libro que no se puede leer, o que ya no es el que se importó, va solo con sus datos.
- **Restaurar:** `BackupRestore` lee la copia donde está. Primero combina los datos, después vincula los EPUB que ya estén en la carpeta y al final guarda los que faltan, uno a uno y comprobados por su huella.
- **300 libros y 1 GB, en el emulador:** unos 35 s en crearla y comprobarla. Al restaurar, unos 22 s para 177 libros. No hace falta espacio de más. En un teléfono puede tardar más.
- **Espacio y 4 GB:** se mira el espacio libre antes de escribir los libros. Si suman más de 4 GB, avisa y no empieza: el límite vale para cualquier carpeta, no solo FAT32.
- **Compartir:** una copia con libros se comparte desde `respaldos`, sin duplicarla. Las demás, como antes.
- **App cerrada a la mitad:** lo que quede de la copia se borra al volver a abrir la pantalla de copias.
- **Límite conocido:** la copia se lee seguida; si está dañada a la mitad, los libros de después no se recuperan. Los datos van al principio.

**Verificación:** 126 pruebas unitarias y 88 instrumentadas (4 nuevas); lint sin errores. APK firmado, en el emulador (API 37): actualizar desde la 0.3.35, crear, cancelar y cerrar la app a la mitad, restaurar en un Atril vacío, cancelar, continuar, abrir un libro restaurado, una copia sin libros y letra al 200 %. El ZIP se comprobó también en la computadora. **Sin probar:** tarjeta SD, Android 10 a 16, enviar una copia grande a otra app y el aviso de 4 GB.
