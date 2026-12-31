# Fase 9: estadísticas y metas

Base: requisito nuevo aprobado (`08`, M-15, M-16 y M-18) y el registro de sesiones, que ya funciona (`09`). Maqueta: `diseno/atril-aves.html`, sección «Metas y estadísticas».
**Estado:** pantallas y decisiones ES-1 a ES-10 **aprobadas (usuario, 2026-12-29)**. Etapa 1 hecha en la 0.3.62 y probada en el teléfono; etapa 2, en la 0.3.64, también probada. Metas por mes (ES-11 a ES-18), pedidas después: hechas en la 0.3.65 y probadas; el ritmo de lectura (ES-16) y las metas pasadas (ES-18), hechas en la 0.3.66 y probadas (348 a 354; la 355 y la 356 esperan al 1 de enero). Etapa 3, hecha en la 0.3.71 y probada en el teléfono.

## Ya decidido

| Tema | Decisión | Dónde |
|---|---|---|
| Entrada | Una gráfica arriba en la Biblioteca, junto a buscar, filtrar y vista | `08`, M-15 |
| Leído y escuchado | El resumen los enseña siempre por separado | `08`, M-16 |
| Voz en las metas | «Sumar la voz al tiempo leído», apagado al principio. El ajuste ya existe | `08`, M-16 y M-31 |
| Metas | Libros terminados o tiempo, por mes o por año, con una barra de avance | Maqueta |
| Tono | Sin rachas, avisos ni notificaciones | Maqueta |
| Relecturas | Cuentan como otro libro terminado; la Biblioteca dice «Releyendo, 2.ª lectura» | `09` y maqueta |
| Medianoche | Una sesión pertenece entera al día en que empezó | `09` |
| Libro eliminado | Su tiempo y sus lecturas terminadas siguen contando | `09` |

## Lo que encontré al preparar el plan

- **No se empieza de cero.** Atril guarda el tiempo, las páginas y los libros terminados desde el 17 de diciembre de 2026, y van en las copias de seguridad. El resumen saldrá con esos datos.
- **Un libro marcado como terminado por error cuenta para siempre.** Solo se puede deshacer en los segundos que dura el aviso; después, «Empezar a leer de nuevo» le quita la marca, pero no la lectura anotada. Tampoco se distinguen los que leíste hace años y marcas hoy: contarían como terminados este mes. Hasta ahora daba igual, porque no se enseñaba. Lo resuelve ES-5.
- **La maqueta no cuadraba:** el año dibujaba dos libros en diciembre y la meta decía «1 de 2». Corregido.
- **Faltaban por dibujar** el resumen del mes, cómo ver otros meses, y cómo cambiar o quitar una meta.

## Decisiones aprobadas (2026-12-29)

| # | Tema | Decisión | Alternativa descartada |
|---|---|---|---|
| ES-1 | **Qué abre primero** | El mes en curso. Las flechas van a meses o años anteriores, hasta el primero con datos. | Solo el mes y el año en curso: lo anterior no se podría ver. |
| ES-2 | **Gráfica del mes** | Tiempo por día, con lo leído y lo escuchado en dos tonos. La del año sigue como estaba: libros terminados por mes, ahora con los doce. | El mes sin gráfica, solo las cifras. |
| ES-3 | **Páginas** | Solo las leídas; las que pasa la voz no suman. | Sumarlas cuando «Sumar la voz» está encendido, como en el pie. |
| ES-4 | **Qué es un libro terminado** | Cada vez que se marca, a mano o al llegar al final, en la fecha en que se marcó. | — |
| ES-5 | **Lista de libros terminados** | Al tocar la cifra, cuáles son y cuándo. La ✕ quita uno de la cuenta, con Deshacer; en la Biblioteca sigue terminado. **No estaba pedida:** sin ella no hay forma de corregir la cuenta. | No hacerla y aceptar la cuenta como esté. |
| ES-6 | **Cuántas metas** | Una de cada: libros al mes, libros al año, tiempo al mes y tiempo al año. Se repiten solas y empiezan de cero cada mes o cada año. | Metas distintas para cada mes concreto. |
| ES-7 | **Poner el número** | Con − y +, o tocándolo para escribirlo; de 1 a 999 libros u horas. Se puede poner una meta sin haber leído nada. | Solo − y +: para 120 horas habría que tocar mucho. |
| ES-8 | **Meta cumplida y quitar una** | La barra se llena y pone «Cumplida»; si te pasas, «13 de 12». «Quitar meta» no pregunta y tiene Deshacer. | Preguntar antes de quitar. |
| ES-9 | **Dónde sale la relectura** | En la lista de la Biblioteca y en las opciones del libro. En la cuadrícula no cabe: sigue solo el porcentaje. | También en la cuadrícula, con letra muy pequeña. |
| ES-10 | **Copias de seguridad** | Las metas van con los ajustes: vuelven si al restaurar está encendido el interruptor de ajustes. Una lectura quitada de la cuenta no vuelve al combinar una copia. | Combinarlas siempre, como los colores propios. |

