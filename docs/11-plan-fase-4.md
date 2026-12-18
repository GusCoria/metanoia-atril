# Plan de la Fase 4: biblioteca completa (2026-12-18)

Hoja de ruta (`03 §8`): colecciones, filtros, duplicados, eliminación y reimportación. La marca de terminado y «Empezar a leer de nuevo» ya están hechas (`08`, «Libros terminados»). La cuadrícula y la lista también (RF-BIB-001).

## Etapas
| # | Etapa | Requisitos | Estado |
|---|---|---|---|
| 1 | **Ordenar la biblioteca** (y filtro por estado) | RF-BIB-003, parte de RF-BIB-005 | Hecha (2026-12-18) |
| 2 | Búsqueda y filtros combinables | RF-BIB-004, RF-BIB-005 | Propuesta |
| 3 | Favoritos (corazón sobre la portada) | RF-BIB-002 | Propuesta |
| 4 | Colecciones | RF-BIB-006 | Propuesta |
| 5 | Eliminar un libro y reimportarlo | RF-IMP-006, RF-NOT-017/018 (ver `10`, final) | Propuesta |
| 6 | Duplicados: «Sustituir» y recuperar anotaciones | RF-IMP-005 | Propuesta. Es la etapa más arriesgada |

**Propuesta de orden:** de menor a mayor riesgo. Las etapas 1 a 4 no cambian datos existentes. La 5 y la 6 tocan notas y resaltados, y cada una tendrá su propio plan antes de empezar.

## Etapa 1: ordenar

**Confirmado (RF-BIB-003):** se puede ordenar por fecha de incorporación, título, autor y última lectura, cada criterio en orden ascendente o descendente. Se conserva la última elección.

**Hoy:** el orden es fijo. Los terminados van al final; el resto, del último leído al más antiguo, y los que nunca se abrieron, por fecha de incorporación (`BookDao.observeAll`).

### Decisiones por aprobar
| # | Tema | Propuesta |
|---|---|---|
| O-1 | **Dónde** | Un botón «Ordenar» en la barra de la biblioteca, junto al de cuadrícula y lista. Abre un menú con los cuatro criterios; el elegido lleva una flecha ↑ o ↓. Tocar el criterio ya elegido invierte el sentido. |
| O-2 | **Orden inicial** | Última lectura, descendente: el que ves hoy. |
| O-3 | **Terminados al final** (aprobado en `08`) | **Opción A (recomendada):** solo con «Última lectura»; con título, autor o fecha se mezclan con el resto, porque un orden alfabético con huecos confunde. **Opción B:** siempre al final, con cualquier criterio. El filtro por estado de la etapa 2 permitirá ocultarlos. |
| O-4 | **Libros sin abrir en «Última lectura»** | Siempre al final (subiendo o bajando), entre ellos del más reciente al más antiguo. |
| O-5 | **Autor** | Por el primer autor, tal como viene en el EPUB («Fiódor Dostoyevski» va en la F). Ordenar por apellido requiere leer otro dato del EPUB (`file-as`) y volver a leer los libros ya importados: queda como propuesta para después. Los libros sin autor, al final. |
| O-6 | **Alfabético** | Con las reglas del español: sin distinguir mayúsculas, con los acentos detrás de la letra base y la «ñ» después de la «n». No se saltan artículos («El idiota» va en la E). Con el mismo título o autor, desempata el título y luego la fecha de incorporación. |

### Cómo se hará
- La elección se guarda en `LibrarySettings` (DataStore), igual que la vista de cuadrícula o lista.
- El orden se aplica en el ViewModel con `java.text.Collator` en español. SQLite no ordena bien los acentos ni la «ñ», y una biblioteca personal es pequeña. No hace falta ninguna dependencia nueva ni cambiar la base de datos.
- Pruebas unitarias de la función que ordena: los cuatro criterios en los dos sentidos, acentos y «ñ», libros sin autor y sin abrir, y los terminados según O-3.
- Verificación en el emulador con tus libros: cambiar el orden y comprobar que se recuerda al cerrar la app.

### Resultado (2026-12-18)
Aprobadas O-1..O-6, con la opción A en O-3 (terminados al final solo con «Última lectura»).

**Adelantado de la etapa 2, a petición del usuario:** filtro por estado. Tres chips bajo la barra: «Sin empezar», «En progreso» y «Terminados». Se elige uno a la vez y tocar el activo lo quita. Un libro reiniciado con «Empezar a leer de nuevo» cuenta como sin empezar. **Propuesta aplicada (revisable):** el filtro no se guarda al cerrar la app, para que un filtro olvidado no haga creer que faltan libros. Se combinará con autor, idioma y editorial en la etapa 2.

**Detalle no previsto:** al elegir un criterio nuevo, título y autor empiezan de la A a la Z, y las fechas por la más reciente. El aviso de «Marcar como terminado» ya no dice «al final de la biblioteca», porque eso solo pasa con «Última lectura».

**Código:** `data/book/LibraryOrder.kt` (ordena y filtra), `LibrarySettings` (guarda el orden), `LibraryViewModel` y `LibraryScreen`.

**Verificación:** 6 pruebas unitarias nuevas (`LibraryOrderTest`: los cuatro criterios en los dos sentidos, acentos y «ñ», sin autor, sin abrir, terminados y filtros); todas las demás siguen pasando; lint sin errores. En el emulador, con tus libros: menú y flecha, orden por título recordado tras cerrar la app, filtro «En progreso», «Última lectura» con el terminado al final, en cuadrícula y en lista.
**Sin probar:** TalkBack (el menú anuncia el sentido del criterio elegido) y un teléfono real.
