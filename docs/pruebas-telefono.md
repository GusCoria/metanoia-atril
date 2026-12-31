# Pruebas en el teléfono (APK 0.2.0, 2026-12-18)

Este documento junta lo que ya se comprobó sin tu teléfono y lo que solo puedes comprobar tú. Sustituye las listas de `07 §9` y `10, «Prueba en el teléfono»`, que se quedan como historial.

## Ya comprobado (no hace falta repetirlo)

**Pruebas automáticas (2026-12-18):**
- 52 pruebas unitarias, 0 fallos: títulos y formato de las notas, exportar a Markdown, unir resaltados, temporizador de sueño, frases de la voz, minutos de lectura, ajustes del lector.
- 20 pruebas en el emulador (API 37), 0 fallos, con una base de datos en memoria: libros, notas, resaltados, sesiones de lectura y ajustes del lector.
- Lint: 0 errores (7 avisos menores).

**En el emulador, con tus libros (17/12):**
- Migración de la base de datos de las versiones 4 y 8 a la actual, sin perder datos.
- Crear, editar, eliminar y deshacer notas; papelera, etiquetas, búsqueda, vista por libro y selección múltiple.
- Resaltar, cambiar el color, unir resaltados seguidos y crear una nota desde un resaltado.
- Los cinco colores en un tema claro (Nogal) y en uno oscuro (Lacre noche).
- Girar la pantalla con paneles abiertos; restaurar después de que Android cierre la app.
- Voz: elegir frase, leer con resaltados, temporizador de sueño y lectura en segundo plano.

**Por ti (17/12):** botones de los auriculares; al desconectar los auriculares, la voz se pausa.

## Solo puedes comprobarlo tú (necesario)

Marca cada prueba y dime solo las que fallen.

1. [x] **Actualizar sin perder nada.** Instala la 0.2.0 encima de la que ya tienes, sin desinstalarla. Deben seguir ahí tus libros, la página donde ibas y tus ajustes. *(Es la más importante: si falla, se pueden perder datos.)*
2. [x] **Seleccionar con el dedo.** Mantén pulsada una palabra, amplía la selección con los tiradores y toca un color. El panel no debe tapar el texto seleccionado.
3. [x] **Tocar un resaltado.** Se abre su panel y no pasa de página.
4. [x] **Colores a la luz real.** Con tu tema de siempre, los cinco colores se distinguen de día y de noche.
5. [x] **Exportar.** En una nota: ⋮ → Exportar → elige una app (Archivos, Drive, un editor). El archivo .md se abre y se lee bien.
6. [x] **Notificación de la voz.** Con la voz leyendo, baja la barra y bloquea el teléfono: deben verse los botones anterior, pausa y siguiente, y deben funcionar.
7. [x] **Llamada.** Pídele a alguien que te llame mientras lee la voz: debe pausarse y no reanudarse sola al colgar. Un mensaje con sonido no la pausa.
8. [x] **Auriculares Bluetooth.** Si tienes: apágalos mientras lee la voz. Debe pausarse y no seguir por el altavoz.

## Opcional

- Si tu teléfono es Samsung: en Ajustes → Voz, elegir el motor de Samsung y que lea.
- Modo continuo en horizontal, con selección de texto.
- Con TalkBack activado: moverse por la biblioteca y las notas.

## Resultado (usuario, 2026-12-18)
Todo pasó salvo lo siguiente. Las soluciones se proponen en el chat del 2026-12-18 y, una vez aprobadas, se anotarán en el documento de cada módulo.
- **2, seleccionar:** a veces la pantalla parpadea al arrastrar los tiradores hacia abajo, y continuar la selección en la página siguiente falla.
- **3, colores:** la hoja de selección marca con un aro un color aunque el texto no esté resaltado.
- **5, exportar:** funciona, pero el archivo se llama con las primeras palabras de la cita. El usuario quiere poder poner un título al crear la nota.
- **Voz:** la predeterminada del sistema funciona. El usuario quiere voces de español de México o de Estados Unidos, no de España.
- **Horizontal:** el panel de ajustes es muy pequeño.
- **Continuo:** un toque accidental en un borde pasa de página. El usuario propone que en ese modo solo se cambie deslizando.

## Después de las correcciones S-1 a S-6 (pasaron, usuario, 2026-12-21)
1. Seleccionar arrastrando hacia abajo un buen trecho: la hoja no debe parpadear.
2. Resaltar hasta la última palabra de la página, deslizar a la siguiente: su primera palabra queda seleccionada; arrastrar y resaltar en el mismo color. Volver atrás: un solo resaltado continuo.
3. Seleccionar texto sin resaltar: ningún color con aro.
4. Crear nota con título y otra con «Omitir»; exportar y revisar el nombre del archivo.
5. Ajustes → Voz en un libro en español: solo México y Estados Unidos (si están instaladas).
6. En horizontal, el panel de ajustes a la derecha, de toda la altura.
7. Modo continuo: tocar los bordes no cambia de página; el toque central muestra los controles.
8. Borrar y rehacer los resaltados unidos antes de esta versión.
9. (APK 0.3.1, S-7) En un párrafo que empiece en la página anterior, mantener pulsada una palabra y arrastrar el tirador hacia abajo: la selección no salta hacia arriba ni parpadea la página.

## Cambios del APK 0.3.2 (pasaron, usuario, 2026-12-21)
El 9 y del 10 al 15 pasaron en el teléfono.
10. Seleccionar texto: desaparecen la cabecera, el pie y las barras del sistema, la hoja queda y el texto no se mueve (S-8).
11. Modo continuo: seleccionar y deslizar hacia abajo; el texto baja con la selección puesta. Tocar para quitarla: los controles no cambian (S-9).
12. Seleccionar una parte de una frase (o hasta la frase siguiente) → «Poner marca»: se subraya lo elegido hasta el final de la primera frase. Escuchar: la voz empieza al inicio de esa frase.
13. Escribir en una nota y pulsar la flecha con el teclado abierto: pregunta «¿Salir de la nota?». En una nota vacía, o sin teclado, sale directamente.
14. Con el teclado abierto (búsqueda o nota), abrir otra pantalla o cambiar de pestaña: el teclado se cierra.
15. Importar varios libros y cambiar a Notas mientras tanto: al volver, la importación terminó y salió su resumen.

## Cambios del APK 0.3.3 (pasaron, usuario, 2026-12-21)
Del 16 al 18 pasaron en el emulador y en el teléfono.
16. Importar varios libros nuevos: sin cuadro de resumen, solo el aviso «Se importaron los N libros.». Si uno ya estaba o falla, sale la lista como antes.
17. Importar tres libros o más y tocar «Cancelar» en la franja del pelícano: dice «Cancelando…», termina el libro en curso y avisa «Importación cancelada. Se importaron N libros.». Los demás no aparecen.
18. Importar un texto renombrado a `.epub`: dice «No es un archivo EPUB compatible», no «El EPUB está dañado». Un PDF no sirve para esta prueba: el selector no deja elegirlo.

## Cambios del APK 0.3.4 (pasaron, usuario, 2026-12-22)
Etapa 8 (`11`). Del 19 al 23 pasaron en el emulador y en el teléfono. **Instala encima de la 0.3.3 sin desinstalar:** la base de datos pasa a v15 y tus colecciones deben seguir igual.
19. Mantener pulsado un libro → «Seleccionar varios». Tocar otros dos: arriba «3 libros», y las portadas elegidas teñidas con una ✓. Atrás o la ✕ terminan.
20. Con varios elegidos, el corazón: «Se añadieron N libros a favoritos.». «Deshacer» los deja como estaban.
21. Con varios elegidos, el icono de colecciones: escribir una colección nueva, marcar otra y «Aceptar» → «Colecciones actualizadas.». Volver a elegirlos con uno de menos en una colección: su casilla sale con guion.
22. Colecciones: cuadrícula con la pila de portadas. En el ⋮ de una colección, «Elegir portada» → una foto de la galería, también una vertical hecha con la cámara: sale recortada y derecha. «Usar las portadas de sus libros» la quita.
23. Eliminar una colección con imagen y «Deshacer»: vuelve con su imagen.

## Cambios del APK 0.3.5 (pasaron, usuario, 2026-12-22)
Colecciones a juego, encuadre, colecciones en la barra y fijadas (`11`). Comprobados en el emulador; del 24 al 33 pasaron en el teléfono. **Instala encima de la 0.3.4 sin desinstalar:** la base de datos pasa a v16; tus colecciones siguen, pero sin fijar.
24. Colecciones: título grande con filete doble, y debajo de cada portada el nombre y «N libros», sin ⋮. Una colección vacía se ve como tela con su nombre.
25. Mantener pulsada una colección: hoja con «Fijar en la biblioteca», «Cambiar nombre», «Elegir portada», «Eliminar» y, si tiene imagen, «Usar las portadas de sus libros».
26. «Elegir portada» → una foto: se abre «Ajustar portada». Moverla con un dedo y **ampliarla con dos** (esto no se pudo probar en el emulador). «Usar»: la portada es justo lo que quedaba en el marco.
27. Durante el ajuste, girar el teléfono: la foto sigue en el mismo encuadre. «Cancelar» deja la portada anterior.
28. Cambiar a lista en la biblioteca: Colecciones también sale en lista, y al revés.
29. Fijar una colección vacía y abrirla desde su chip en la biblioteca: el botón dice «Seleccionar libros». Tocarlo, elegir dos libros y «Añadir»: avisa «Se añadieron 2 libros a la colección.», salen en ella y el botón vuelve a «Importar». La ✕ cierra sin añadir.
30. La barra inferior tiene Biblioteca, Colecciones, Notas y Ajustes. En la biblioteca solo están «Todos» y «Favoritos», sin el chip «Colecciones».
31. En Colecciones, mantener pulsada una → «Fijar en la biblioteca»: su chip sale en la biblioteca y filtra como antes. «Dejar de fijar» lo quita (si su filtro está puesto, el chip sigue hasta tocar «Todos»).
32. Tocar una colección: se abre con sus libros, en tu orden y vista. «Seleccionar libros» ofrece solo los que faltan. Atrás vuelve a Colecciones.
33. Dentro de una colección, mantener pulsado un libro: la hoja no tiene «Seleccionar varios» y sí «Quitar de esta colección». Quitarlo: desaparece de ella, pero sigue en la biblioteca.

## Cambios del APK 0.3.6 (pasaron, usuario, 2026-12-22)
El 34 y el 35 pasaron en el teléfono.
34. Cronómetro en el pie del lector: tiempo y páginas de esta sesión. Tocarlo lo pausa (se resalta) y otro toque lo reanuda. En pausa, ir a un capítulo desde el índice no lo reanuda; pasar de página sí.
35. Con la voz sonando, el tiempo no avanza. En modo sin distracciones, sale y se oculta con los controles.

## Cambios del APK 0.3.7 (pasaron, usuario, 2026-12-22)
Cronómetro y colecciones fijadas (`08`, M-20 a M-23). Sustituye al punto 35: ahora la voz tiene su propio cronómetro.
36. Ajustes › Lectura: «Al abrir un libro» en Manual. Al abrir uno, el pie dice «Empezar»; pasar de página no lo pone en marcha. Al tocarlo, cuenta.
37. Poner la voz: el pie cambia a unos audífonos con el tiempo escuchado. Al pausarla o detenerla vuelve el de lectura, donde estaba.
38. Con la voz sonando, tocar el tiempo: se pausa, y sigue en pausa aunque la voz pase de página. Otro toque lo reanuda.
39. «Al leer con voz» en Manual: al darle a escuchar, el pie dice «Empezar».
40. Leer o escuchar una hora seguida: «1 h» y después «1 h 01».
41. Colecciones: las fijadas llevan un alfiler, en cuadrícula sobre la portada y en lista a la derecha.

