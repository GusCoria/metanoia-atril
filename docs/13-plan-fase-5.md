# Fase 5: diccionario sin conexión

Base: RF-DIC-001 a 007 y RF-SEL-001 (`01`), con los ajustes de `03`, §3 y §4. Maqueta: `diseno/atril-aves.html`, sección «Diccionario».
**Estado:** pantallas y decisiones D-1 a D-8 aprobadas (usuario, 2026-12-27). La D-3 se aprobó con un dato mío equivocado; con el dato corregido, el usuario la mantuvo el mismo día.
**Cambio pedido el mismo día:** solo definiciones, sin traducciones. El plan está en «Cambio propuesto: solo definiciones», al final, **aprobado el 2026-12-28**: solo definiciones ahora; la traducción se decidirá después de probarlas. Afecta a RF-DIC-006 y RF-DIC-007 y a D-2, D-5, D-6, D-7 y D-8.

## Ya decidido

| Tema | Decisión | Dónde |
|---|---|---|
| Formato | StarDict ahora; DSL en la Fase 8 | `03`, §3 y §8 |
| Origen | Desde un archivo tuyo. Atril no trae ni descarga diccionarios y sigue sin permiso de Internet | `03`, §3 |
| Dónde se guarda | Copia dentro de Atril, con un índice SQLite. Sustituye a la ubicación elegible de RF-DIC-004 | `03`, §3 |
| Varios diccionarios | Varios por par de idiomas, uno activo por par; no se mezclan resultados. *Cambia: D-9* | RF-DIC-006 |
| Qué se busca | Hasta tres palabras. Para una frase, «Otra app», que ya existe. *Cambia: D-17, sin límite* | `03`, §4 |
| El botón | «Diccionario», la séptima acción al seleccionar: filas de 4 y 3. Sin «Poner marca», 3 y 3 | `08`, M-3 |
| El panel | Hoja inferior que se puede ampliar, sin perder la página ni la selección. No inventa definiciones | RF-DIC-007 |

## Lo que encontré al preparar el plan

- **Hay diccionarios en ZIP listos para usar.** WikDict publica en su página StarDict en ZIP, gratis y con licencia CC BY-SA: inglés → español (4 MB), español → inglés (1 MB) y otros 41 con español en uno u otro sentido, renovados en noviembre de 2026.
- **FreeDict los publica solo en `.tar.xz`**, que Android no sabe abrir por sí mismo. Inglés → español tiene 68 800 palabras.
- **Los de WikDict no traen plurales ni conjugaciones** (comprobado con los archivos reales, 2026-12-27). Lo había leído en el código de su generador, pero el publicado no lleva archivo de sinónimos: «houses», «was» o «children» no están. En dos párrafos de *Alicia*, 28 de 134 palabras distintas se quedan sin resultado; unas reglas sencillas de inglés recuperan 15, y las otras son irregulares (was, had, took, feet) o compuestas.
- **No traen ejemplos.** Traen pronunciación, categoría, género, traducciones y una aclaración por sentido. El panel enseñará lo que cada diccionario tenga.
- **El par de idiomas suele ir en el nombre** («en-es»), pero el formato no tiene un campo para él.

## Decisiones (aprobadas, usuario, 2026-12-27)

