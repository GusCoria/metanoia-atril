# Diseño aprobado de Atril (2026-12-17)

La maqueta `atril-aves.html` es la referencia visual. Donde la maqueta y la especificación funcional no coincidan, manda la especificación y hay que avisar antes de programar. **Los cambios aprobados después sobre la maqueta están en `../08-diseno.md` y prevalecen.** Las cifras, los nombres de diccionarios y los libros de la maqueta son ejemplos.

## Temas

Tinta azul es el tema inicial.

| Tema | Fondo | Tinta | Acento |
|---|---|---|---|
| Tinta azul | #FBF7EE | #1F2733 | #24476B |
| Tinta azul noche | #14191F | #E6E0D2 | #8FB4D9 |
| Lacre | #FAF5EA | #2B2622 | #8C2F26 |
| Lacre noche | #1C1815 | #EADFCB | #E5917A |
| Nogal | #F5EFE3 | #2E2418 | #7A4E24 |
| Nogal noche | #1A1510 | #E9DCC3 | #D9A25F |
| Claro | #FFFFFF | #1B1B1B | #3F5AA9 |
| Oscuro | #1E1E1E | #E2E2E2 | #A8C0FF |
| Sepia | #FAF4E8 | #3C2F23 | #875B32 |
| Negro puro | #000000 | #CFCFCF | #9FB4FF |
| Papel crema | #FFF8E7 | #3B2F2F | #7A5230 |
| Gris pizarra | #3A3F44 | #D8DCDF | #9CC3E6 |
| Verde descanso | #E3EFD9 | #1F2A1F | #2E6B3A |
| Nocturno ámbar | #000000 | #FFB74D | #FFB74D |

## Aves

**Las aves y el icono están creados con IA y son provisionales,** hasta que una persona cree los definitivos (usuario, 2026-12-29).

Los PNG están en `docs/diseno/aves/`; cada uno se copia a `app/src/main/res/drawable-nodpi/` cuando se usa. Tienen fondo transparente y están en escala de grises. La app les pone el color del tema.

| Recurso | Dónde sale |
|---|---|
| `ave_cuervo` | Biblioteca vacía y libro terminado |
| `ave_halcon` | Mis notas vacías y aviso "Guardada en Mis notas" |
| `ave_garza` | Hoja del diccionario y pantalla Diccionarios |
| `ave_carpintero` | Búsqueda sin resultados y libro que no está |
| `ave_urraca` | No se pudo importar |
| `ave_pelicano` | Importando libros |
| `ave_golondrina` | Marcadores y resaltados vacíos |
| `ave_tejedor` | Colecciones vacías |
| `ave_nido` | Copias de seguridad, abajo y centrada |
| `ave_colibri` | Estadísticas |

No van sobre la página del libro ni en la barra de navegación. El icono del lanzador es el cuervo en negro (carpeta `docs/diseno/icono/`).

## Color de las aves

Cada píxel se reparte entre dos colores según su luminosidad: uno para lo oscuro y otro para lo claro. "Mezcla A 70 / B 30" quiere decir 70 % de A y 30 % de B. Un tema cuenta como oscuro si su fondo lo es.

| Dónde | Color para lo oscuro | Color para lo claro |
|---|---|---|
| Temas claros | acento 70 / tinta 30 | acento 10 / fondo 90 |
| Temas oscuros | acento 62 / fondo 38 | tinta 90 / acento 10 |
| Aviso inferior (superficie invertida) | fondo | acento 55 / tinta 45 |

Implementado en `ui/theme/BirdTint.kt`. El color del aviso inferior se añadirá cuando se use.

## Límite conocido

Varias aves salen de láminas pequeñas (unos 250 px). Antes de publicar conviene cambiarlas por las definitivas, con una imagen grande de cada una.