## Cambios del APK 0.3.8 (pasaron, usuario, 2026-12-22)
Del 42 al 47 pasaron. El usuario encontró voces repetidas y pidió separarlas por idioma en el lector (`08`, M-26 y M-27).
Voces fijadas (`08`, M-7 a M-10 y M-17).
42. Tras instalar encima: en el lector, «Aa» › Voz, la voz que ya usabas sale fijada y elegida. «Del sistema» va primero.
43. Ajustes › Voz: desplegar un idioma y tocar una voz: suena una frase y la fila se resalta. Otro toque la detiene. Probarla no la fija ni la elige.
44. Tocar el alfiler: la voz sale como opción en el lector, para libros de ese idioma. Quitárselo a la que está en uso vuelve a «Del sistema».
45. Mantener pulsada una voz: ponerle nombre. Sale con él en Ajustes y en el lector. Vacío, vuelve a su número.
46. Escuchando, cambiar de voz en el lector: la frase en curso se repite con la nueva.
47. Sin voces fijadas en el idioma del libro: «Fijar voces en Ajustes» abre Ajustes › Voz, y Atrás vuelve al libro.

## Cambios del APK 0.3.9 (pasaron, usuario, 2026-12-22)
Del 48 al 53 pasaron. En el 48 siguen saliendo las repetidas que el usuario había nombrado, como se esperaba (`08`, M-26).
Voces sin repetir, voces fijadas por idioma y panel «Aa» hasta arriba (`08`, M-26 a M-28).
48. Ajustes › Voz: desplegar un idioma y probar sus voces: ninguna suena igual que otra. Las que ya tenías fijadas o con nombre siguen ahí. Los números pueden haber cambiado.
49. «Mostrar todas las fijadas» empieza apagado: en el lector, «Aa» › Voz enseña solo las fijadas del idioma del libro, con el nombre del idioma encima.
50. Encenderlo: salen todas las fijadas, separadas por idioma y con el del libro primero.
51. Escuchando un libro en español, elegir una voz de otro idioma: repite la frase con ella y sigue leyendo.
52. Con esa voz elegida, apagar «Mostrar todas las fijadas»: el libro vuelve a «Del sistema».
53. «Aa»: arrastrar el asa hacia arriba: el panel llega hasta arriba. Hacia abajo vuelve a su altura; otra vez hacia abajo, se cierra. Probarlo en las cuatro pestañas.

## Cambios del APK 0.3.10 (pasaron, usuario, 2026-12-22)
Bordes que pasan de página (`08`, M-29).
54. «Aa» › Pantalla: «Bordes que pasan de página» empieza en 20 %. Al moverlo entre 10 y 30 %, la muestra cambia a la vez.
55. Con el 20 %: tocar el centro muestra los controles sin pasar de página; tocar un borde, también en el mismo filo de la pantalla, pasa.
56. Probar el 10 % y el 30 %, y quedarse con el más cómodo. Cerrar la app y volver: se conserva.
57. Modo continuo: el ajuste dice que solo cuenta en paginado, y tocar los bordes no cambia de página.

## Cambios del APK 0.3.11 (pasaron, usuario, 2026-12-22)
Letra (`08`, M-24). Hace falta algún archivo TTF u OTF en el teléfono.
58. Tras instalar encima: en el lector, «Aa» › Texto, salen «Del libro» y las cinco de siempre, cada una escrita con su letra. La que usabas sigue elegida.
59. Ajustes › Letra: fijar Newsreader y dejar de fijar otra: el lector cambia igual.
60. «Importar letra» con un TTF y con un OTF: se ve la muestra, se le pone nombre y queda fijada. Elegirla en el lector: el libro cambia, también la negrita y la cursiva.
61. Importar un archivo que no es una letra (una foto): avisa y no añade nada.
62. Mantener pulsada una de «Tus letras»: dejar de fijar, cambiar el nombre y eliminar. Si es la que estás usando, pide elegir otra.
63. Con un libro abierto, «Más letras en Ajustes», importar una y volver atrás: el libro sigue donde estaba y la letra nueva funciona.
64. Cerrar la app y volver a abrir: el libro sigue con tu letra.

## Fallos encontrados con la 0.3.11 (usuario, 2026-12-22)
- **F-1. Temporizador con la voz. Corregido en la 0.3.13 (opción A, `08`, M-30).** Escuchando con la voz, al poner el temporizador «se resetea».
  - En el código, poner el temporizador no toca el cronómetro (`TtsController.sleepTimer` y `SessionMeter` van aparte).
  - Al cumplirse sí cambia el pie: la voz se pausa y vuelve el tiempo de lectura (M-21). Si se reanuda a los diez minutos o más, el tiempo escuchado empieza de cero (`SessionMeter.start`).
  - Reproducido (2026-12-22) con 15 minutos reales. Al ponerlo no cambia nada, tampoco al girar, apagar la pantalla o salir de la app. Al cumplirse, el pie pasa de «16 min · 6 págs.» (audífonos) a «0 min · 0 págs.» (reloj): es M-21. Al reanudar enseguida vuelven los 16 min; tras más de diez minutos en pausa, el tiempo escuchado empieza de cero.
  - No se pierde nada: la sesión de 16 min 50 s y 6 páginas quedó guardada.
- **F-2. Girar la pantalla desde «Aa». Corregido en la 0.3.12.** En «Aa» › Pantalla, cambiar de vertical a horizontal lleva a la pestaña Texto; debe seguir en Pantalla. Causa, vista en el código: al girar, Android recrea la pantalla, y `ReaderSettingsPanel.kt` guarda la pestaña con `remember`, que no sobrevive a eso; el panel abierto sí se conserva (`rememberSaveable`).

## Cambios del APK 0.3.13 (pasaron, usuario, 2026-12-23)
Arreglos de F-2 (ya en la 0.3.12) y de F-1, y temporizador en el pie (`08`, M-30).
65. «Aa» › Pantalla: cambiar de vertical a horizontal y al revés: sigue en Pantalla. También al girar el teléfono con la orientación automática.
66. Cerrar «Aa» y volver a abrirlo: empieza en Texto, como siempre.
67. Sin voces fijadas en el idioma del libro: «Aa» › Voz, «Fijar voces en Ajustes» y volver atrás: el panel sigue en Voz.
68. Escuchar unos minutos y poner el temporizador en 15: el tiempo escuchado sigue igual y al lado sale «quedan 15 min», que va bajando.
69. Al cumplirse: la voz se pausa y el pie conserva el tiempo escuchado, en pausa. Al reanudar antes de diez minutos, sigue desde ahí.
70. Repetirlo y, al cumplirse, pasar de página: sale el tiempo de lectura.
71. «Al final del capítulo»: el pie dice «fin de cap.» y al terminar el capítulo pasa lo mismo que en el 69.
72. Pausar la voz a mano: sale el tiempo de lectura, como antes. Quitar el temporizador: desaparece del pie y vuelven las páginas.

## Cambios del APK 0.3.14 (pasaron, usuario, 2026-12-23)
Enlace a las voces y tiempo leído y escuchado, juntos (`08`, M-31 y M-32). Las pruebas 68 a 72 son con «Sumar la voz al tiempo leído» apagado.
73. «Aa» › Voz con voces fijadas en el idioma del libro: abajo dice «Más voces en Ajustes» y abre Ajustes › Voz. Al quitarlas, dice «Fijar voces en Ajustes».
74. Ajustes › Lectura: «Sumar la voz al tiempo leído» empieza apagado, y así el pie sigue como antes.
75. Encenderlo, abrir un libro, leer unos minutos y empezar la voz: el tiempo y las páginas siguen, sin volver a cero. Tampoco cambian al pausar o detener la voz.
76. Escuchar más de diez minutos con el temporizador: al cumplirse sigue el mismo tiempo, con lo que habías leído antes.
77. Tocar el tiempo mientras suena la voz: queda en pausa, también al parar la voz. Pasar de página lo reanuda.
78. Con «Al abrir un libro» en Manual: sale «Empezar». Escuchar y pausar la voz: se ve el tiempo escuchado, en pausa; al tocarlo, sigue contando.
79. Apagarlo otra vez y abrir el libro: vuelven los dos tiempos separados.

## Cambios del APK 0.3.15 (pasaron, usuario, 2026-12-23)
«Otro tiempo…» en el temporizador y el interruptor de «Poner marca» (`08`, M-33 y M-3). Sirve también para lo pendiente de antes: con 1 o 2 minutos, las pruebas 68 a 70 ya no necesitan 15.
80. Con la voz sonando, reloj › «Otro tiempo…»: sale 20 seleccionado. Escribir 2 y aceptar: el pie dice «quedan 2 min», y la voz se pausa a los dos minutos.
81. Volver a abrirlo: sale el 2. Con 0, 181 o vacío no deja aceptar. El usuario pide que además avise de que el tiempo no es válido (`08`, M-39).
82. Ajustes › «Poner la marca al seleccionar texto» empieza encendido. Al apagarlo, la selección ya no tiene «Poner marca»; la bandera de la barra sigue igual.

## Cambios del APK 0.3.16 (pasaron, usuario, 2026-12-23)
El temporizador se abre en una hoja como la de «Aa» (`08`, M-34). Incluye lo de la 0.3.15.
83. Con la voz sonando, tocar el reloj: sale la hoja «Pausar la lectura» y la voz sigue. Elegir 15 min la cierra; al volver a abrirla dice cuánto queda y ofrece «Quitar temporizador».
84. Se cierra tocando fuera, deslizando el asa hacia abajo o con atrás.

## Cambios del APK 0.3.17 (pasaron, usuario, 2026-12-23)
La marca se abre también en una hoja (`08`, M-35) y los temas de fondo negro se distinguen mejor (`08`, M-36). Incluye lo de la 0.3.15 y la 0.3.16.
85. Sin la voz, tocar la bandera: sale la hoja «Marca de lectura». «Poner la marca en una frase» pide tocar una, y la frase queda subrayada; «Ir a la marca» vuelve a ella desde otra página. En un libro sin marca solo sale «Poner la marca en una frase».
86. Con «Nocturno ámbar», también a oscuras y con poco brillo: se distinguen la barra de abajo, las hojas, los diálogos, las líneas y los botones sin elegir. Lo mismo con «Negro puro».

## Cambios del APK 0.3.18 (pasaron, usuario, 2026-12-23)
Texto secundario más claro en «Gris pizarra» (`08`, M-37). Incluye lo de la 0.3.15 a la 0.3.17.
87. Con «Gris pizarra», los textos pequeños (autor, detalles de Ajustes, opciones de una hoja o un diálogo) se leen bien.

## Cambios del APK 0.3.19 (pasaron, usuario, 2026-12-23)
Acento un poco más oscuro en «Sepia» (`08`, M-38). Incluye lo de la 0.3.15 a la 0.3.18.
88. Con «Sepia», los botones de los diálogos («Cancelar», «Aceptar», «Cerrar») se leen bien y el tema se ve como antes.