| # | Tema | Propuesta | Alternativa |
|---|---|---|---|
| D-1 | **Qué archivo se elige** | Un ZIP con el diccionario dentro. Con otro tipo, un aviso dice por qué no sirve. | Aceptar también `.tar.xz`: una biblioteca más (XZ for Java) y un lector de TAR, para diccionarios que, por fechas e idiomas, parecen en buena parte los mismos de WikDict. |
| D-2 | **Idiomas** *(cambia: D-11)* | Atril los lee del nombre y los enseña antes de instalar; puedes cambiarlos. Si no los encuentra, los eliges tú. | Preguntarlos siempre. |
| D-3 | **Plurales y conjugaciones** | Solo las que traiga el diccionario. Si la palabra no está, el panel lo dice y queda «Otra app». Con los de WikDict pasa con una de cada cinco palabras. | Que Atril probara la forma básica con reglas de inglés: **descartado por el usuario**, porque para eso ya está «Otra app». |
| D-4 | **Más de tres palabras** *(cambia: D-17)* | El botón sigue en su sitio y el panel ofrece «Otra app». Si apareciera y desapareciera, los demás botones se moverían al arrastrar la selección. | Ocultarlo. |
| D-5 | **Cuál se consulta** *(cambia: D-10)* | El activo del idioma del libro. Si hay más de uno (al español y al francés, por ejemplo), se cambia con botones en el panel, y Atril recuerda el último para ese idioma. También salen los demás, porque muchos EPUB dicen mal su idioma. | Elegirlo en Ajustes. |
| D-6 | **Activar** *(cambia: D-9)* | Un círculo para elegir uno por par, en lugar de los interruptores de la maqueta anterior: siempre hay uno activo. Al eliminar el activo, pasa a serlo el más reciente del par. | Interruptores. |
| D-7 | **Copias de seguridad** *(cambia: D-15)* | Solo la lista: nombre, idiomas y cuál está activo. Al restaurar en otro teléfono salen con «Falta el archivo» y se instalan otra vez. No quita los que ya haya. | Incluir los archivos: copias más grandes para algo que se vuelve a conseguir. |
| D-8 | **Dónde conseguirlos** *(cambia: D-14)* | Una fila que abre wikdict.com en el navegador, como los enlaces de «Contacto». Atril sigue sin Internet. | No mencionar ninguna página. |

**Para probar** se descargaron, con permiso del usuario (2026-12-27), los de WikDict inglés → español (68 702 entradas) y español → inglés (22 129). No entran en el repositorio ni en la app.

## Diferencias con la especificación

- **RF-DIC-006, «ambas direcciones»:** un archivo StarDict solo se busca en un sentido. Para inglés ↔ español se instalan dos.
- **RF-DIC-003, «Actualizar»:** es instalar un archivo más nuevo. Si ya hay uno con el mismo nombre e idiomas, pregunta si lo cambia.
- **RF-DIC-005, dañado:** se comprueba al instalar y, si más tarde no se puede leer, sale como «Falta el archivo», con su registro.

## Cómo se hará

- **Lector de StarDict propio,** sin biblioteca nueva. `03`, §6 contaba con una existente; la que encontré para Java, `stardict4j`, es GPL-3 y obligaría a publicar Atril con esa licencia. El formato son tres o cuatro archivos sencillos, y ZIP y gzip ya los trae Java.
- **Un archivo SQLite por diccionario,** en `files/dictionaries/`, aparte de la base de Atril. Así no hay migración, las copias de seguridad no crecen y eliminar un diccionario es borrar un archivo. La lista y el activo van en los ajustes.
- **Al instalar:** comprueba el espacio, copia, lee y verifica que el número de palabras y los tamaños sean los que declara. Se escribe en un archivo temporal y solo al final recibe su nombre: cancelar o fallar no deja nada a medias.
- **El ZIP no es fiable:** no se usan sus rutas, se limita lo que puede ocupar y del contenido solo se conserva el formato básico (negrita, cursiva, listas). Sin imágenes, enlaces ni código.
- **Al buscar:** sin distinguir mayúsculas, sin los signos de alrededor («peeped,») y con el mismo apóstrofo. Los acentos sí cuentan. Se enseñan todas las entradas con esa palabra.
- **El panel** es la hoja que ya usa el lector (`ReaderSheet`), lateral en horizontal, con la garza.

## Etapas