## Cómo se hará

- **Resumen:** se calcula al abrirlo, con las tablas que ya existen (`reading_sessions` y `finished_readings`). El mes y el día son los del teléfono.
- **Metas:** cuatro números en los ajustes que ya se guardan (DataStore). Sin tabla nueva.
- **Quitar una lectura de la cuenta:** borra su fila de `finished_readings` y deja una marca de borrado, como las notas (`12`, C-1). Las tablas no cambian, pero la base sube a la versión 22: así un Atril anterior avisa de que la copia es más nueva, en vez de darla por dañada.
- **Gráficas:** dibujadas con Compose, sin biblioteca nueva. TalkBack leerá las cifras, no solo «gráfica».
- **Sin** permisos, dependencias ni Internet.

**Riesgo:** con la gráfica, la cabecera de la Biblioteca lleva cuatro iconos. En pantallas de 320 dp el título podría cortarse; si pasa, se encoge la letra del título.

## Etapas

Cada una termina con un APK y tus pruebas en el teléfono.

| Etapa | Contenido |
|---|---|
| 1 | **Estadísticas** (ES-1 a ES-5): la gráfica en la Biblioteca, mes, año y libros terminados. **Hecha en la 0.3.62;** pruebas 319 a 326 pasadas en el teléfono (usuario, 2026-12-30). |
| 2 | **Metas y relectura** (ES-6 a ES-10). **Hecha en la 0.3.64;** pruebas 330 a 338 pasadas en el teléfono (usuario, 2026-12-30). |
| 3 | **Cierre:** TalkBack, letra grande y pantallas estrechas en lo nuevo, commit y, si lo apruebas, subirlo. **Hecha en la 0.3.71;** pruebas 385 a 389 pasadas (usuario, 2026-12-31). |

## Etapa 1: estadísticas (0.3.62, 2026-12-29)

**Cómo se comporta, además de ES-1 a ES-5:**
- La gráfica de la Biblioteca sale siempre, también con la biblioteca vacía: lo leído sigue contando aunque se eliminen los libros.
- Al pasar de un año a «Mes» se queda en ese año. Las flechas se apagan en el primer periodo con datos y en el actual.
- Menos de un minuto cuenta como 0 min en las cifras; la suma se hace antes de redondear.
- «2.ª lectura» cuenta solo las lecturas anotadas: al quitar una, las siguientes bajan un número.
- Quitar una lectura de la cuenta no cambia el libro. Si se sale de la lista con el aviso en pantalla, ya no se puede deshacer.
- Las fechas salen como en Mis notas («Hoy», «Ayer», «1 oct»).

**Detalles míos, que la maqueta no tenía:** «Máximo: 1 h 09» junto al título de la gráfica del mes, porque sin él las barras no dicen cuánto es, y las cifras en una columna con letra muy grande en una pantalla estrecha, para no partir palabras.