## Cambios del APK 0.3.20 (pasó, usuario, 2026-12-23)
Aviso de tiempo no válido en «Otro tiempo…» (`08`, M-39).
89. Con la voz sonando, reloj › «Otro tiempo…»: con 0 o 181, debajo sale en rojo «Tiempo no válido: escribe de 1 a 180 minutos» y no deja aceptar. Al borrar todo vuelve «De 1 a 180», sin aviso, y tampoco deja aceptar. Con 2, acepta. Si usas TalkBack, lee el aviso al escribir el 0.

## Cambios del APK 0.3.21 (pasaron, usuario, 2026-12-23)
Letra de la app (`08`, M-25).
90. Tras actualizar, la app se ve como antes. Ajustes › Letra: arriba sale «Letra de la app», con «De Atril».
91. Abrirla y elegir otra: cambia al momento en toda la app. Se mantiene al cerrar Atril y volver a abrirlo.
92. Con otra letra, abrir un libro: cambian las barras, el pie, el índice y las hojas, pero no el texto del libro. En «Aa» › Texto, la letra del libro sigue siendo la que tenías.
93. Con OpenDyslexic, la más ancha: los nombres de las pestañas de abajo, los botones y los ajustes se leen enteros.
94. Con otra letra, abrir una nota y escribir: el texto sale con esa letra; la negrita y la cursiva se distinguen.
95. Volver a «De Atril»: todo queda como al principio.

## Cambios del APK 0.3.22 (pasaron, usuario, 2026-12-23)
Copia de seguridad manual (`12`, etapa 1). Aún no se puede restaurar: llega en la etapa 3.
96. Ajustes › Copias de seguridad › «Crear copia ahora»: pide una carpeta (crea una, por ejemplo «Atril», dentro de Documentos) y, al aceptarla, sale «Copia creada y comprobada». La copia aparece en la lista con su fecha y lo que ocupa.
97. Volver a Ajustes: la fila dice «Última:» y la fecha de hoy. Cerrar Atril y abrirlo: la carpeta y la lista siguen ahí.
98. Con el gestor de archivos, abrir la carpeta: está el archivo «Atril», la fecha y «.zip». Dentro, `notas.md` tiene tus notas legibles; `fonts` y `collection-covers`, tus letras importadas y las portadas de tus colecciones.
99. Tocar la copia › «Compartir»: avisa de que quien la reciba podrá leer tus notas y sale el menú de Android. Enviarla a otro sitio tuyo y ver que llega.
100. Crear otra, tocar una de las dos › «Eliminar»: pide confirmación y desaparece de la lista y de la carpeta. Tus libros y notas siguen igual.
101. Borrar o cambiar de nombre la carpeta con el gestor de archivos y volver a entrar: avisa de que no se puede abrir y deja elegir otra.

## Cambios del APK 0.3.23 (pasaron, usuario, 2026-12-23)
Marcas de lo borrado (`12`, etapa 2). No cambia nada a la vista: se comprueba que actualizar no toca tus datos. Antes de instalarlo, crea una copia en Ajustes › Copias de seguridad.
102. Instalar encima de la 0.3.22 y abrir: están todos tus libros con su progreso, y tus notas, resaltados, etiquetas y colecciones.
103. Eliminar un resaltado y una colección de prueba, y pulsar «Deshacer» en cada una: vuelven como estaban.
104. Eliminar una nota de prueba, borrarla del todo en la papelera y cerrar Atril. Al abrirlo, no vuelve.
105. «Crear copia ahora»: sale «Copia creada y comprobada», como antes.

## Cambios del APK 0.3.24 (pasaron, usuario, 2026-12-23; dos fallos, corregidos en la 0.3.25)
Restaurar una copia (docs/12, etapa 3). Incluye la 0.3.23: las pruebas 102 a 105 valen con este APK. Antes de empezar, «Crear copia ahora» y compártela a un sitio seguro.
106. Crear una nota de prueba y un resaltado, y «Crear copia ahora». Después cambiar el texto de la nota, el color del resaltado y borrar una colección de prueba que ya estuviera en la copia.
107. Copias de seguridad › Restaurar una copia › la que acabas de crear: la vista previa dice cuántos libros, notas, resaltados, colecciones y letras tiene. «Recuperar también lo que borraste» y «Ajustes» salen apagados.
108. Pulsar «Restaurar» sin encender nada: pregunta por la nota y por el resaltado, con la versión más reciente ya marcada. Elegir la de la copia en uno. Al acabar sale «Copia restaurada»: están las versiones que elegiste, y la colección no volvió.
109. Restaurar la misma copia con «Recuperar también lo que borraste» encendido: la colección vuelve con sus libros. Si dejaste alguna versión de aquí, vuelve a preguntar por ella.
110. «Deshacer la última restauración»: avisa y, al aceptar, la colección desaparece otra vez. La opción de deshacer ya no sale.
111. Restaurar una copia › Elegir un archivo › uno cualquiera que no sea una copia: dice «Esta copia no sirve» y no cambia nada.
112. Si tienes otro teléfono, una tableta o un segundo usuario de Android: instalar ahí Atril, restaurar la copia y abrir la biblioteca. Los libros salen con su progreso y «No está el archivo» o «Falta el archivo». Importar uno: recupera su portada y se abre donde ibas. **No borres los datos de Atril en tu teléfono para probarlo:** los EPUB no van en la copia.

**Fallos que encontró el usuario (2026-12-23), reproducidos con pruebas y corregidos en la 0.3.25:**
- **Deshacer deja los favoritos y el progreso.** `booksAfterUndo` conservaba entera la ficha de un libro que no estaba antes de restaurar y se importó después, con el favorito, el progreso, la posición y el terminado que trajo la copia. Aparte, solo se deshace la última restauración: lo que trajo una anterior se queda, y no se avisaba.
- **Tras restaurar, vincular los libros tarda y parece trabado.** `BookFolder.refresh` leía todos los archivos de la carpeta y solo al final los vinculaba, abriendo cada EPUB otra vez para la portada, con la barra parada en el último número.

## Cambios del APK 0.3.25 (pasaron, usuario, 2026-12-24; un cambio pedido)
Arreglos de restaurar (`12`, «Arreglos de la 0.3.25»). Las pruebas 113 a 115 necesitan un Atril sin libros: otro teléfono, una tableta o un segundo usuario de Android. **No borres los datos de Atril en tu teléfono para hacerlas:** los EPUB no van en la copia.
113. Con Atril vacío, restaurar una copia con libros favoritos y con progreso. Después, en Ajustes › Ubicación de los libros, elegir la carpeta donde estén sus EPUB y volver a la biblioteca: la franja de arriba dice «Revisando tu carpeta: 3 de 40…» y debajo «Leyendo…» y «Vinculando «título»…». Los libros van recuperando su portada uno a uno, sin esperar al final, y la barra no se queda parada.
114. Al terminar sale «Se vincularon N libros con su progreso y sus notas». Abrir uno: sigue donde ibas. Si en la carpeta hay además libros que no estaban en la copia, sale la lista para añadirlos, con ese mismo aviso arriba.
115. «Deshacer la última restauración»: los libros que se vincularon siguen en la biblioteca, con su archivo y su portada, pero sin favorito, sin progreso y sin «Terminado».
116. En tu teléfono, restaurar una copia dos veces: en la segunda, la vista previa avisa de que solo se puede deshacer la última restauración. «Deshacer» también lo dice, y dice qué pasa con los libros importados. Al aceptar, se deshace solo la segunda.
117. Importar a mano dos o tres libros nuevos: debajo de «Importando 1 de 3…» sale «Leyendo» y el nombre del archivo. Al acabar, «Se importaron los 3 libros», como antes.
118. Con una carpeta de libros elegida, cambiar el nombre de un EPUB con el gestor de archivos y volver a Atril: sale «Se vinculó 1 libro con su progreso y sus notas» y el libro se abre donde ibas.

**Cambio pedido (usuario, 2026-12-24), hecho en la 0.3.26:** al importar y al vincular la carpeta, los textos «Leyendo…» y «Vinculando…» pasan tan rápido que no se pueden leer. Volver a como estaba antes: solo la barra y el número de libros. La velocidad y vincular uno a uno se quedan.

## Cambios del APK 0.3.26 (pasaron, usuario, 2026-12-24)
Textos de importar y falta de espacio (`12`, «Cambios de la 0.3.26»). No hace falta un Atril vacío ni llenar el teléfono: la falta de espacio ya se comprobó en el emulador.
119. Importar a mano dos o tres libros nuevos: la franja de arriba dice solo «Importando 1 de 3…», con la barra, sin «Leyendo…» debajo. Al acabar, «Se importaron los 3 libros».
120. Con una carpeta de libros elegida, cambiar el nombre de tres EPUB con el gestor de archivos y volver a Atril: si la franja llega a verse, dice solo «Revisando tu carpeta: 1 de 3…». Al acabar, «Se vincularon 3 libros con su progreso y sus notas», y se abren donde ibas y con su portada.

## Cambios del APK 0.3.27 (pasaron, usuario, 2026-12-24)
Mover un libro sin espacio (`11`, etapa 5b, «Falta de espacio»). Incluye la 0.3.26: las pruebas 119 y 120 valen con este APK. Sin espacio ya se comprobó en el emulador; aquí basta ver que mover sigue igual.
121. En un libro que ya tengas empezado: mantenerlo pulsado › «Cambiar la ubicación del archivo», moverlo a otro sitio (a la app, o a una carpeta) y después devolverlo. Las dos veces sale «Archivo movido.», y el libro se abre donde ibas.

## Cambios del APK 0.3.28 (122 a 129 pasaron, usuario, 2026-12-24; la 130, sin tarjeta SD en el teléfono, se probó en el emulador de Android 10, 2026-12-27)
La carpeta de Atril (`11`, última sección, etapa 1). Se instala encima de la 0.3.27, sin borrar nada. Los libros y las copias que ya tienes se quedan donde están: moverlos llega en la 0.3.34.
122. Abrir Atril: sale «Una carpeta para tus libros». «Crear carpeta» abre el selector de Android con el nombre `metanoia-atril` puesto. Pulsar «Guardar», «Usar esta carpeta» y «Permitir»: entra en la biblioteca, con todos tus libros. En el gestor de archivos están `metanoia-atril/libros` y `metanoia-atril/respaldos`.
123. Importar un libro nuevo: el EPUB aparece en `libros` y se abre bien. Abrir también uno de los que ya tenías.
124. Copiar un EPUB nuevo en `libros` con el gestor de archivos y volver a Atril: ofrece añadirlo.
125. Mantener pulsado un libro que ya tenías › «Cambiar la ubicación del archivo» › «Mover a libros»: sale «Archivo movido.» y se abre donde ibas.
126. Ajustes › Copias de seguridad › «Crear copia ahora»: el archivo está en `respaldos`. Tus copias anteriores ya no salen en la lista, pero siguen en su carpeta.
127. Restaurar una copia › «Elegir un archivo» › una de las anteriores. Con solo mirar la vista previa no se guarda nada; al pulsar «Restaurar» aparece también en `respaldos`.
128. Reiniciar el teléfono y abrir Atril: no vuelve a pedir la carpeta y los libros se abren.
129. Con el gestor de archivos, cambiar el nombre de `metanoia-atril` y abrir Atril de nuevo: sale «No encuentro tu carpeta». «Ahora no» deja entrar. Pulsar «Importar»: vuelve a pedirla. Devolverle el nombre, «Elegirla otra vez», y todo sigue como estaba.
130. Solo si tienes tarjeta SD: Ajustes › Carpeta de Atril › «Elegir otra…» y elegir una carpeta de la tarjeta: crea dentro `libros` y `respaldos`. Después volver a la de antes con «Elegir otra…».