| Etapa | Contenido |
|---|---|
| 1 | **Instalar y administrar:** Ajustes › Diccionarios, con instalar, activar, cambiar por uno más nuevo, eliminar y la lista en las copias. Con diccionarios reales se mide cuánto tarda y cuánto ocupa. APK. |
| 2 | **Consultar en el lector:** el botón, el panel y sus casos (no está, más de tres palabras, sin diccionario). APK. |
| 3 | **Solo definiciones (hecha en la 0.3.46):** ver el final. APK. |
| 3 b | **Cuándo sale «Diccionario» (hecha en la 0.3.48; pruebas 243 a 246 pasadas en el teléfono, usuario, 2026-12-28):** D-17, al final. APK. |
| 4 (antes 3) | **Cierre (hecho en la 0.3.49 y la 0.3.50; pruebas 247 a 250 pasadas en el teléfono, usuario, 2026-12-28):** TalkBack y las siglas, al final. Falta decidir si se sube. |

### Etapa 1, hecha (0.3.44; pruebas 215 a 221 pasadas en el teléfono, usuario, 2026-12-27)

- `data/dictionary/`: `StarDict.kt` (extrae y lee el formato), `Dictionary.kt` (la lista: uno en uso por par, cambiar, unir con la de una copia) y `DictionaryStore.kt` (instala, elige y elimina). Pantalla: `DictionariesScreen.kt`.
- Medido en el emulador de Android 10: el de inglés → español (68 702 palabras) se instala en unos 7,5 s, con avance y «Cancelar», y ocupa 21 MB; el de español → inglés ocupa 4,7 MB.
- El nombre es el que trae el archivo («English-español FreeDict+WikDict dictionary»), más largo que el de la maqueta.
- Restaurar una copia añade los diccionarios que falten y no cambia cuál se usa aquí. Deshacerla conserva los instalados después.
- El límite de tamaño es el espacio libre: siempre deja 50 MB.
- Los que terminan en `.tar.xz` y los ZIP con varios diccionarios no se abren; el aviso dice por qué.

### Etapa 2, hecha (0.3.45; pruebas 222 a 231 pasadas en el teléfono, 2026-12-27)

- `data/dictionary/DictionaryEntry.kt` busca y separa las partes de una entrada; `ui/reader/DictionaryEntryLines.kt` las convierte en renglones; `DictionaryPanel.kt` y `DictionaryViewModel.kt` son el panel. El botón está en `SelectionSheet.kt`.
- **Orden de cada sentido:** la traducción y, debajo y más pequeña, la aclaración. Es el orden de la maqueta; los de WikDict traen primero la aclaración. Los diccionarios con otra estructura se enseñan en su orden, con el formato básico. Leídas las 90 831 entradas de los dos de WikDict, no se pierde texto en ninguna.
- **jsoup 1.23.2** lee el HTML de las entradas. No es una dependencia nueva en la app: Readium ya la incluye en esa versión. Se declara para no depender de que Readium la siga trayendo; al actualizar Readium, poner la misma.
- **El panel va en su propia ventana.** Android dibuja los tiradores de la selección por encima de la app y tapaban las definiciones. La selección sigue al cerrarlo; mientras está abierto no se puede arrastrar.
- **El último diccionario** se recuerda por idioma del libro (`dictionary_last_pairs`), y va en las copias con los demás ajustes.
- **Archivo dañado:** el panel lo dice y Atril borra ese archivo, que ya no sirve. En Ajustes queda «Falta el archivo», y tocándolo se instala otra vez.
- **Letra grande:** la hoja de acciones usa menos columnas y, con dos, el icono va al lado, para no partir palabras; el panel abre más alto. En horizontal con letra al 200 %, la hoja de acciones aún puede tapar la selección: no cabe de otra forma.

## Cambio propuesto: solo definiciones (aprobado el 2026-12-28)

### Estado: hecha (0.3.46; pruebas 232 a 242 pasadas en el teléfono, usuario, 2026-12-28)

Medido con los archivos reales en el emulador de Android 17, con la versión de depuración. Desde la pantalla, con todo el proceso, tardan menos de medio minuto y unos 40 segundos:

| | Español | Inglés |
|---|---|---|
| Escribirlo, antes y ahora | 107 s → 14 s | 110 s → 23 s |
| Ocupa, antes y ahora | 79 MB → 60 MB | 220 MB → 103 MB |
| Palabras que faltan en dos párrafos | 2 de 88 (*Quijote*) | 1 de 135 (*Alicia*; con WikDict, 28 de 134) |

- Las entradas se guardan comprimidas en bloques de 32 KB y el índice se escribe en orden, con muchas filas por orden de SQLite. Un diccionario de definiciones instalado con la 0.3.45 hay que instalarlo otra vez; el panel lo dice.
- Leídas las 967 207 entradas de los dos: no se pierde texto en ninguna.
- **D-16, matiz:** si en el libro la palabra va en minúscula, los nombres propios quedan al final: en «children», «child» antes que el apellido «Children».
- «Conseguir diccionarios» abre `reader-dict.com/es/list`, que reúne los de todos los idiomas.
- **Los avisos crecen lo que necesiten:** en una pantalla corta, «Usar el de español en este libro» quedaba escondido bajo el pie. Las definiciones siguen a media pantalla.
- **Comprobado a mano** en Android 10, actualizando desde la 0.3.45: instalar, avisos, «Ya no se usan», idioma por libro, libro sin idioma, «Buscar en inglés», tema oscuro, horizontal y letra al 200 %. En Android 17, instalar y buscar. Sin comprobar: TalkBack (etapa 4).
- **Límites del diccionario, no de Atril:** si a Wiktionary le falta apuntar una forma, no se llega a la palabra: «brazos» da solo «protectores, valedores» y no lleva a «brazo». Contando solo plurales, 486 entradas de español parecen el plural de otra y no la enlazan; muchas no lo son («antes», «Andrés»). Con otras formas no se ha contado. Y con D-16, en «was» o «feet» sale primero su propia entrada, de un uso raro, y debajo «be» o «foot».


**Decidido por el usuario:** el diccionario da solo definiciones, en el idioma del libro. El panel deja de enseñar traducciones; para traducir está «Otra app», que no se mueve. Los de traducción ya instalados no se borran sin preguntar.

**El resto lo propuso Claude y el usuario lo aprobó con las pantallas.** Pantallas: `diseno/atril-aves.html`, «Diccionario».

### Propuestas

| # | Tema | Propuesta | Alternativa |
|---|---|---|---|
| D-9 | **Regla de RF-DIC-006** (cambia D-6) | Varios diccionarios por **idioma** y uno en uso por idioma, con el mismo círculo. Sigue sin mezclar resultados. | — |
| D-10 | **Cuál se consulta** (cambia D-5) | El del idioma del libro. El idioma se ve abajo, junto al nombre del diccionario; al tocarlo se cambia **solo para ese libro**, y se recuerda. Si la palabra no está, «Buscar en inglés» la busca una vez en otro idioma, sin cambiar nada más. | Botones arriba, recordados por idioma, como en la 0.3.45: un solo libro mal etiquetado cambiaría todos los de ese idioma. |
| D-11 | **Instalar** (cambia D-2) | Un solo idioma, leído del nombre del archivo («dict-es-es.zip»). Si no lo dice, lo eliges tú. | — |
| D-12 | **Elegir uno de traducción** | Si el nombre lleva dos idiomas distintos, avisa. Deja seguir con «Sí da definiciones», porque el nombre puede engañar: «pt-br» es portugués de Brasil y se leería «de portugués a bretón». | No dejar instalarlo. |
| D-13 | **Los de traducción que ya tienes** | Pasan a un apartado, «Ya no se usan», con lo que ocupan. El panel no los consulta. Se eliminan de uno en uno o con «Eliminar los dos», que pregunta antes. | Preguntar al abrir Atril: interrumpe por algo que no urge. |
| D-14 | **De dónde salen** (cambia D-8) | «Conseguir diccionarios» abre reader-dict.com, que los da en ZIP. Atril no necesita nada nuevo para abrirlos. | Wiktionary StarDict, con ejemplos, pero en `.tar.zst`: ver «Formatos». |
| D-15 | **Copias** (cambia D-7) | Igual que ahora, solo la lista. Al restaurar una copia antigua, los de traducción no se añaden: llegarían sin archivo y ya no se usan. | Añadirlos a «Ya no se usan». |
| D-16 | **Orden de las entradas** | Primero la palabra tal como está en el libro y después aquellas de las que es una forma: en «left», primero «left» y luego «leave». Hoy salen por orden alfabético. | Dejarlo como está. |