**Cuatro iconos en la cabecera:** «Biblioteca» cabe a su tamaño en un teléfono normal. En 320 dp, o con letra grande, encoge en vez de cortarse; vale para todas las cabeceras.

**TalkBack:** la gráfica es una sola parada que dice los días con lectura («Día 2: 20 min leídos, 23 min escuchados»). Al cambiar de mes dice el nuevo.

**Límite:** un libro terminado antes del 17 de diciembre de 2026 y desmarcado antes de esa fecha no está en el historial (`09`).

## Etapa 2: metas y relectura (0.3.64, 2026-12-30)

**Cómo se comporta, además de ES-6 a ES-10:**
- «Metas» sale en el resumen, también al ver un mes o un año pasado, y siempre habla de los que están en curso.
- Una meta nueva empieza por la primera que falta, con el número de la maqueta: 2 libros al mes, 12 al año, 10 horas al mes o 120 al año.
- Una meta de tiempo se cumple con las horas completas: «9 h 59 de 10 h» todavía no.
- «Releyendo» cuenta las lecturas anotadas: si se quita una de la cuenta (ES-5), el libro vuelve a enseñar solo el porcentaje. Un libro terminado sigue diciendo «Terminado».
- Al restaurar con los ajustes, las metas de la copia sustituyen a las de aquí; una que solo está aquí se queda.

**Detalles míos, que la maqueta no tenía:** sin ninguna meta, la pantalla se abre ya con la hoja y, si se cierra, enseña el colibrí con «Todavía no tienes metas». Con metas pero sin nada leído, el botón de Estadísticas dice «Metas». La nota sobre la voz sale solo si hay una meta de tiempo, y cambia si el ajuste está encendido.

**Corregido de paso:** con la letra de Android grande, «Mes» y «Año» de Estadísticas encogían aunque cupieran. No quedó bien del todo hasta la 0.3.65.

**Cómo está hecho:** `data/settings/GoalSettings.kt` guarda los cuatro números; `ReadingStats.progress` calcula lo que va de cada una. Las lecturas de cada libro salen de `finished_readings`. La base de datos no cambia.

## Metas por mes (pedido por el usuario, 2026-12-30)

**Confirmado:** además de − y +, botones de −10 y +10; elegir los meses y poner a cada uno una meta distinta. Cambia ES-6: la meta del mes deja de repetirse sola.

**Aprobado (usuario, 2026-12-30).** En dos versiones: **0.3.65**, metas (ES-11 a ES-15 y ES-17), hecha y probada en el teléfono (339 a 347); **0.3.66**, ritmo de lectura (ES-16) y metas pasadas (ES-18), hecha (maqueta: «Tu ritmo en el resumen», «Tu ritmo», «Metas pasadas en el resumen», «Metas pasadas» y «Un mes de Metas pasadas»).

| # | Tema | Decisión | Alternativa descartada |
|---|---|---|---|
| ES-11 | **Mes sin meta** | Se queda sin meta hasta que le pongas una. | Repetir la del mes anterior. |
| ES-12 | **Qué meses** | Uno o varios a la vez, con «Todo el año»; el mes en curso y los siguientes. Los pasados no se tocan. | Uno por uno. |
| ES-13 | **La meta mensual que ya tienes** | Al actualizar, se queda solo en el mes en curso. | Copiarla a todos los meses del año. |
| ES-14 | **Metas del año** | Siguen igual: una de libros y una de tiempo, que se repiten cada año. | Una distinta para cada año. |
| ES-15 | **Dónde se ven** | Debajo de las estadísticas, dentro de la misma pantalla. La pantalla «Metas» queda solo para los próximos meses. | Como en la 0.3.64: una fila que abre la pantalla «Metas». |
| ES-16 | **Ritmo de lectura** | Minutos por página y palabras por minuto, solo de lo leído, en el resumen y en la pantalla «Tu ritmo». | Solo minutos por página, o letras por minuto. |
| ES-17 | **Sin metas todavía** | Pedido por el usuario: en el sitio de las metas sale el dibujo del colibrí. | Solo un texto. |
| ES-18 | **Metas pasadas** | Pedido por el usuario: una fila «Metas pasadas» debajo de «Próximos meses», solo si hay algún mes o año terminado con metas. La lista va por años, lo más nuevo arriba, y no se edita. Tocar un mes o un año abre sus estadísticas completas, con su gráfica y sus metas. | Verlas solo con las flechas, mes a mes. |