**Pedido por el usuario al probar (2026-12-24): hecho en la 0.3.29 (`11`, «Etapa 2»):**
- **Menú de «Importar»** («Buscar libros nuevos» y «Elegir archivos…»): no se parece al resto de la app; que use el mismo estilo.
- **«Ya tienes un libro parecido»** sale una vez por cada libro. Que sea una sola lista para elegir (cambia D-3 de `11`, que preguntaba uno por uno).
- **Archivos movidos fuera de `libros` con el gestor:** el libro sigue en la biblioteca como si nada y al abrirlo sale «No encuentro este libro». El usuario pregunta cuál es la mejor forma de comprobar que los archivos estén. **Aprobado (usuario, 2026-12-24):** al revisar la carpeta, señalar esos libros con «Falta el archivo», como los que vienen de una copia.

## Cambios del APK 0.3.29 (131 y 133 a 138 pasaron, usuario, 2026-12-24; la 132, con un cambio pedido)
Hojas de opciones, libros parecidos y archivos que faltan (`11`, «Etapa 2»). Se instala encima de la 0.3.28, sin borrar nada.
131. Pulsar «Importar»: sale una hoja desde abajo, «Importar libros», con dos opciones con icono. Las dos hacen lo mismo que antes.
132. Mis notas › los tres puntos: hoja con «Recientes» y «Por libro» (la ✓ dice cuál está puesta), «Exportar estas notas» y «Papelera». Dentro de una nota › los tres puntos: «Cambiar libro o capítulo», «Quitar libro» y «Exportar», o «Asociar a un libro» si no tiene.
133. Importar a la vez dos o más EPUB que sean otra edición de libros que ya tienes (mismo título y autor): al final sale una sola lista, «Ya tienes libros parecidos», sin marcar. Marcar uno y «Añadir (1)»: solo se añade ese. Con un solo libro parecido sale el aviso de siempre.
134. Con el gestor de archivos, sacar de `libros` un EPUB que tengas empezado y volver a Atril: el libro sigue ahí, con «Falta el archivo» y su porcentaje.
135. Tocarlo: «No encuentro este libro». «Buscar el archivo» y elegir otro EPUB cualquiera: «No es el mismo archivo», y no cambia nada. «Elegir otro» y elegir el suyo: se abre donde ibas y ya no sale la marca.
136. Sacar otra vez un EPUB de `libros`, volver a Atril, y devolverlo con otro nombre: al volver a Atril sale «Se vinculó 1 libro con su progreso y sus notas» y la marca desaparece.
137. Cambiar el nombre de `metanoia-atril` y volver a Atril: ningún libro se marca. Tocar uno de `libros`: «No encuentro tu carpeta». Devolverle el nombre y volver a tocarlo: se abre.
138. Usar la biblioteca con normalidad unos minutos: abrir la app, volver de un libro, desplazarse. No debe notarse más lenta que la 0.3.28.

**Pedido por el usuario al probar la 132 (2026-12-24), hecho en la 0.3.30:** una nota creada desde un libro, con texto seleccionado o sin él, es solo de ese libro y capítulo. Cambia RF-NOT-006 (`10`, última sección).

## Cambios del APK 0.3.30 (pasaron, usuario, 2026-12-24)
Las notas creadas desde un libro son solo suyas (`10`, última sección). Se instala encima de la 0.3.29, sin borrar nada.
139. **Antes de instalar,** en la 0.3.29: abrir una nota con texto de un libro y pulsar «Cambiar libro o capítulo» para llevarla a otro. En otra, «Quitar libro». Crear una copia de seguridad. Instalar la 0.3.30: las dos han vuelto a su libro y capítulo, con la misma fecha, y también las que cambiaste antes.
140. En esas dos notas, «Ir a la página»: se abre su libro en la página de la cita.
141. En una nota creada desde un libro › los tres puntos: solo sale «Exportar». Lo mismo en una creada con «Nueva nota» en el lector, sin seleccionar texto; su «Ir a la página» abre el principio del capítulo.
142. En Mis notas › «Nota»: escribir algo, y en los tres puntos «Asociar a un libro», «Cambiar libro o capítulo» y «Quitar libro» funcionan como antes.
143. Restaurar la copia de la prueba 139: la vista previa no pregunta por esas dos notas y siguen en su libro. «Ir a la página» lleva al mismo sitio.
144. Eliminar de la biblioteca un libro que tenga notas: siguen en Mis notas con «Libro no disponible». Importarlo otra vez: pregunta si recuperarlas. Con «Recuperar», «Ir a la página» vuelve a funcionar.

## Cambios del APK 0.3.31 (pasaron, usuario, 2026-12-24; un cambio pedido)
Guardar una nota, notas pendientes y Ajustes ordenados (`10`, última sección; `08`, M-40). Se instala encima de la 0.3.29 o de la 0.3.30, sin borrar nada. Las pruebas 139 a 144 valen igual con esta: si aún no instalaste la 0.3.30, pasa directamente a la 0.3.31.
145. Mis notas › «Nota» y escribir algo: arriba sale «Guardar». Pulsarlo: se cierra el teclado, dice «Nota guardada» y vuelven los iconos. Atrás: sale sin preguntar.
146. Escribir algo y, sin pulsar «Guardar», salir con el botón o el gesto Atrás del teléfono: el primero cierra el teclado y el segundo pregunta «¿Guardar la nota y salir?». «Cancelar» te deja en la nota; «Guardar y salir» sale y la nota está en la lista con todo.
147. Lo mismo con la flecha de arriba, y con «Nueva nota» desde un libro.
148. Crear una nota y salir sin escribir nada: no pregunta y no queda ninguna nota vacía.
149. Escribir algo y, sin guardar, ir al inicio del teléfono y quitar Atril de las apps recientes. Al abrirlo, la nota tiene lo que escribiste.
150. Eliminar un libro con dos o más notas, importarlo otra vez y, en «Recuperar notas», desmarcar una: vuelve el resto. Mantener pulsado el libro › «Recuperar notas (1)»: sale solo la que faltaba, y al recuperarla desaparece esa opción.
151. Ajustes: ya no hay interruptores sueltos; hay un apartado «App». Dentro, «Sonidos al tocar» y «Poner la marca al seleccionar texto» están como los tenías y siguen funcionando.

**Pedido por el usuario al probar (2026-12-24), hecho en la 0.3.33:** al salir de una nota con texto sin guardar, no hay forma de descartarlo: solo «Guardar y salir», o borrar el texto a mano. Que el aviso ofrezca solo «Salir», sin guardar; para conservar lo escrito se pulsa antes «Guardar». Cambia RF-NOT-010 (`10`, «Salir sin guardar»).

## Cambios del APK 0.3.32 (pasaron, usuario, 2026-12-24)
Tamaño de la letra de la app (`08`, M-41) y «Sin recuperar» (`10`, última sección). Se instala encima de la 0.3.29 o posterior, sin borrar nada. Las pruebas 152 a 155 valen igual con la 0.3.33: si aún no instalaste esta, pasa directamente a la 0.3.33.
152. Ajustes › Letra › Letra de la app › «Tamaño»: tocar las cinco «A». La pantalla cambia al momento y debajo dice el nombre del tamaño. Normal es el de siempre.
153. Con «Muy grande», recorrer Biblioteca, Colecciones, Mis notas, una nota, Ajustes y el lector con sus barras y el panel «Aa»: todo se lee y se puede tocar. El texto del libro no cambia de tamaño.
154. Lo mismo con «Muy pequeña». Cerrar Atril y abrirlo: el tamaño sigue.
155. Eliminar un libro con notas, importarlo otra vez y pulsar «Ahora no»: en Mis notas dicen «Sin recuperar»; en «Por libro», están en un grupo con ese nombre. Al recuperarlas desde el menú del libro, vuelven con él.

## Cambios del APK 0.3.33 (pasaron, usuario, 2026-12-24)
Salir de una nota sin guardarla (`10`, última sección). Se instala encima de la 0.3.29 o posterior, sin borrar nada. Cambia lo que hacían la 146 y la 147.
156. Mis notas › «Nota», escribir título y texto, esperar unos segundos y salir con el Atrás del teléfono sin pulsar «Guardar»: el primero cierra el teclado y el segundo pregunta «¿Salir sin guardar?». «Cancelar» te deja en la nota con todo. «Salir»: la nota no está en la lista ni en la papelera.
157. Lo mismo con la flecha de arriba, en una nota creada con «Nueva nota» desde un libro.
158. Abrir una nota que ya tenías, cambiarle el título y el texto y salir sin guardar: vuelve a estar como antes, con la misma fecha y en el mismo sitio de la lista. Repetir borrando todo su texto: también pregunta, y vuelve.
159. En una nota ya existente: escribir algo, «Guardar», escribir algo más y salir sin guardar: queda lo primero y no lo segundo.
160. En una cita de un libro sin texto tuyo: añadir un texto y un título y salir sin guardar. Queda la cita, sin lo añadido.
161. Escribir algo en una nota nueva y, sin guardar, quitar Atril de las apps recientes. Al abrirlo, la nota está con lo escrito. Entrar: sale «Guardar». Salir con «Salir»: desaparece. Repetir con una nota que ya tenías: vuelve a su versión guardada.
162. Entrar en una nota y salir sin tocar nada, o escribir una letra y borrarla: no pregunta.

## Cambios del APK 0.3.34 (pasaron, usuario, 2026-12-24)
Mover varios libros y traer a la carpeta lo que había antes (`11`, última sección, etapa 3). Se instala encima de la 0.3.29 o posterior, sin borrar nada. Mover borra el archivo del sitio anterior: antes de empezar, crea una copia de seguridad en Ajustes.
163. Al abrir Atril, si tienes libros o copias fuera de tu carpeta, pregunta «¿Mover lo que ya tienes?», con una casilla y un número por cada cosa que haya. Tocar fuera de la ventana: se cierra y vuelve a salir al abrir Atril otra vez. Si no tienes nada fuera, no sale, y las pruebas 164 y 165 no se pueden hacer.
164. Dejar una sola casilla marcada y pulsar «Mover»: sale el avance y después un aviso con cuántos se movieron. Esos archivos están en `metanoia-atril` y ya no donde estaban; lo que desmarcaste sigue en su sitio. Los libros se abren donde ibas.
165. Cerrar Atril y abrirlo: no vuelve a preguntar.
166. Mantener pulsado un libro › «Seleccionar varios», elegir tres y tocar el icono de mover (junto al de colecciones) › «Elegir carpeta…»: elegir otra carpeta. Sale «Moviendo 1 de 3…» con el título del libro y al final «3 libros movidos.». Los tres se abren donde ibas, con sus notas.
167. Elegir esos tres y uno que siga en `libros`, y «Mover a libros»: dice «3 libros movidos.», porque el otro ya estaba ahí. Con libros que ya están todos en `libros`, no sale «Mover a libros».
168. Mover muchos libros, o alguno muy grande, y pulsar «Cancelar»: termina el que está en curso y deja los demás donde estaban. Todos se abren.
169. Mover un solo libro desde sus opciones › «Cambiar la ubicación del archivo»: funciona como antes.