### Si el libro dice mal su idioma

Atril usa el idioma que declara el EPUB («es-MX» cuenta como «es»). No lo adivina ni corrige el archivo.

| Caso | Qué pasa |
|---|---|
| Dice inglés, es español y tienes los dos | Busca en el de inglés. Lo normal es que la palabra no esté; puede salir una que se escriba igual en los dos idiomas. Tocas «Inglés», abajo, eliges «Español» y queda para ese libro. |
| Dice inglés, es español y solo tienes el de español | Dice que falta el de inglés y ofrece «Usar el de español en este libro». |
| No dice ninguno | Se usa el idioma del teléfono, como ya hace la voz. |

La elección se guarda en los ajustes con la huella del archivo del libro: sin tocar la base de datos, y sirve también tras restaurar una copia. No cambia la voz, que sigue con el idioma del EPUB (RF-TTS-002).

### De dónde salen los diccionarios

Todos vienen de Wiktionary, con licencia CC BY-SA. Consultado el 2026-12-27 en sus páginas y en el código que los genera, sin descargar ninguno.

| | reader.dict | Wiktionary StarDict (xxyzz) | Vuizur |
|---|---|---|---|
| Español | **ZIP, 14 MB** (13 sin etimologías) | `.tar.zst`, 24 MB | No tiene |
| Inglés | **ZIP, 65 MB** (53 sin etimologías) | `.tar.zst`, 141 MB | `.tar.gz`, 22 MB |
| Palabras, español | 2 069 104, contando las formas | 143 939 y 1 111 619 formas | — |
| Palabras, inglés | 1 495 057, contando las formas | 812 474 y 1 105 849 formas | Sin comprobar |
| Pronunciación, categoría y sinónimos | Sí | Sí | Sin comprobar |
| **Ejemplos** | **No** | Sí, el más corto de cada sentido | Sin comprobar |
| Última versión | 25 de diciembre de 2026 | 15 de diciembre de 2026 | Mayo de 2023 |

**Recomendación:** reader.dict, la versión «Sin etimologías». Está en español, es gratis para un solo idioma (los de traducción son de pago) y Atril ya abre ZIP. Lo que se pierde son los ejemplos.

### Formatos y bibliotecas

| Formato | Qué hace falta |
|---|---|
| ZIP | Nada: es lo que Atril abre hoy. |
| `.tar.gz` | Un lector de TAR propio, pequeño. gzip ya lo trae Java. Sin biblioteca. Solo serviría para el de Vuizur, que es de 2023 y no tiene español: no compensa. |
| `.tar.zst` | El mismo lector de TAR y **una biblioteca nueva**: Android 10 no trae Zstandard. Recomendaría `zstd-jni` (BSD-2, con versión de este mes, menos de 1 MB). También está `zstd-kmp`, de Square (Apache-2.0, algo más de 1 MB). `aircompressor` queda fuera: pide Java 22. |

**Propuesta:** seguir solo con ZIP. Si al probarlos echas en falta los ejemplos, se añade `.tar.zst` en una etapa aparte. Mientras tanto, un `.tar.zst` se puede convertir en ZIP en un ordenador.

### Qué falta medir con los archivos reales

Va antes de programar las pantallas, porque puede cambiar cómo se guardan.

