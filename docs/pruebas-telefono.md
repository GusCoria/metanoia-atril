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

## Cambios del APK 0.3.7 (pasaron, usuario, 2026-12-22; falta el 40)
Cronómetro y colecciones fijadas (`08`, M-20 a M-23). Sustituye al punto 35: ahora la voz tiene su propio cronómetro.
36. Ajustes › Lectura: «Al abrir un libro» en Manual. Al abrir uno, el pie dice «Empezar»; pasar de página no lo pone en marcha. Al tocarlo, cuenta.
37. Poner la voz: el pie cambia a unos audífonos con el tiempo escuchado. Al pausarla o detenerla vuelve el de lectura, donde estaba.
38. Con la voz sonando, tocar el tiempo: se pausa, y sigue en pausa aunque la voz pase de página. Otro toque lo reanuda.
39. «Al leer con voz» en Manual: al darle a escuchar, el pie dice «Empezar».
40. **Pendiente.** Leer o escuchar una hora seguida: «1 h» y después «1 h 01».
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
Del 48 al 53 pasaron. En el 48 siguen saliendo las repetidas que el usuario había nombrado, como se esperaba (`08`, M-26). El 40 (0.3.7) sigue pendiente.
Voces sin repetir, voces fijadas por idioma y panel «Aa» hasta arriba (`08`, M-26 a M-28).
48. Ajustes › Voz: desplegar un idioma y probar sus voces: ninguna suena igual que otra. Las que ya tenías fijadas o con nombre siguen ahí. Los números pueden haber cambiado.
49. «Mostrar todas las fijadas» empieza apagado: en el lector, «Aa» › Voz enseña solo las fijadas del idioma del libro, con el nombre del idioma encima.
50. Encenderlo: salen todas las fijadas, separadas por idioma y con el del libro primero.
51. Escuchando un libro en español, elegir una voz de otro idioma: repite la frase con ella y sigue leyendo.
52. Con esa voz elegida, apagar «Mostrar todas las fijadas»: el libro vuelve a «Del sistema».
53. «Aa»: arrastrar el asa hacia arriba: el panel llega hasta arriba. Hacia abajo vuelve a su altura; otra vez hacia abajo, se cierra. Probarlo en las cuatro pestañas.