## Cambios del APK 0.3.35 (pasaron, usuario, 2026-12-24)
Eliminar varios libros (`11`, última sección, etapa 4). Se instala encima de la 0.3.29 o posterior, sin borrar nada. No tiene «Deshacer»: usar libros que se puedan volver a importar y crear antes una copia de seguridad.
170. Mantener pulsado un libro › «Seleccionar varios», elegir dos y tocar la papelera: «Eliminar 2 libros de la biblioteca», con la casilla «Borrar también los archivos de la carpeta» sin marcar. «Cancelar»: no cambia nada y siguen elegidos.
171. «Eliminar» sin marcar la casilla: dice «2 libros eliminados.», salen de la biblioteca y de sus colecciones, y sus archivos siguen en la carpeta. Sus notas siguen en Mis notas.
172. Importar › «Buscar libros nuevos»: esos dos salen con «Lo eliminaste de la biblioteca». Al añadirlos, vuelven con su progreso y sus resaltados, y pregunta por sus notas.
173. Eliminar dos con la casilla marcada: sus archivos ya no están en la carpeta. Los demás libros siguen y se abren.
174. Si algún libro sigue dentro de Atril (los que no moviste al preguntarlo la 0.3.34), elegirlo con otros: la ventana dice cuántos están dentro y que su archivo se borra siempre. Si no te queda ninguno, no se puede probar.
175. Eliminar un solo libro desde sus opciones: funciona como antes. Nota: también se corrige que «¿Mover lo que ya tienes?» volviera a salir al girar el teléfono después de cerrarla sin responder.

## Cambios del APK 0.3.36 (pasaron, usuario, 2026-12-24)
Copias de seguridad con los libros (`12`, última sección). Se instala encima de la 0.3.29 o posterior, sin borrar nada. Hace falta espacio libre para otra vez lo que ocupan tus libros.
176. Ajustes › Copias de seguridad: «Incluir los libros» está apagado y dice cuántos libros tienes y cuánto ocupan. «Crear copia ahora» sin encenderlo: funciona como antes, y la copia sale solo con su tamaño.
177. Encenderlo y «Crear copia ahora»: sale «Creando la copia» con «Libro 1 de…» avanzando. Al terminar, la copia sale en la lista como «Con … libros · …». Si a algún libro le falta el archivo, el aviso dice cuántos. Anotar cuánto tardó.
178. Salir de la pantalla y volver, o cerrar Atril y abrirlo: el interruptor sigue encendido.
179. Crear otra y pulsar «Cancelar» a la mitad: no aparece ninguna copia nueva, ni en la lista ni en `respaldos`.
180. Crear otra y, a la mitad, quitar Atril de las apps recientes. Al volver a Copias de seguridad no hay ninguna copia a medias, tampoco en `respaldos`.
181. Eliminar un libro con «Borrar también los archivos de la carpeta» (uno que esté en la copia). Restaurar la copia con libros, encendiendo «Recuperar también lo que borraste»: antes de empezar dice «1 libro llega con su archivo». Al terminar, el libro se abre donde ibas.
182. Justo después, «Deshacer la última restauración»: el libro que volvió sigue en la biblioteca, sin progreso, y se abre. Los demás siguen igual.
183. Con dos o tres libros borrados así, restaurar y cancelar a la mitad (con pocos libros puede no dar tiempo). Dice cuántos se guardaron; al restaurar otra vez, sigue con los que faltan, sin repetir ninguno.
184. Tocar la copia con libros › «Compartir» y enviarla a Drive o a la computadora: llega completa. Muchas apps de mensajes no aceptan archivos tan grandes. Si tienes otro teléfono: abrirla ahí con «Restaurar una copia» › «Elegir un archivo»; llegan los libros con su progreso.

## Cambios del APK 0.3.37 (pasaron, usuario, 2026-12-24)
Contraseña opcional para las copias de seguridad (`12`, «Contraseña»). Se instala encima de la 0.3.29 o posterior, sin borrar nada. Para las pruebas, usar una contraseña fácil de recordar.
185. Ajustes › Copias de seguridad: la fila «Contraseña» dice «Sin contraseña: quien tenga el archivo puede leer tus notas». Tocarla: pide la contraseña dos veces. Si no son iguales sale «No coinciden» y «Poner» no se puede pulsar.
186. Ponerla y crear una copia: en la lista sale «Con contraseña». Las copias de antes siguen sin ella. Probar también con «Incluir los libros» encendido.
187. Restaurar esa copia en el mismo teléfono: no pide la contraseña, porque Atril la recuerda. Cerrar Atril, abrirlo y repetir: tampoco la pide.
188. Tocar «Contraseña» › «Cambiar» y poner otra. Al restaurar la copia de la prueba 186, pide la contraseña. Con una mala dice «No es la contraseña de esta copia»; con la suya, se abre la vista previa.
189. Tocar «Contraseña» › «Quitar»: avisa de que las copias que ya tienes conservan la suya. Crear una copia: sale sin «Con contraseña».
190. Restaurar una copia de antes, sin contraseña: funciona como siempre.
191. Tocar una copia con contraseña › «Compartir»: debajo dice «Para abrirla hará falta su contraseña». Al abrir el archivo en la computadora no se ven tus notas ni tus libros.
192. Si tienes otro teléfono con la 0.3.37: restaurar ahí la copia con «Elegir un archivo». Pide la contraseña y, al escribirla, llega todo.

## Cambios del APK 0.3.38 (pasaron, usuario, 2026-12-27; la 201 espera a enero)
Copias automáticas, informe de actividad y botón para ver la contraseña (`12`, «Etapa 6»). Se instala encima, sin borrar nada.
193. Abrir Atril y esperar unos segundos (con muchos libros, un par de minutos). En Ajustes › Copias de seguridad, en «Automáticas», sale la fecha de hoy.
194. En la carpeta «respaldos», con la app de archivos: hay un archivo «Atril auto» con la fecha de hoy.
195. Cerrar Atril y abrirlo otra vez: no se hace otra. Sigue habiendo una sola fecha.
196. Tus copias manuales siguen en la lista de abajo, y «Crear copia ahora» funciona como siempre.
197. «Restaurar una copia»: hay un apartado «Automáticas». Tocar la de hoy: sale su vista previa. Se puede volver sin restaurar.
198. «Informe de actividad»: sale la automática. Crear una copia manual, compartirla y eliminarla: sale cada cosa. Probar los filtros.
199. «Contraseña»: al escribirla, el ojo del campo de arriba la enseña y la vuelve a ocultar.
200. Mientras se hace la automática se puede leer sin que Atril se trabe. Se nota mejor con muchos libros y «Incluir los libros» encendido.
201. El mes que viene, al abrir Atril: hay dos fechas y, si incluyes los libros, solo la nueva los lleva («Restaurar una copia» lo dice). Esta queda pendiente hasta enero.

## Cambios del APK 0.3.39 (pasó la 204, usuario, 2026-12-27; la 202 y la 203 pasaron en la 0.3.40)
El tirador de inicio ya no salta al final de la línea (`10`, S-10). Se instala encima, sin borrar nada; las pruebas 193 a 201 se pueden hacer con esta versión.
202. En la página de «—Iván está pero no te puede aten-der», seleccionar desde la raya «—» y arrastrar hacia abajo: el tirador se queda junto a la raya.
203. Lo mismo empezando en la primera letra de otros párrafos con palabras partidas, y en modo continuo.
204. Al seleccionar y al quitar la selección, el texto no se mueve. Resaltar y «Crear nota» toman el texto completo.

## Cambios del APK 0.3.40 (pasaron, usuario, 2026-12-27)
En la 0.3.39 el tirador aún salía un instante junto al guion y saltaba a su sitio (video del usuario). Ahora se prepara antes, al apoyar el dedo (`10`, S-10). Se instala encima, sin borrar nada.
205. En la misma página, mantener pulsado «Iván» varias veces: el tirador sale directamente en su sitio, sin aparecer antes al final de la línea.
206. Lo mismo después de pasar a otro capítulo, después de girar el teléfono y en modo continuo.
207. Tocar, pasar página, resaltar y arrastrar los tiradores funcionan como antes y el texto no se mueve.

## Cambios del APK 0.3.41 (pasaron, usuario, 2026-12-27)
Corrige la selección de texto en Android 10 (`10`, S-11). En versiones más nuevas no debería notarse nada: solo hay que comprobar que todo sigue igual. Se instala encima, sin borrar nada.
208. Seleccionar una palabra, arrastrar los tiradores y resaltar: el texto no se mueve y la hoja de acciones queda donde siempre.
209. Lo mismo en horizontal y con «Modo sin distracciones» encendido. Mostrar y ocultar los controles tampoco mueve el texto.

## Cambios de los APK 0.3.42 y 0.3.43 (pasaron, usuario, 2026-12-27)
Corrigen los cinco fallos menores encontrados al probar en Android 10: cuatro en la 0.3.42 y la pantalla de inicio en la 0.3.43. Basta con instalar la 0.3.43, encima y sin borrar nada.
210. En paginado, a mitad de un capítulo y en una página que empiece a mitad de un párrafo: cambiar «Espacio entre párrafos» y «Tamaño del texto» cinco o seis veces. El texto que había arriba sigue siempre en la página; al volver a los valores de antes, la página es la misma.
211. Lo mismo en modo continuo.
212. En continuo, escuchar con los controles a la vista: la frase leída queda justo debajo de la cabecera, también al pasar de capítulo. Al ocultar los controles, vuelve arriba del todo. En las últimas frases del capítulo el texto ya no puede subir más: siguen dentro de la página, aunque el panel de botones puede taparlas.
213. En horizontal, con los tres botones de Android si el teléfono los usa: el nombre del capítulo se lee entero en la cabecera, girando a un lado y al otro.
214. Cerrar Atril del todo y abrirla tres o cuatro veces: la pantalla de inicio se quita sola, como siempre. El fallo corregido solo se ha visto en Android 10.

## Cambios del APK 0.3.44 (pasaron, usuario, 2026-12-27)
Diccionario, etapa 1 (`13`): instalar y administrar. Todavía no se consulta desde el lector: eso es la etapa 2. Se instala encima, sin borrar nada.
215. Ajustes > Diccionarios > «Conseguir diccionarios»: abre wikdict.com en el navegador. Descargar en ZIP el StarDict de inglés → español y el de español → inglés.
216. «Instalar» y elegir uno: propone bien los idiomas. Al terminar sale en su par con el círculo marcado, y en Ajustes se lee «Inglés → Español». Fijarse en cuánto tarda.
217. Instalar el otro: cada par lleva su título. Tocar los tres puntos: autor, licencia, palabras y tamaño.
218. Instalar otra vez uno de los dos: avisa de que ya lo tienes. Con «Cancelar» no cambia nada; con «Cambiar» sigue habiendo uno solo.
219. Elegir un archivo que no sirva (un EPUB o una foto): dice por qué y no instala nada.
220. Eliminar uno: pide confirmación y desaparece de la lista. El ZIP sigue en Descargas.
221. Crear una copia, eliminar un diccionario y restaurar la copia con «Ajustes» encendido: vuelve a la lista con «Falta el archivo». Tocarlo e instalarlo otra vez.