**Sobre ES-18.** En la lista, cada mes dice «3 de 2 libros · Cumplida» o «7 h de 10 h»; las no cumplidas llevan solo la cifra. La meta de un año terminado sale como «Todo el año», antes de sus meses, y los meses sin metas no salen. Propuesta: Volver, desde un mes, regresa a la lista. No hay datos nuevos que guardar.

**Sobre ES-16.** Los minutos por página salen de lo ya guardado (`duration_ms` y `pages`) y no cambian con el tamaño de la letra. Las palabras no se guardan: habría que contar las del texto de cada libro, en el teléfono, y calcular su media por página. La página de Readium no trae las mismas palabras en todos los libros: en 40 novelas del usuario, la media por libro va de unas 146 a 441 (estimado con el tamaño comprimido del texto). Por eso las palabras por minuto comparan mejor. De un libro eliminado solo habría minutos por página.

Los límites no cambian: de 1 a 999. −10 y +10 se detienen en 1 y en 999.

**También en la 0.3.66 (aprobado por el usuario, 2026-12-30):** al restaurar una copia, el texto del interruptor de ajustes dice «Tema, letra, voces, márgenes y metas de la copia». Las metas solo vuelven con él encendido (ES-10).

**Cómo se comporta la 0.3.65, además de lo anterior:**
- La hoja enseña un año cada vez. Al pasar a otro se quitan las marcas, para no guardar en meses que no están a la vista.
- Con un solo mes marcado sale su número. Al marcar más, o si ya lo cambiaste, se queda el que hay. Antes de guardar dice qué meses se cambiarán.
- La meta del año vale desde el año en que se pone. Cambiarla o quitarla no altera lo que se ve en los años pasados.
- Un mes o un año pasado sin metas no enseña nada; el colibrí sale solo en los que están en curso.
- Una copia de la 0.3.64 trae la meta mensual sin decir de qué mes: al restaurarla con los ajustes se queda en el mes en curso, igual que al actualizar.

**Detalles míos, que la maqueta no tenía:** «Próximos meses» sale solo si hay alguna meta puesta para después. Desde esa pantalla, «+ Meta» empieza por el mes siguiente. Al tocar una meta, la hoja deja pasar de libros a tiempo, para poner la que falte en ese mes.

**Cómo está hecho:** cada meta va en su clave de los ajustes (`goal_books_month_2027-01`, `goal_time_year_2027`); un 0 en un año dice que desde ahí ya no hay. `OldGoalsMigration` pasa las claves antiguas al abrir la app, y `BackupArchive.settings`, al leer una copia. La base de datos no cambia.

### Ritmo de lectura y metas pasadas (0.3.66, 2026-12-30)

**Cómo se comporta, además de ES-16 y ES-18:**
- El ritmo es el tiempo leído dividido entre las páginas avanzadas. Las palabras por minuto usan la media de palabras por página de cada libro.
- La primera vez, la cifra de palabras dice «…» mientras se cuentan los libros leídos: de 0,3 a 4 segundos por novela en el emulador. Después sale enseguida.
- Un libro eliminado sigue en «Tu ritmo». Conserva las palabras por minuto si se contaron antes de eliminarlo; si no, solo los minutos por página.
- «Tu ritmo» enseña los seis meses que acaban en el que se estaba viendo o, desde «Año», los doce. La lista de libros es la de ese mes o año.
- Sin lectura en ese periodo, las dos cifras dicen «—» y no se pueden tocar.
- «Metas pasadas» sale solo en el mes y el año en curso. Las flechas llegan hasta el primer mes con metas, aunque sea anterior a la primera lectura.