- **Cuánto ocupan, instalados y mientras se instalan.** Hoy las entradas se guardan sin comprimir: el de WikDict pasó de 4 a 21 MB. Con esa proporción serían unos 65 MB el de español y 265 el de inglés. Es solo una cuenta.
- **Cuánto tardan.** 68 702 palabras tardaron 7,5 s en el emulador. Con esa proporción, unos 4 minutos el de español, que trae más formas, y 3 el de inglés.
- **Si traen lo que falta hoy:** «fearfully», «houses», «was», «children» y «feet». «fearfully» tiene página en Wiktionary, pero hay que verlo en el archivo. Se repiten también los dos párrafos de *Alicia*, donde ahora faltan 28 de 134 palabras, y se hace lo mismo con dos en español.
- **Si se leen todas las entradas** sin perder texto y se ven bien, sobre todo las listas dentro de listas (a, b, c).
- **Cuánto tarda en salir una palabra.**

**Límite propuesto:** si el de inglés pasa de un minuto o de 150 MB, antes de seguir se guardan las entradas comprimidas y se escribe el índice ya ordenado.

**Para probar:** reader.dict pide a los programas que no descarguen sus ZIP (`robots.txt`), así que los baja el usuario desde el navegador: `dict-es-es-noetym.zip` y `dict-en-en-noetym.zip`. No entran en el repositorio ni en la app.

### Cómo se haría

- **Sin cambiar los datos guardados.** Un diccionario de definiciones es el que tiene el mismo idioma en los dos lados del par: «es-es». La regla de uno en uso por par ya sirve así, y los de traducción se reconocen porque son distintos.
- **El panel** ya enseña las formas («Buscaste «peeped»») y lee el formato de reader.dict, según su código. Se ajustan las listas dentro de listas y la categoría, y se quita lo que solo servía para traducciones.
- **Límite:** si el nombre no dice los idiomas con códigos, Atril no puede saber si un diccionario traduce; al instalarlo, lo recuerda.

| Paso | Contenido |
|---|---|
| 1 | Medir con los archivos reales y, si hace falta, cambiar cómo se guardan. |
| 2 | Ajustes › Diccionarios por idioma, instalar con un idioma, aviso y «Ya no se usan». |
| 3 | Panel: solo definiciones, idioma por libro y sus casos. Pruebas y APK. |

### Diferencias con la especificación

- **RF-DIC-006:** por idioma en lugar de por par. Queda sin uso «permitir ambas direcciones».
- **RF-DIC-007:** ya no se muestran «traducciones y equivalencias». El resto sigue: todos los sentidos, la categoría y los ejemplos que traiga el diccionario.
- **RF-DIC-003:** se consulta el idioma de cada uno, no el par.

## Cuándo sale «Diccionario» (D-17, aprobada por el usuario el 2026-12-28; 0.3.48)

| Selección | Botón |
|---|---|
| Una palabra | Siempre: si no está, el panel lo dice; sin diccionario, ofrece instalar uno |
| Dos o más | Solo si la expresión, o una forma suya, está en un diccionario en uso, de cualquier idioma: «give up», «gave up», «a pesar de», «once upon a time» |

- **Cambia D-4.** El botón se dejaba fijo para que los demás no se movieran al ajustar la selección, pero la hoja ya se esconde mientras se arrastra.
- **Vale cualquier idioma instalado** para no perder «Buscar en inglés» con una expresión inglesa en un libro en español.
- **La hoja espera a saberlo** antes de salir, y sigue el texto seleccionado, no solo la zona que ocupa: una expresión partida entre dos líneas puede cambiar sin que cambie la zona.
- El aviso «Hasta tres palabras» ya no existe. Los verbos separados («put it off») no se encuentran, por D-3.
- **Sin límite de palabras.** La 0.3.47 aún tenía el de tres (`03`, §4); el usuario lo quitó el mismo día. Como el botón solo sale si la expresión está, el límite ya no evitaba nada y dejaba fuera 12 222 entradas en inglés y 1638 en español («dar el brazo a torcer»).
- **Límite del diccionario:** de las expresiones largas en español casi no trae formas: están como en el diccionario («dar»), no siempre conjugadas («dio»).