## Cambios del APK 0.3.45 (pasaron, usuario, 2026-12-27)
Diccionario, etapa 2 (`13`): consultar desde el lector. Hacen falta los diccionarios de las pruebas 215 a 217. Se instala encima, sin borrar nada.
222. Seleccionar una palabra: hay siete acciones, en filas de cuatro y tres, y ninguna etiqueta sale partida. Con «Poner la marca al seleccionar texto» apagado, son tres y tres.
223. En un libro en inglés, seleccionar una palabra y tocar «Diccionario»: sale la traducción sin salir de la página. Probar varias, también con una coma o comillas pegadas.
224. Arrastrar el asa hacia arriba: la hoja se amplía y se leen todas las entradas. Hacia abajo, vuelve y luego se cierra.
225. Cerrar el panel con Atrás y tocando fuera: la palabra sigue seleccionada y se puede resaltar o copiar.
226. Cambiar entre «Inglés → Español» y «Español → Inglés». Al buscar otra palabra en el mismo libro sigue el último elegido; en un libro en español, sale primero el suyo.
227. Una palabra que no esté, como un plural o un verbo conjugado: dice «No está en este diccionario» y «Otra app» abre la lista de siempre.
228. Seleccionar una frase de más de tres palabras: el panel dice cuántas son y ofrece «Otra app».
229. Eliminar los dos diccionarios y tocar «Diccionario»: ofrece «Instalar uno», que abre Ajustes > Diccionarios. Al volver, el libro sigue en su página.
230. En horizontal, el panel sale a la derecha y se sigue leyendo el libro.
231. Con un tema oscuro y con la letra del teléfono muy grande, el panel se lee bien.

## Cambios del APK 0.3.46 (pasaron, usuario, 2026-12-28)
Diccionario, etapa 3 (`13`): solo definiciones, en el idioma del libro. Hacen falta `dict-es-es-noetym.zip` y `dict-en-en-noetym.zip` en el teléfono. Se instala encima, sin borrar nada.
232. Antes de instalar los nuevos, tocar «Diccionario» en un libro: dice que falta uno de definiciones. «Otra app» sigue abajo a la derecha.
233. Ajustes > Diccionarios: los de traducción están en «Ya no se usan», con lo que ocupan y sin círculo.
234. Instalar los dos nuevos: cada uno propone bien su idioma y queda en su apartado. Fijarse en cuánto tarda cada uno.
235. En un libro en inglés, buscar «fearfully», «houses» o las palabras que antes fallaban: sale la definición en inglés. En uno en español, un verbo conjugado lleva a su infinitivo.
236. Subir la hoja: se leen todos los sentidos, con los sinónimos debajo, y las demás entradas.
237. En un libro en español, una palabra inglesa: «Buscar en inglés» la encuentra. La siguiente palabra vuelve a buscarse en español.
238. Tocar el idioma, abajo a la izquierda, y elegir el otro: se queda así en ese libro al cerrarlo y abrirlo, y los demás libros no cambian. Dejarlo como estaba.
239. Elegir el ZIP de un diccionario de traducción: avisa. «No instalar» no deja nada.
240. «Eliminar los 2» (o «Eliminarlo»): pregunta, dice cuánto queda libre y el apartado desaparece. Los ZIP siguen en Descargas.
241. «Conseguir diccionarios» abre reader-dict.com en el navegador.
242. Con un tema oscuro, en horizontal y con la letra grande, el panel y el menú del idioma se leen bien.

## Cambios de los APK 0.3.47 y 0.3.48 (pasaron, usuario, 2026-12-28)
«Diccionario» solo sale cuando sirve (`13`, D-17). Hacen falta los diccionarios de la prueba 234. Probar con la 0.3.48, que quita el límite de tres palabras. Se instala encima, sin borrar nada.
243. Seleccionar una palabra: «Diccionario» sale siempre, aunque la palabra no esté.
244. En un libro en inglés, alargar la selección hasta una expresión de dos o más palabras («of course», «as well as», «once upon a time»): sale el botón, y el panel da el significado de la expresión entera. En español, igual con «sin embargo» o «a pesar de».
245. Seleccionar varias palabras que no formen una expresión, y luego una frase: el botón no sale y los otros seis quedan en dos filas de tres.
246. Alargar y acortar la selección varias veces, también con una expresión partida entre dos líneas: el botón aparece y desaparece como toca, y los demás funcionan.

## Cambios de los APK 0.3.49 y 0.3.50 (pasaron, usuario, 2026-12-28)
El diccionario con TalkBack y las siglas al final (`13`, al final). Probar con la 0.3.50, que lleva todo. Se instala encima, sin borrar nada. TalkBack se enciende en los ajustes del teléfono › Accesibilidad. Encendido, se toca una vez para oír, dos veces seguidas para activar y se desliza a la derecha para pasar a lo siguiente. Se apaga en el mismo sitio.

247. Sin TalkBack: buscar una palabra que esté en los dos idiomas («no», «once»), bajar por la definición y cambiar el idioma en el pie: la definición nueva empieza por la palabra, no por la mitad.
248. Con TalkBack: tocar un párrafo, tocar dos veces y mantener: se selecciona una palabra y dice «Acciones para el texto» (la primera vez tras abrir el libro puede no decirlo). Tocar «Diccionario» y activarlo: dice «Diccionario» y la palabra. Deslizar a la derecha: cada significado se lee de una vez, con su número. Con el diccionario de inglés, suena con voz inglesa si el teléfono tiene una.
249. Con TalkBack, en el pie del panel, cambiar a un idioma en el que no esté la palabra: dice «No está en este diccionario». «Buscar en…» lleva a la palabra encontrada. Al cerrar, vuelve a «Diccionario».
250. Sin TalkBack, en un libro en inglés: buscar una palabra corta que empiece una frase («No», «It», «He»): las siglas («NO», «IT», «HE») quedan al final de la lista. Delante de la palabra normal puede salir un nombre propio («No»).

## Cambios de los APK 0.3.51 a 0.3.54 (pasaron, usuario, 2026-12-29)
Buscar en el libro (`14`, etapa 1), Contacto y donaciones (`08`, M-12) y «Palabra completa» en la búsqueda. Probar con la 0.3.54, que lleva todo. Se instala encima, sin borrar nada.

251. Abrir un libro y mostrar los controles: arriba a la derecha sale la lupa. Escribir una palabra que se repita y pulsar la lupa del teclado: salen los resultados por capítulos, con la palabra marcada. Con una sola letra, avisa.
252. Buscar sin acentos ni mayúsculas («corazon»): encuentra «corazón». Buscar algo que no esté: sale el carpintero. Buscar «de»: avisa de que solo salen los primeros 500.
253. Tocar un resultado: el libro se abre ahí, con la palabra marcada y sin que la barra la tape. Pasar varios con las flechas, también de un capítulo a otro.
254. «Volver a la página N»: vuelve adonde se leía. El botón de la lista la abre por donde se iba.
255. Con un resultado abierto, cerrar el libro y volver a abrirlo: sigue en la página que se leía, no en la del resultado.
256. Abrir otro resultado, tocar la ✕ y cerrar el libro: al abrirlo, está en la página del resultado. Igual si, en vez de la ✕, se pasa de página. Pero si el libro se abrió desde una cita de Mis notas, la página de lectura no cambia en ningún caso.
257. Con la voz sonando, buscar y abrir un resultado: la voz se pausa y la página no se mueve sola.
258. Con un resultado abierto, girar el teléfono y volver: la palabra marcada sigue a la vista.
259. En modo continuo: abrir resultados y pasar con las flechas; la palabra queda hacia la parte alta de la pantalla.
260. En el libro más largo que haya: los primeros resultados salen enseguida. Anotar si tarda demasiado en terminar.
261. Ajustes › Contacto y donaciones › Correo: se abre la app de correo con `metanoia.atril@outlook.com` ya puesto. Enviar un mensaje de prueba y comprobar que llega.
262. En la misma pantalla, «GitHub» abre la página del proyecto y «Donar por PayPal», la de `paypal.me/AtrilApp`. Comprobar que es la cuenta correcta y qué nombre enseña.
263. Buscar «he» en un libro: como antes, salen también «noche» y «hecho». Encender «Palabra completa»: la búsqueda se repite sola y queda solo «he», también junto a comillas o rayas. Abrir varios resultados con las flechas.
264. Con el interruptor encendido, buscar una frase («he visto») y una palabra a medias («hech»): la primera sale; con la segunda, el carpintero sugiere quitar «Palabra completa».
265. Terminar la búsqueda y abrirla otra vez: el interruptor sigue encendido. Cerrar el libro y volver a abrirlo: está apagado. Al salir de la lista con la flecha, la búsqueda se conserva para la próxima vez (el usuario prefiere dejarlo así).
266. Buscar «he», borrar y escribir «a» sin pulsar la lupa: ya no salen los resultados de «he», sino «Pulsa la lupa del teclado para buscar». Escribir otra vez «he»: reaparecen.
267. Con «Palabra completa» encendida, buscar «a»: sale solo la palabra «a». Apagar el interruptor: pide dos letras. Encenderlo: vuelve a buscar «a».

## Cambios del APK 0.3.56 (pasadas: 268 a 271, usuario, 2026-12-29)
La hoja y el parpadeo al arrastrar un tirador (`10`, S-12 y S-13). Sustituye a la 0.3.55, que falló en el teléfono: la hoja no volvía al soltar. Se instala encima, sin borrar nada.

268. En un párrafo que empieza en la página anterior, seleccionar una palabra y arrastrar un tirador despacio, parándose sin soltar: el panel no aparece hasta soltar.
269. Al soltar, el panel sale una sola vez y se queda. Repetir varias veces seguidas, con los dos tiradores.
270. Después de arrastrar, usar el panel: resaltar y copiar actúan sobre todo lo seleccionado. Quitar la selección con un toque y con Atrás. En modo continuo, deslizar con texto seleccionado: el panel se aparta y vuelve.
271. En ese mismo párrafo, arrastrar rápido arriba y abajo: la selección no parpadea hacia el principio de la página.

## Cambios del APK 0.3.57 (pasadas: 272 a 284, usuario, 2026-12-29)
Marcadores en el lector (`14`, etapa 2). Se instala encima, sin borrar nada.

272. Instalar encima de la anterior: siguen los libros, las notas, los resaltados y la página de cada libro.
273. En una página, tocar la cinta de la barra: sale la cinta roja arriba y el aviso «Marcador puesto». Pasar de página y volver: la cinta sale solo en esa.
274. Tocar otra vez la cinta: «Marcador quitado». Deshacer la devuelve.
275. Al poner una, tocar «Editar»: escribir título y descripción con el teclado abierto y guardar. «Guardar» se ve siempre.
276. Índice › Marcadores: salen las cintas y los resaltados, en orden de página. Tocar varios: el libro va a su página.
277. Con dos o tres cintas puestas, cambiar el tamaño de letra, los márgenes y el tipo de letra: cada cinta sigue en la página de su texto.
278. En modo continuo, y al girar el teléfono: la cinta sale mientras se ve el renglón marcado.
279. Mientras suena la voz: poner y quitar una cinta. La voz no se corta.
280. Con los controles ocultos, la cinta no tapa el texto.
281. Bandera › «Quitar la marca»: desaparece, y Deshacer la devuelve. Si el libro no tiene marca, esa fila no sale.
282. Marcar una página que solo tenga una imagen, como la portada: en la lista sale «Página sin texto» y al tocarla se abre.
283. Hacer una copia, quitar un marcador y restaurarla: el que se quitó solo vuelve si se enciende «Recuperar también lo que borraste», y los demás siguen una sola vez.
284. Editar un marcador, hacer una copia, cambiarle otra vez el título y restaurar: pregunta cuál de los dos conservar.

