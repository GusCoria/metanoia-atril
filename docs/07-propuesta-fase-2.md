# Propuesta de la Fase 2: lectura en voz alta (TTS) (2026-12-17)

**Estado: dependencias y permisos de las secciones 1 y 2 aprobados por el usuario (2026-12-17).** Etapas 1 (prototipo), 2 (controles y seguimiento) y 3 (voz) hechas; ver secciones 5, 6 y 7. Etapa 4 (segundo plano) implementada, a falta de validarla con auriculares reales; ver secciones 8 y 9. Etapa 5 (temporizador) hecha; ver sección 10. Requisitos: RF-TTS-001 a 011 (`01`, §9). Decisiones técnicas previas: D-TTS-1 a 8 (`02`, §2).

## 1. Dependencias propuestas (comprobadas en Maven el 2026-12-17)
| Dependencia | Versión | Para qué |
|---|---|---|
| `org.readium.kotlin-toolkit:readium-navigator-media-tts` | 3.4.0 (misma que el resto de Readium) | Usa el motor TTS de Android (RF-TTS-001). Divide el libro en párrafos con su `Locator`, lo que permite resaltar el párrafo, retroceder o avanzar y empezar desde un párrafo (RF-TTS-004/005). Trae `readium-navigator-media-common` |
| `androidx.media3:media3-session` | 1.11.0, la que exige Readium | Sesión multimedia: notificación con portada, título y controles; pantalla de bloqueo; foco de audio (RF-TTS-008/009) |

Las dos ya llegan, en parte, como dependencias transitivas de Readium. Alternativa: usar `TextToSpeech` directamente y construir a mano la segmentación y el resaltado. Se descarta salvo que el prototipo falle (D-TTS-1).