**Descartado por el usuario (2026-12-28):** incluir los diccionarios en la app. La licencia lo permite citando la fuente ([reader.dict](https://www.reader-dict.com/en)), pero el APK pasaría de 8 a unos 74 MB.

## Revisión con TalkBack (0.3.49, 2026-12-28)

Hecha en Android 17 con TalkBack 17 y los dos diccionarios instalados. Sin cambios a la vista, salvo el último punto.

| Antes | Ahora |
|---|---|
| Al seleccionar no decía que habían salido los botones | «Acciones para el texto» |
| El panel se presentaba como «Atril» y empezaba por «Cerrar» | «Diccionario», y empieza por la palabra |
| Cada acepción eran dos paradas, y los sinónimos tenían una muda | Una sola: «1. Intranquilo, inseguro…» |
| Al cambiar de idioma no decía que la palabra no estaba | «No está en este diccionario» |
| Las definiciones no decían su idioma | Van marcadas, para que se lean con la voz de ese idioma |
| En Ajustes, «Español» e «Inglés» eran texto suelto | Encabezados, para saltar de uno a otro |
| Al cambiar de idioma con la lista bajada, la definición nueva empezaba por la mitad (lo ve cualquiera) | Empieza por la palabra |

- Ya estaban bien: las opciones de un diccionario, eliminar, instalar con su progreso, el menú de idioma y los avisos sin diccionario o sin el del idioma del libro. Al cerrar el panel, el foco vuelve a «Diccionario».
- **Límite de TalkBack:** la primera selección tras abrir un libro puede no anunciarse; las siguientes, sí.
- **Sin comprobar con TalkBack:** el panel solo con diccionarios de traducción, «Ya no se usan» y Android 10, cuya imagen no lo trae. Qué voz suena en inglés depende de las que tenga el teléfono (prueba 248).
- **Visto en Android 10, sin corregir:** al abrir el menú de idioma vuelven las barras del sistema.

## Las siglas, al final (0.3.50, aprobado el 2026-12-28)

Otro matiz de D-16. Con la palabra en mayúscula al empezar frase («No», «It»), en inglés salían primero las siglas («NO», «IT»). Ahora van al final, salvo que en el libro la palabra esté entera en mayúsculas («US», «WHO»): entonces todo sigue como estaba. Con la palabra en minúscula ya iban al final, mezcladas con los nombres propios; ahora van detrás de ellos. Una letra sola («I», «A») no cuenta como siglas.

- Los nombres propios siguen delante cuando la palabra va en mayúscula: con «So» al empezar una frase, primero «So», un pueblo de Laos, y luego «so». La palabra sola no dice si es un nombre o el principio de una frase; habría que mirar el texto de delante. No está pedido.
- Si un capítulo empieza con palabras enteras en mayúsculas («NO MAN…»), las siglas salen primero.

## Fuera de esta fase

DSL (Fase 8), sonidos e imágenes de un diccionario, buscar una palabra a mano desde Ajustes, guardar palabras y crear una nota con la definición. Nada de esto está pedido.

## Fuentes

[Formato StarDict](https://stardict-4.sourceforge.net/StarDictFileFormat) · [Descargas de WikDict](https://www.wikdict.com/page/download) y [su generador](https://github.com/karlb/wikdict-gen) · [Descargas de FreeDict](https://freedict.org/downloads/) · [stardict4j](https://github.com/eb4j/stardict4j)

Del cambio propuesto: [reader.dict, español](https://www.reader-dict.com/es/download/es) e [inglés](https://www.reader-dict.com/es/download/en), y [su generador](https://github.com/reader-dict/monolingual) · [Wiktionary StarDict](https://xxyzz.github.io/wiktionary_stardict/) y [su generador](https://github.com/xxyzz/wiktionary_stardict) · [Vuizur](https://github.com/Vuizur/Wiktionary-Dictionaries) · [zstd-jni](https://github.com/luben/zstd-jni) · [zstd-kmp](https://github.com/square/zstd-kmp) · [aircompressor](https://github.com/airlift/aircompressor)