**Confirmado (usuario, 2026-12-30):** no cuentan para el ritmo las sesiones de menos de 10 segundos por página (más de 1500 palabras por minuto): hojear un libro para buscar un sitio daba cifras absurdas. Sí siguen en el tiempo y las páginas leídas. Si en la misma sesión se lee y se hojea, cuenta entera.

**Cómo está hecho:** `data/reading/WordCounter.kt` abre el EPUB, cuenta las palabras con `BreakIterator` y guarda solo la media en un archivo privado (`no_backup/words-per-page`: huella del libro y número). No va en las copias, porque se puede volver a contar. `ReadingStats.pace` hace la media y `Goals.past` ordena las metas pasadas. Ni la base de datos ni las dependencias cambian. Contrastado con otra cuenta en 10 novelas: difiere menos del 0,2 %.

## Etapa 3: cierre (0.3.71, 2026-12-31)

Se recorrió en el emulador de Android 17 todo lo nuevo de la fase: con TalkBack y con la letra de Android al doble en una pantalla de 320 dp. Con letra y pantalla normales no cambia nada a la vista, salvo que «Todo el año» queda siempre a la derecha.

**Corregido con TalkBack:**
- **Tiempos con palabras.** Las voces no leen «2 h 50» ni «1:43» como tiempos. Ahora se oye «2 horas y 50 minutos» y «1 minuto y 43 segundos por página», también en las metas, las gráficas y el cronómetro del lector. Las palabras las pone Android (`ui/SpokenTime.kt`).
- **«Todo el año» no decía nada** al marcar o quitar los meses. Ahora se oye la frase de debajo («Se pondrá en…» o «Elige al menos un mes.»).
- **Elegir un renglón o una frase** (marcador en continuo, marca de lectura y «Elegir frase»): el cartel no se anunciaba, y el siguiente deslizamiento iba al principio del capítulo. Ahora se oye y se sigue por la página. Como TalkBack activa párrafos enteros, cuenta su principio o, si ya quedó arriba, lo primero que se ve.
- **Portadas** en «Libros terminados» y «Tu ritmo»: repetían el título, y en la primera eran una parada más.

**Corregido con letra grande:**
- El cartel de elegir y los avisos con botón partían las palabras y podían tapar la pantalla entera. El botón baja a otra línea (`AtrilSnackbarHost` para los avisos de Material, en toda la app).
- En Estadísticas y en la hoja de metas se partían o se tocaban el mes, los títulos, la leyenda, «ya tiene meta» y los números de «Tu ritmo».
- El pie del lector dejaba «Pág.» sin el número.

**Comprobado:** 179 pruebas unitarias y 126 de Android (1 nueva), sin fallos; lint, 0 errores. Actualizar desde la 0.3.70 conserva el libro, el avance, la lectura, la meta y el marcador (con los APK de desarrollo; el firmado se probó en limpio y lleva el mismo certificado). Con TalkBack: Estadísticas (mes y año), la hoja, «Próximos meses», «Metas pasadas», «Libros terminados», «Tu ritmo», el marcador en continuo y la marca de lectura. Con la letra al doble, además, la lista de la Biblioteca y «Contacto».

**Sin comprobar:** tableta, Android 10 y, con TalkBack, «Elegir frase», que usa el mismo código que la marca.

## Fuera de esta fase

- Estadísticas de cada libro, exportar o compartir el resumen, y cambiar la fecha de una lectura terminada: no están pedidos.
- Rachas, avisos y notificaciones: descartados en la maqueta.