## 2. Permisos nuevos (imprescindibles para RF-TTS-008)
| Permiso | Motivo |
|---|---|
| `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Seguir leyendo en segundo plano. Android 14 exige el tipo del servicio |
| `POST_NOTIFICATIONS` (Android 13+, se pide al usuario) | La notificación con los controles. Sin él, el TTS sigue funcionando pero sin controles en la notificación |
| `WAKE_LOCK` | Evita que el sistema suspenda la lectura con la pantalla apagada. Se eliminó en la Fase 1 porque no se usaba |

Sigue sin pedirse `INTERNET`: el motor TTS de Android funciona sin conexión si la voz está instalada.

## 3. Plan por etapas (cada una verificable)
1. **Prototipo:** reproducir un capítulo con resaltado de párrafo y pausa o reanudación; verificar que encajan Readium TTS y Media3 y que funciona con la pantalla apagada.
2. **Controles y seguimiento:** reproducir, pausar, siguiente y anterior (con la regla de inicio de párrafo), empezar desde el párrafo tocado, desplazar el lector para mantener visible el párrafo y guardar la última posición TTS (D-TTS-4).
3. **Voz:** idioma desde los metadatos, voces compatibles, aviso con acceso a los ajustes TTS de Android si no hay voz, prueba de voz, velocidad de 0,5x a 2,0x (pausa al cambiarla) y tono si el motor lo admite.
4. **Segundo plano:** servicio, notificación, pantalla de bloqueo, foco de audio (llamadas sin reanudación automática) y desconexión de auriculares (RF-TTS-010).
5. **Temporizador:** por duración o al final del capítulo. La lectura se detiene al final del libro sin marcarlo como terminado (doc 03, §1.1).

## 4. Pendientes y puntos a confirmar
- **Fragmentos en otro idioma** (RF-TTS-011): depende de que Readium exponga el idioma de cada fragmento. Se verificará en el prototipo.
- **Voces en español** (decisión del usuario, 2026-12-18): solo se ofrecen las de México y Estados Unidos, en ese orden; las de otras regiones, solo si no hay ninguna de esas. "Predeterminada" sigue disponible.
- **Voces masculinas y femeninas** (RF-TTS-002): Android no lo expone de forma estándar en todos los motores. Si el motor no lo informa, se usará su voz predeterminada, como prevé el requisito.
- **Auriculares:** hay que validarlo con auriculares reales, de cable y Bluetooth (D-TTS-7). El emulador no lo permite.

## 5. Resultado de la etapa 1, prototipo (2026-12-17, emulador API 37 con Speech Services de Google)
**Interfaz provisional:** botones de texto "Escuchar / Pausar / Reanudar / Detener" en la barra superior. La definitiva será la barra inferior con iconos (docs/08).

| Comprobación | Resultado |
|---|---|
| Readium TTS + Media3 | `TtsController` (único en la app) crea el navegador de voz; `TtsMediaService` (`MediaSessionService`) publica la sesión con `asMedia3Player()` |
| Resaltado y seguimiento | El fragmento en curso se resalta con el acento del tema y el lector pasa de página y de capítulo solo |
| Pantalla apagada | Tras 25 s sigue en `PLAYING` y avanza al capítulo siguiente |
| Notificación y controles del sistema | Portada, título, autor y pausa (servicio en primer plano, `mediaPlayback`) |
| Pausar, reanudar, detener | Correcto. Detener quita el resaltado, la notificación y el servicio. Salir del libro detiene la voz, que usa la publicación |
| Final del libro | Se detiene (`State.Ended`) sin marcar el libro, según doc 03; falta comprobarlo con un libro corto |
| Seguridad | El servicio está exportado (lo exige Media3), pero solo acepta controladores de confianza (sistema) y la propia app |
| Permisos | Solo los aprobados. El de notificaciones se pide al pulsar Escuchar por primera vez; si se niega, la voz funciona sin notificación |

**Pendiente para las etapas siguientes:**
- **Unidad de lectura:** Readium divide por **frases** y RF-TTS-004/005 pide **párrafos**. El usuario decidió mantener las frases (sección 6).
- **Notificación:** solo muestra pausar; faltan retroceder y avanzar (RF-TTS-008). Resuelto en la etapa 4.
- **Fallos de voz:** idioma sin voz instalada y prueba de voz. Resuelto en la etapa 3.

## 6. Resultado de la etapa 2, controles y seguimiento (2026-12-17, emulador API 37)
**Decisión del usuario (2026-12-17), modifica RF-TTS-004/005 y D-TTS-3:** la voz lee **por frases**, no por párrafos. Se probó por párrafos y, al interrumpir, había que repetir el párrafo entero. También pidió la marca "dónde me quedé".

| Requisito | Cómo queda |
|---|---|
| Barra inferior flotante (docs/08) | Índice, Escuchar, marca y "Aa". Al escuchar, la marca se oculta y se añade una fila: elegir frase, anterior, pausar o reanudar, siguiente y detener |
| Lectura por frases | División predeterminada de Readium. Al reanudar se repite solo la frase en curso |
| Anterior y siguiente | De frase en frase |
| Empezar desde un punto | Botón "Elegir frase" y toque en el texto. Así no choca con el toque central ni con los bordes |
| Marca "dónde me quedé" (D-TTS-4) | Una por libro, subrayada. Avanza con la voz y queda donde se interrumpe; también se pone a mano tocando una frase, o desde la hoja de selección con «Poner marca» (2026-12-21): se subraya lo elegido, sin pasar del final de la frase donde empieza, y la voz empieza al inicio de esa frase. "Ir a la marca" vuelve a ella. Escuchar sigue desde la marca si está a la vista; si no, desde la página visible. Columna `tts_locator_json` (base de datos, versión 2, con migración automática) |
| Índice (RF-LECT-002) | Capítulos y secciones. Si se está escuchando, la voz va al capítulo elegido; en pausa, sigue en pausa |

**Verificado a mano:** migración de una base real de la versión 1, siguiente, anterior, pausa, elegir frase, marca (a mano y tras cerrar la app a la fuerza), índice con y sin voz, pantalla apagada (avanza y guarda la posición), horizontal y Volver.
**Pruebas automáticas:** 14 unitarias y 9 instrumentadas, todas correctas. Lint sin errores.

**Comportamientos a conocer:**
- **La marca es única:** si se empieza a escuchar en otra página, se mueve allí.
- **Marcadores:** su icono no está en la barra porque la función aún no existe (Fase 6).

**Lecciones sobre Readium 3.4.0:**
- `TtsNavigator.go()` mueve la voz sin actualizar `location`: el resaltado y la posición guardada se quedan en el texto antiguo. Para saltar se crea otro navegador en el punto elegido (`TtsController.start`).
- Añade 40 dp de margen vertical en modo paginado, pero no siempre llega a aplicarlo, y el capítulo cambiaba de páginas tras un salto. Se anula en `dimens.xml`.
- Solo sabe empezar al inicio de un párrafo. Para empezar en una frase, se avanza en pausa hasta encontrarla (`skipToSentence`).

## 7. Resultado de la etapa 3, voz (2026-12-17, emulador API 37 con Speech Services de Google)
| Requisito | Cómo queda |
|---|---|
| Idioma (RF-TTS-002) | El de los metadatos del EPUB; si no lo declara, el del dispositivo |
| Elegir y probar voz | **Sustituido en la 0.3.8 por las voces fijadas (`08`, M-7 a M-10).** Las filas de abajo sobre elegir y probar describen lo anterior |
| Elegir voz (RF-TTS-002) | Pestaña "Voz" del panel "Aa": voces instaladas para el idioma del libro. Se recuerda una por idioma, para todos los libros |
| Sin voz instalada (RF-TTS-002) | Aviso con los pasos y un botón a los ajustes de voz de Android. También avisa si falla el motor o el libro no tiene texto |
| Prueba de voz (RF-TTS-003) | Lee la frase de la marca (o el título) con la velocidad y el tono actuales. Probar no elige la voz. Pausa la lectura en curso |
| Velocidad y tono (RF-TTS-006) | De 0,5x a 2,0x. Cambiar la velocidad pausa la lectura; el tono se oculta si el motor no lo admite |
| Fragmentos en otro idioma (RF-TTS-011) | Voz de ese idioma si está instalada; si no, la principal |

**Solo voces instaladas en el dispositivo.** Las voces en línea no se ofrecen ni se usan: enviarían el texto del libro a un servidor.

**Femenina o masculina:** Android no da ese dato, así que las voces se numeran y se distinguen escuchándolas.

**Verificado a mano:** cambiar la velocidad durante la lectura, elegir y probar voces, ajustes guardados tras cerrar la app a la fuerza, libros en latín, húngaro y finés sin voz, un libro en español con fragmentos en otros idiomas (comprobado en el registro del motor qué voz usa cada uno) y el final del libro, que detiene la lectura.
**Pruebas automáticas:** 18 unitarias y 9 instrumentadas, todas correctas. Lint sin errores.
**Sin verificar:** otros motores de voz (Samsung, por ejemplo), un teléfono real y el aviso de fallo del motor.

**Lección:** `TextToSpeech.setLanguage` con un idioma no instalado hace que el motor de Google lo descargue por su cuenta, y `isLanguageAvailable` lo da por disponible. Por eso `VoiceTester` mira las voces instaladas y no llama a `setLanguage` si falta el idioma.

## 8. Resultado de la etapa 4, segundo plano (2026-12-17, emulador API 37)
| Requisito | Cómo queda |
|---|---|
| Notificación y pantalla de bloqueo (RF-TTS-008) | Se añaden anterior y siguiente, de frase en frase como en el lector. También responden los botones multimedia de los auriculares |
| Otra app reproduce audio (RF-TTS-009) | La lectura se pausa y no se reanuda sola |
| Aviso breve, como el sonido de una notificación | **Decisión del usuario (2026-12-17), precisa RF-TTS-009:** no pausa la lectura; suena a la vez |
| Llamada (RF-TTS-009) | Se pausa al sonar y no se reanuda al colgar. Durante la llamada no se puede reanudar |
| Auriculares desconectados (RF-TTS-010) | Lo hace Readium: pausa con el aviso del sistema `ACTION_AUDIO_BECOMING_NOISY`. Solo revisado en su código |

**Verificado a mano:** anterior, siguiente y reanudar tocados en la notificación; los botones aparecen en la pantalla de bloqueo; notificación con sonido (sigue leyendo); llamada simulada (sonando, en curso y colgada), audio de YouTube Music y liberación del foco al pausar y al detener.
**Pruebas automáticas:** las unitarias, correctas; lint sin errores. No hay pruebas nuevas: el cambio depende del sistema de audio. Las instrumentadas no se ejecutaron.
**Sin verificar:** lo que exige un teléfono real; ver la sección 9.

**Lección:** el `AudioFocusManager` de Readium 3.4.0 no pausa en las pérdidas temporales del foco (llamadas) e ignora si se le deniega. Por eso `TtsController` lo desactiva y gestiona el foco. Al actualizar Readium, comprobar si ya está corregido.

## 9. Pruebas pendientes para el primer APK (teléfono real)
Pedidas por el usuario el 2026-12-17. El emulador no permite hacerlas.

**Resultado (usuario, 2026-12-17):** al desconectar los auriculares, la lectura se pausa. No indicó si eran de cable o Bluetooth; las dos primeras casillas quedan abiertas hasta saberlo.

- [ ] Desconectar los auriculares **de cable** mientras lee: se pausa y no suena por el altavoz (RF-TTS-010).
- [ ] Desconectar o apagar los auriculares **Bluetooth** mientras lee: igual (RF-TTS-010).
- [ ] Desconectar otro dispositivo Bluetooth que no reproduce la voz (un reloj, por ejemplo): sigue leyendo (RF-TTS-010).
- [ ] Notificación y pantalla de bloqueo: se ven y responden anterior, pausar o reanudar y siguiente (RF-TTS-008).
- [x] Botones de los auriculares: funcionan (probado por el usuario, 2026-12-17).
- [ ] Llamada real: se pausa y no se reanuda al colgar. Un mensaje con sonido no pausa (RF-TTS-009).
- [ ] Pestaña "Voz" con otro motor, como el de Samsung (RF-TTS-002/003).

## 10. Resultado de la etapa 5, temporizador (2026-12-17, emulador API 37)
| Requisito | Cómo queda |
|---|---|
| Dónde está (RF-TTS-007) | Botón de reloj en la fila de controles de voz. Con un temporizador activo cambia de color, y la hoja que abre (un menú hasta la 0.3.15; `08`, M-34) dice cuánto queda y permite quitarlo |
| Duración | 15, 30, 45 o 60 minutos; desde la 0.3.15, también otra, de 1 a 180 (`08`, M-33) |
| Final del capítulo | Se pausa al terminar el capítulo, con el siguiente ya preparado: al reanudar, empieza ahí |
| Al llegar al límite | Pausa, no detiene. El temporizador se quita solo |

**Propuestas aplicadas (revisables):**
- Duraciones fijas, sin escribir un número a mano. Cambiado por el usuario el 2026-12-23 (`08`, M-33).
- Solo cuenta el tiempo escuchado: en pausa o durante una llamada, el temporizador se detiene.
- Se conserva al saltar a otro capítulo o frase, y se quita al detener la lectura. No se recuerda para la próxima vez.

**Límite conocido:** un capítulo es un archivo del EPUB (D-TTS-6). Si un libro reúne varios capítulos en un archivo, se pausa al final del archivo; si divide un capítulo en varios, al final de la primera parte.

**Verificado a mano:** 15 minutos reales con la pantalla apagada (se pausó a los 904 s), final del capítulo, avanzar de capítulo en pausa (no gasta el temporizador), salto por el índice y detener.
**Pruebas automáticas:** las unitarias, con tres nuevas (`SleepTimerTest`), correctas; lint sin errores. Las instrumentadas no se ejecutaron.
**Sin verificar:** las duraciones de 30, 45 y 60 minutos (misma lógica) y un teléfono real.