## Cambios del APK 0.3.58 (pasadas: 285 a 296, usuario, 2026-12-29)
«Mis marcadores» (`14`, etapa 3). Se instala encima, sin borrar nada.

285. Instalar encima de la anterior: siguen los libros, las notas, los marcadores y los resaltados.
286. Pestaña «Marcadores»: salen las cintas de todos los libros, las más recientes primero; en «Resaltados», los resaltados con su color.
287. Tocar uno: el libro se abre ahí. Pasar alguna página, volver y abrir el libro desde la Biblioteca: está en la página que se leía, no en la del marcador.
288. Tres puntos de un marcador: sale el principio de la página. Editar título y descripción; al volver, se ven en la lista y en el índice del libro.
289. Tres puntos de un resaltado: cambiar el color. En el libro sale con el color nuevo.
290. «Crear nota» desde un resaltado: sale en Mis notas y el resaltado sigue. Al abrir otra vez los tres puntos, pone «Ver nota».
291. Eliminar uno y tocar «Deshacer»: vuelve.
292. Mantener pulsado uno, tocar otros y eliminarlos: el aviso dice cuántos, y «Deshacer» los devuelve todos.
293. Buscar por título, autor, capítulo y por una palabra del texto; en las cintas, también por la descripción.
294. Tocar un color; luego, en «Ver y filtrar», elegir fecha y uno o varios libros: se combinan. Quitarlos con la ✕ y con «Quitar filtros».
295. «Ver y filtrar» › «Por libro»: agrupados por libro y capítulo, en orden de página.
296. Eliminar de la Biblioteca un libro que tenga marcadores (sin borrar su archivo): dejan de salir. Importarlo otra vez: vuelven.

## Cambios del APK 0.3.59 (pasadas: 297 a 306, usuario, 2026-12-29)
Colores propios de resaltado (`14`, etapa 4). Se instala encima, sin borrar nada.

297. Instalar encima de la anterior: siguen los resaltados, cada uno con su color.
298. Seleccionar texto y tocar el «+» de los colores: sale «Color propio». Mover las tres barras: la frase de muestra y el código cambian a la vez.
299. Escribir un código, como `C9B6E4`: las barras se mueven solas. Con menos de seis cifras, «Guardar» está apagado.
300. «Guardar»: el color sale en una segunda fila y el texto sigue seleccionado. Tocarlo: queda resaltado con él.
301. Tocar un resaltado y cambiarlo a un color propio; también desde «Mis marcadores».
302. En «Mis marcadores» › «Resaltados», el color propio sale entre los puntos de arriba y filtra.
303. Guardar cinco y luego otro: la hoja avisa, y el nuevo sustituye al más antiguo. Sus resaltados no cambian.
304. Mantener pulsado un color propio: sale de la lista, y sus resaltados siguen igual.
305. Probar un color con un tema claro y con uno oscuro: la muestra se parece a cómo queda en el libro.
306. Hacer una copia, quitar un color propio y restaurarla sin marcar «Ajustes»: el color vuelve y los demás no se repiten.

## Cambios del APK 0.3.60 (pasadas en el emulador: 307 a 313, 315 y 316, 2026-12-29; la 314, con la 0.3.61)
A petición del usuario, estas las hizo Claude en el emulador de Android 17, con TalkBack en inglés; no se han hecho en un teléfono. La 314 falló en la 0.3.60 (al mover una barra, TalkBack leía antes el cambio del campo «Código», «D4 replaced C7», y el valor llegaba casi 3 segundos después) y pasó en la 0.3.61. En la 307, el APK se reinstaló sobre la misma 0.3.60, no sobre la 0.3.59.

TalkBack en lo nuevo de la Fase 6 (`14`, etapa 5). Se instala encima, sin borrar nada. Cómo se enciende y se usa TalkBack: antes de la prueba 247.

307. Sin TalkBack: siguen los marcadores, los resaltados y los colores propios. El índice, «Aa», la búsqueda y resaltar se ven y responden como antes.

Con TalkBack:

308. Abrir un libro a medias: empieza por la página que se ve, sin moverla. Deslizar a la derecha varias veces: sigue por el párrafo siguiente, y nunca quedan a la vista dos medias páginas.
309. Buscar una palabra y activar un resultado: lee su párrafo, y deslizar a la derecha sigue desde ahí.
310. En la barra de resultados, activar las flechas: dice «Resultado 2 de 26» y el pasaje. Tocar «2 de 26» y activarlo: pasa al texto, a ese párrafo.
311. «Volver a la página N», y otra vez con la ✕: sigue en la página que se ve.
312. Seleccionar una palabra y resaltarla: vuelve a su párrafo sin cambiar de página.
313. Activar «Índice»: dice «Índice» y entra en la hoja. En «Marcadores», cada resaltado dice su color y su página. Cerrarla: vuelve al botón «Índice».
314. «Color propio»: cada barra dice su color y su valor de una vez. Con el foco en ella, deslizar un dedo hacia arriba la sube y hacia abajo la baja, y dice el valor nuevo.
315. «Mis marcadores» › «Resaltados»: cada uno dice su color. En los tres puntos, el color actual se anuncia como elegido. Eliminarlo: avisa y ofrece «Deshacer».
316. «Aa»: cada barra dice su nombre y su valor («100 %, Tamaño del texto»). Al cerrar, vuelve al botón «Aa».

## Cambios del APK 0.3.61 (pasadas: 317 y 318, usuario, 2026-12-29)
Corrige la 314. Sin TalkBack. Se instala encima, sin borrar nada.

317. Instalar encima de la anterior: siguen los libros, los marcadores, los resaltados y los colores propios.
318. Color propio: mover una barra, escribir después un código en el campo, volver a mover una barra y guardar. El código y la muestra cambian siempre, y el libro sigue en su página con el texto seleccionado.

## Cambios del APK 0.3.62 (pasadas: 319 a 326, usuario, 2026-12-30)
Estadísticas (`15`, etapa 1). Se instala encima, sin borrar nada. Usa los datos que Atril ya tenía guardados de tu lectura.

319. Instalar encima de la anterior: siguen los libros, las notas, los marcadores y los ajustes.
320. Biblioteca: arriba sale el icono de la gráfica, entre los filtros y la vista, y el título cabe entero.
321. Tocar la gráfica: sale diciembre de 2026, con tu tiempo leído y escuchado, los libros terminados y las páginas. Comprobar que las cifras te cuadran. Leer unos minutos, volver a entrar y ver que lo leído sube.
322. Escuchar unos minutos con la voz: sube lo escuchado, y no lo leído ni las páginas.
323. «Año»: los libros terminados salen en su mes. Las flechas están apagadas si no hay nada antes ni después.
324. Tocar «libros terminados»: salen cuáles y cuándo. Quitar uno con la ✕ y «Deshacer»: vuelve. Quitar uno y salir: la cifra baja, y en la Biblioteca el libro sigue «Terminado».
325. Marcar un libro como terminado, usar «Empezar a leer de nuevo» y volver a marcarlo: sale dos veces, la segunda como «2.ª lectura». Después, quitar las dos si eran de prueba.
326. Girar la pantalla y mirarlo con tu tema y tu letra: nada se corta.

A partir del 1 de enero: el mes empieza de cero y la flecha de la izquierda lleva a diciembre.

## Cambios del APK 0.3.63 (pasadas: 327 a 329, usuario, 2026-12-30)
Corrige el segundo Atril que salía en recientes al abrir un libro desde Telegram. Se instala encima, sin borrar nada.

Antes de empezar, cerrar en recientes el Atril que salga con el nombre de Telegram.

327. Con Atril abierto, abrir un libro desde Telegram: sale «Se importó el libro», y en recientes hay un solo Atril, con su nombre. Telegram queda aparte.
328. Cerrar Atril en recientes y abrir otro libro desde Telegram: entra igual, con un solo Atril.
329. Compartir un libro con Atril desde otra app, como Mis archivos: entra igual que antes.

## Cambios del APK 0.3.64 (pasadas: 330 a 338, usuario, 2026-12-30)
Metas y relectura (`15`, etapa 2). Se instala encima, sin borrar nada.

330. Instalar encima de la anterior: siguen los libros, las notas, los marcadores y las estadísticas.
331. Estadísticas: abajo sale «Metas · Poner una meta». Tocarla: se abre ya la hoja «Nueva meta».
332. Poner una meta de libros al mes con − y +, y otra de tiempo al año tocando el número para escribirlo. Con 0 o vacío no deja guardar. Las dos salen con su barra, y las cifras cuadran con las de Estadísticas.
333. Tocar «+ Meta» y elegir una que ya existe: sale con su número, y al guardar se cambia, no se duplica.
334. Tocar una meta y bajarla hasta lo que ya llevas: la barra se llena y pone «Cumplida».
335. Tocar una meta, «Quitar meta» y «Deshacer»: vuelve con su número. Quitarla y salir: ya no está. Lo leído no cambia.
336. Ajustes › Lectura › «Sumar la voz al tiempo leído»: encendido, las metas de tiempo suman lo escuchado, y la nota de abajo lo dice. Apagado, solo lo leído.
337. Relectura: en un libro terminado, «Empezar a leer de nuevo» y pasar una página. En la lista y en sus opciones pone «Releyendo, 2.ª lectura» con el porcentaje; en la cuadrícula, solo el porcentaje.
338. Girar la pantalla con la hoja de una meta abierta y el teclado a la vista: se ve el número que escribes y no se pierde.

A partir del 1 de enero: las metas del mes y del año empiezan de cero, con el mismo número.

## Cambios del APK 0.3.65 (pasadas: 339 a 347, usuario, 2026-12-30)
Metas por mes (`15`, ES-11 a ES-15 y ES-17). Se instala encima, sin borrar nada.

339. Instalar encima de la 0.3.64: siguen los libros, las notas y las estadísticas. Tu meta mensual sale en diciembre, y las del año, en «Año».
340. Estadísticas: las metas están debajo de la gráfica, en «Mes» y en «Año». Tocar una deja cambiarla o quitarla; «Deshacer» la devuelve.
341. «+ Meta»: probar −10, −, + y +10. No baja de 1 ni pasa de 999. Tocando el número se escribe, y con 0 el aviso se ve encima del teclado.
342. En «+ Meta», pasar a 2027 con la flecha y marcar varios meses: abajo dice en cuáles se pondrá. Guardar, y ver que salen en «Próximos meses».
343. Poner otra meta distinta en un mes suelto. Al tocar solo un mes con punto sale su número, y avisa de que se cambiará.
344. «Todo el año» marca todos los meses y, si se toca otra vez, los quita. Los meses que ya pasaron no se pueden marcar.
345. Escribir un número y después marcar más meses: el número no se pierde. Tampoco al girar la pantalla.
346. Quitar las metas de este mes: sale el colibrí con «Poner una meta».
347. En «Próximos meses», tocar un mes: se puede cambiar, quitar o ponerle la otra meta (libros o tiempo).

A partir del 1 de enero: diciembre y 2026 enseñan sus metas y si se cumplieron, sin poder cambiarlas. Enero sale con el colibrí si no le pusiste ninguna. Cambiar la meta de 2027 no cambia la de 2026.

