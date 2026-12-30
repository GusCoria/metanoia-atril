# Registro de sesiones de lectura (2026-12-17)

Datos para las futuras estadísticas, metas y cronómetro (requisito nuevo, aprobado: `08-diseno.md`). No salen del dispositivo. El cronómetro del pie del lector ya enseña la sesión en curso; el resumen y las metas, en la Fase 9 (`08`, M-18 y M-19).

## Reglas confirmadas por el usuario
| Regla | Cómo queda |
|---|---|
| Qué se guarda | Libro, inicio, duración y páginas avanzadas |
| Pausa | Diez minutos o más sin cambiar de página no cuentan |
| Página | La del pie del lector ("Pág. 18 de 714"): las posiciones de Readium, que no cambian con la letra |
| Voz | Lo escuchado se guarda aparte de lo leído (`LISTEN` y `READ`). Un ajuste, apagado al principio, lo sumará a las metas de tiempo (`08`, M-16) y juntará los dos en el pie del lector (M-31, hecho en la 0.3.14) |

## Detalles (propuestas aplicadas, revisables)
- Se lee mientras el lector está en primer plano con la pantalla encendida. Si la voz suena, cuenta como escuchado, nunca como las dos cosas. Con la voz en pausa y el libro a la vista, cuenta como leído.
- El tiempo fuera de la app no cuenta. Al volver antes de diez minutos sigue la misma sesión; después, empieza otra. Girar la pantalla no la parte.
- Cronómetro (confirmado, `08`, M-19): se pausa tocando el tiempo del pie; lo reanuda otro toque o pasar de página. A los diez minutos en la misma página se enseña en pausa y se descuentan esos minutos, así que la cifra baja a la última contada. Volver a abrir el libro empieza otra sesión.
- Inicio automático o manual, cronómetro de la voz en el pie y paso a horas: `08`, M-20 a M-22; el temporizador en el pie, M-30. En Manual, lo anterior a «Empezar» no se guarda.
- La página que mueve la voz no cuenta como leída, aunque llegue justo después de pausarla (corregido el 2026-12-22: podía sumar una de más).
- Los saltos (índice, marca, barra de progreso, enlaces internos) no suman páginas. Volver atrás y repetir páginas no las cuenta dos veces.
- Una sesión que pasa de medianoche pertenece entera al día en que empezó.

## Historial de libros terminados (confirmado por el usuario)
- Cada vez que se marca un libro como terminado, a mano o al pasar la última página, se anota la fecha en `finished_readings`. Las relecturas suman otra.
- "Deshacer" quita la última anotación. "Empezar a leer de nuevo" no borra ninguna.
- Se ven en Estadísticas › Libros terminados, donde se puede quitar una de la cuenta (`15`, ES-5).
- Base de datos, versión 5. La migración copia los libros que ya estaban terminados; las fechas borradas antes de esta versión no se pueden recuperar.

## Cómo está hecho
- Tabla `reading_sessions` (base de datos, versión 4, con migración automática). Apunta al libro por su huella: las sesiones sobreviven a eliminarlo y se reconectan al importarlo de nuevo, igual que en las copias de seguridad (docs/03, §5).
- `data/reading/SessionMeter.kt` no usa un cronómetro: suma el tiempo entre cambios de página y guarda en cada uno. Si Android cierra la app se pierde, como mucho, la página en curso.
- Lo alimentan `ReaderFragment` (lectura) y `TtsController` (voz).

## Verificación
- Cronómetro (2026-12-22): pruebas unitarias de pausa, reanudación, saltos, voz y diez minutos. En emulador: tocar, pasar de página, saltar con la barra en pausa, mantener pulsado el tiempo para mover la barra, letra del sistema a 1,3 y 2 (a más de 1,5 solo salen los minutos), la voz con el cronómetro en pausa y el paso del primer minuto.
- Pruebas unitarias de `SessionMeter` y una instrumentada de la tabla.
- En emulador (API 37): migración desde la versión 3 con libros reales; lectura, salida breve, giro, voz con la pantalla apagada, pausa, salto desde el índice y cierre forzado.
- Sin probar en emulador: la espera real de diez minutos (cubierta por las pruebas unitarias) y un teléfono real.

- Historial: prueba instrumentada de relectura y "Deshacer"; en emulador, la migración, volver a empezar un libro y marcarlo otra vez. "Deshacer" no se probó desde la pantalla.

## Pendiente de decidir
- Nada aquí: las pantallas son la Fase 9 (`15-plan-fase-9.md`), y la voz suma a las metas solo con su ajuste encendido (`08`, M-16).
