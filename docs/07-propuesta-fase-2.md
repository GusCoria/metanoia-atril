# Propuesta de la Fase 2: lectura en voz alta (TTS) (2026-12-17)

**Estado: dependencias y permisos de las secciones 1 y 2 aprobados por el usuario (2026-12-17).** Etapa 1 (prototipo) hecha; ver sección 5. Requisitos: RF-TTS-001 a 011 (`01`, §9). Decisiones técnicas previas: D-TTS-1 a 8 (`02`, §2).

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
- **Unidad de lectura:** Readium divide por **frases** y RF-TTS-004/005 pide **párrafos**. Hay que configurar el tokenizador (etapa 2).
- **Notificación:** solo muestra pausar; faltan retroceder y avanzar (RF-TTS-008, etapa 4).
- **Fallos de voz:** idioma sin voz instalada y prueba de voz (etapa 3).