## Cambios del APK 0.3.66 (pasadas: 348 a 354, usuario, 2026-12-30; 355 y 356, desde el 1 de enero)
Ritmo de lectura, «Metas pasadas» y el texto de restaurar (`15`, ES-16 y ES-18). Se instala encima, sin borrar nada.

348. Instalar encima de la 0.3.65: siguen los libros, las notas, las estadísticas y las metas.
349. Estadísticas: hay dos cifras más, «minutos por página» y «palabras por minuto». La primera vez, la segunda puede decir «…» unos segundos, mientras cuenta las palabras de tus libros. Al salir y volver a entrar sale enseguida.
350. Tocar «minutos por página»: se abre «Tu ritmo», con la gráfica de cada mes y tus libros. Volver regresa a Estadísticas.
351. Lo mismo desde «Año»: la gráfica enseña los doce meses, y la lista, los libros del año.
352. Leer unas páginas a tu ritmo y volver a Estadísticas: las cifras cambian. Escuchar con la voz no las cambia.
353. Abrir un libro que no estés leyendo, pasar unas quince páginas muy deprisa y cerrarlo: ese libro no sale en «Tu ritmo».
354. Ajustes › Copias de seguridad › Restaurar: el interruptor de ajustes dice «Tema, letra, voces, márgenes y metas de la copia».

A partir del 1 de enero, si tenías alguna meta en diciembre o en 2026:

355. Estadísticas: al final sale «Metas pasadas», con diciembre y «Todo el año» debajo de 2026. Las cumplidas lo dicen.
356. Tocar una abre sus estadísticas, con su gráfica y sus metas, sin poder cambiarlas. Las flechas funcionan y Volver regresa a la lista.

## Cambios del APK 0.3.67 (pasadas: 357 a 367, usuario, 2026-12-30)
Letra igualada, coma de AccessibleDfA y encuadres (`08`, M-42 a M-44). Se instala encima, sin borrar nada.

357. Instalar encima de la 0.3.66: siguen los libros, las notas, las metas y tu letra de la app.
358. Con tu letra de siempre y «Muy grande»: en la barra de abajo sale solo el nombre de la pestaña elegida, entero. Pasar por las cinco: los iconos no saltan y «Colecciones» se lee completo.
359. Ajustes › Letra › Letra de la app, en «Normal»: los cinco nombres de la barra salen del mismo tamaño.
360. Ahí mismo, encender «Solo el nombre de la pestaña elegida»: la barra cambia al momento. Apagarlo: vuelven los cinco nombres. En «Grande» y «Muy grande» sale encendido y no se puede cambiar.
361. En «Muy grande», abrir un libro › «Aa»: las pestañas se leen enteras (se deslizan si no caben) y los botones de elegir son del mismo tamaño; los que no caben van uno debajo del otro.
362. Con AccessibleDfA y un tema de noche: la coma se ve del color del texto, en los menús y dentro de un libro con esa letra.
363. En «Muy grande», el pie del lector: se lee entero, sin palabras cortadas.
364. Mis marcadores: el selector «Marcadores / Resaltados» ocupa el ancho, con el mismo margen a los dos lados.
365. Girar el teléfono en «Muy grande»: la barra pasa al lado y se llega a las cinco pestañas (se desliza si no caben).
366. Seleccionar una palabra en un libro con «Muy grande»: «Diccionario» se lee entero.
367. Mantener pulsado un libro › Colecciones, con el teléfono girado y «Muy grande»: la lista se desliza entera, y al escribir un nombre nuevo se crea la colección.

## Cambios del APK 0.3.68 (pasadas: 368 a 372, usuario, 2026-12-30)
Las cuatro propuestas del repaso de encuadres (`08`, M-44). Se instala encima, sin borrar nada.

368. Instalar encima de la 0.3.67: siguen los libros, las notas y tu letra de la app.
369. Con «Muy grande», pasar por las cinco pestañas: «Biblioteca», «Colecciones», «Mis notas», «Mis marcadores» y «Ajustes» salen del mismo tamaño, enteros y sin tocar los iconos.
370. Mis notas: las tarjetas empiezan y acaban donde las rayas de debajo del título. Al filtrar por una etiqueta, su botón queda alineado con ellas.
371. Ajustes › Copias de seguridad: «Crear copia ahora» ocupa todo el ancho. Tocarlo: la copia se hace y sale en la lista.
372. Ajustes › Voz: las rayas entre idiomas dejan el mismo margen a los dos lados. Tocar un idioma: se abre con sus voces.

## Cambios del APK 0.3.69 (pasadas: 373 a 380, usuario, 2026-12-30)
Marcadores en modo continuo (`03`, §9.6) y el texto de Contacto. Se instala encima, sin borrar nada. Para las pruebas 374 a 379: abrir un libro › «Aa» › Pantalla › «Continuo».

373. Instalar encima de la 0.3.68: siguen los libros, las notas, los marcadores y tu letra de la app.
374. Tocar la cinta de la barra: sale «Toca el renglón que quieres marcar». Tocar un renglón de en medio: la cinta roja queda a su lado, en el margen, y se mueve con el texto al desplazarlo.
375. Tocar la cinta de la barra y luego «Cancelar»; repetirlo con Atrás: no se marca nada y el libro sigue abierto.
376. Índice › Marcadores: el marcador empieza por el renglón que tocaste. Desplazarse lejos y tocarlo ahí: el renglón queda a la vista, debajo de la cabecera. Lo mismo desde la pestaña «Marcadores» de Atril, y con un resaltado.
377. Con la cinta a la vista, tocar otra vez la de la barra: se quita. «Deshacer» la devuelve al mismo renglón.
378. Cambiar el tamaño de la letra y girar el teléfono: la cinta sigue al lado del mismo texto, sin taparlo. En un tema de noche también se ve bien.
379. Mientras escuchas, poner un marcador: marca el renglón que tocas y la voz sigue por donde iba.
380. Volver a «Paginado»: la cinta marca la página como siempre, sin preguntar, y cuelga de arriba. Ajustes › Contacto y donaciones: sale el texto que invita a escribir al correo.

## Cambios del APK 0.3.70 (pasadas: 381 a 384, usuario, 2026-12-30)
Dos correcciones del cartel que pide tocar un renglón o una frase. Se instala encima, sin borrar nada. Para la 382 y la 383: modo «Continuo».

381. Instalar encima de la 0.3.69: siguen los libros, las notas, los marcadores y tu letra de la app.
382. Con tu tema de noche, tocar la cinta de la barra: «Toca el renglón que quieres marcar» se distingue bien del libro, y «Cancelar» se lee. Mirarlo también en un tema claro.
383. Poner un marcador, quitarlo y tocar enseguida la cinta: «Marcador quitado» queda encima del cartel, sin taparlo. Se pueden tocar «Deshacer», «Cancelar» y un renglón.
384. La bandera de la barra › poner la marca en una frase; y, mientras escuchas, «Elegir frase»: el cartel sale con los mismos colores y funcionan como antes.

## Cambios del APK 0.3.71 (pasadas: 385 a 389, usuario, 2026-12-31)
Cierre de la Fase 9 (`15`, etapa 3): TalkBack y letra grande. Se instala encima, sin borrar nada. Lo de TalkBack lo probó Claude en el emulador; no hace falta repetirlo.

385. Instalar encima de la 0.3.70: siguen los libros, las notas, los marcadores, las metas y tu letra de la app.
386. Con tu letra de siempre: Estadísticas, «+ Meta» y «Tu ritmo» se ven como antes. En «+ Meta», «Todo el año» queda a la derecha.
387. En «Continuo», con tu letra de siempre: la cinta de la barra, la bandera › poner la marca en una frase y, mientras escuchas, «Elegir frase» funcionan como antes. «Cancelar» y «Editar» siguen al lado del texto.
388. Ajustes de Android › Pantalla › tamaño de letra al máximo. En «Continuo», tocar la cinta: el cartel se lee sin palabras partidas, deja ver el libro y se puede tocar un renglón. En el pie se ve el número de la página.
389. Con esa letra: en Estadísticas, «+ Meta» y «Libros terminados» no hay palabras partidas. Quitar un libro terminado con la ✕: el aviso se lee entero y «Deshacer» lo devuelve. Después, volver a poner tu tamaño de letra.

## Android 10 en el emulador (2026-12-27)
Es la versión más antigua que Atril admite. Emulador con API 29, el WebView de 2019 que trae de fábrica y una tarjeta SD virtual. Pasaron las 97 pruebas instrumentadas y, a mano, lo siguiente (la carpeta nueva, los ajustes del lector y los dos primeros modos de importar, con la 0.3.40; lo demás, con la 0.3.41):
- Primera vez, crear la carpeta y «Ya la tengo»; importar con el selector, desde `libros` y con «Abrir con»; eliminar dos libros con sus archivos.
- Lector: pasar página, tamaño de letra, guionado, temas, continuo, giro y sin distracciones. Seleccionar, resaltar, nota con cita, editor y «¿Salir sin guardar?».
- Voz (con un libro en inglés: esa imagen no trae voz en español): segundo plano, notificación, pantalla apagada y temporizador.
- Copias: manual con libros, automática y con contraseña; restaurar en una instalación limpia, con la contraseña mal y bien.
- La carpeta de Atril en la tarjeta SD (prueba 130): crea `libros` y `respaldos`, y guarda ahí un libro y una copia. No se probó volver a la de antes.

Corregido en la 0.3.42 y comprobado en los emuladores (Android 10 y 17):
- Cambiar «Espacio entre párrafos» varias veces seguidas podía retroceder hasta una página cada vez.
- En continuo, con los controles a la vista, la cabecera tapaba la frase que lee la voz.
- En horizontal con los tres botones de Android, la barra tapaba el nombre del capítulo de la cabecera.
- Solo Android 10: el botón del selector dice «Permitir el acceso a…» y Atril anunciaba «Usar esta carpeta»; y si se elegía la tarjeta SD entera, en Ajustes salía una dirección interna en vez de su nombre.

Corregido en la 0.3.43 y medido en Android 10:
- Al abrir Atril nada más instalarla (en el primer segundo), la pantalla de inicio podía quedarse fija hasta cerrar y abrir: 5 de 22 arranques con el APK firmado, también en la 0.3.41. Android 10 recrea la pantalla al terminar de registrar la app, y `keepSplashUntilThemeIsReady` (`MainActivity`) seguía esperando a la anterior, ya destruida. Ahora deja de esperar si su pantalla se destruyó: 0 de 28, 15 de ellos con la pantalla recreada. Las 100 pruebas instrumentadas pasan en Android 10 y 17.

**Aclarado el 2026-12-29, no es un fallo de Android 10:** en «Alice in Wonderland» (libro de prueba) parecía que un resaltado se guardaba sin pintarse. Ese libro repite tres veces el mismo pasaje, y el resaltado de la página 3 se pinta en la primera copia, en la página 1; en Android 17 pasa igual. Readium busca el sitio por el texto y unas 200 letras a cada lado: si todo coincide, elige el primero. En 321 novelas solo puede pasar en 12, casi siempre en repeticiones raras (*Rayuela*, *Solenoide*) o en índices y tablas. Se deja así.

**También sin corregir:** en Android 10, mantener pulsado sobre un texto ya seleccionado quita el panel aunque la selección siga; vuelve al mover un tirador.

Sin probar en Android 10: exportar notas, mover varios libros, compartir copias y la voz en español.
