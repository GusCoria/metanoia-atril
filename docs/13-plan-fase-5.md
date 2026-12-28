# Fase 5: diccionario sin conexión

Base: RF-DIC-001 a 007 y RF-SEL-001 (`01`), con los ajustes de `03`, §3 y §4. Maqueta: `diseno/atril-aves.html`, sección «Diccionario».
**Estado:** pantallas y decisiones D-1 a D-8 aprobadas (usuario, 2026-12-27). La D-3 se aprobó con un dato mío equivocado; con el dato corregido, el usuario la mantuvo el mismo día.

## Ya decidido

| Tema | Decisión | Dónde |
|---|---|---|
| Formato | StarDict ahora; DSL en la Fase 8 | `03`, §3 y §8 |
| Origen | Desde un archivo tuyo. Atril no trae ni descarga diccionarios y sigue sin permiso de Internet | `03`, §3 |
| Dónde se guarda | Copia dentro de Atril, con un índice SQLite. Sustituye a la ubicación elegible de RF-DIC-004 | `03`, §3 |
| Varios diccionarios | Varios por par de idiomas, uno activo por par; no se mezclan resultados | RF-DIC-006 |
| Qué se busca | Hasta tres palabras. Para una frase, «Otra app», que ya existe | `03`, §4 |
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
| D-2 | **Idiomas** | Atril los lee del nombre y los enseña antes de instalar; puedes cambiarlos. Si no los encuentra, los eliges tú. | Preguntarlos siempre. |
| D-3 | **Plurales y conjugaciones** | Solo las que traiga el diccionario. Si la palabra no está, el panel lo dice y queda «Otra app». Con los de WikDict pasa con una de cada cinco palabras. | Que Atril probara la forma básica con reglas de inglés: **descartado por el usuario**, porque para eso ya está «Otra app». |
| D-4 | **Más de tres palabras** | El botón sigue en su sitio y el panel ofrece «Otra app». Si apareciera y desapareciera, los demás botones se moverían al arrastrar la selección. | Ocultarlo. |
| D-5 | **Cuál se consulta** | El activo del idioma del libro. Si hay más de uno (al español y al francés, por ejemplo), se cambia con botones en el panel, y Atril recuerda el último para ese idioma. También salen los demás, porque muchos EPUB dicen mal su idioma. | Elegirlo en Ajustes. |
| D-6 | **Activar** | Un círculo para elegir uno por par, en lugar de los interruptores de la maqueta anterior: siempre hay uno activo. Al eliminar el activo, pasa a serlo el más reciente del par. | Interruptores. |
| D-7 | **Copias de seguridad** | Solo la lista: nombre, idiomas y cuál está activo. Al restaurar en otro teléfono salen con «Falta el archivo» y se instalan otra vez. No quita los que ya haya. | Incluir los archivos: copias más grandes para algo que se vuelve a conseguir. |
| D-8 | **Dónde conseguirlos** | Una fila que abre wikdict.com en el navegador, como los enlaces de «Contacto». Atril sigue sin Internet. | No mencionar ninguna página. |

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
| 3 | **Cierre:** Android 10 y 17, letra al 200 %, TalkBack, documentación, commit y, si lo apruebas, subirlo. |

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

## Fuera de esta fase

DSL (Fase 8), sonidos e imágenes de un diccionario, buscar una palabra a mano desde Ajustes, guardar palabras y crear una nota con la definición. Nada de esto está pedido.

## Fuentes

[Formato StarDict](https://stardict-4.sourceforge.net/StarDictFileFormat) · [Descargas de WikDict](https://www.wikdict.com/page/download) y [su generador](https://github.com/karlb/wikdict-gen) · [Descargas de FreeDict](https://freedict.org/downloads/) · [stardict4j](https://github.com/eb4j/stardict4j)
