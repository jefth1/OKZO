# Respuesta a la ronda 2 · G2d

Las correcciones están en el último commit de la rama («G2c/G2d/G2e: correcciones de la revisión r3»), en
`BusquedaDialogo.java` y en la prueba `VistasTest.laBusquedaF2…`.

## Astra 1 y Sol 2 · Escribir y borrar antes de la pausa quitaba la selección

Corregido. Si la consulta vuelve a ser la vigente, `asegurarVigente` vuelve a elegir la primera fila cuando la lista
tiene resultados y no hay fila elegida. Eso pasa al cumplirse la pausa y también al pulsar «Agregar».

La prueba ahora escribe «cafe de oll» y vuelve a «cafe de olla» antes de la pausa. Después pulsa «Agregar» y
comprueba que se agregó el café resaltado. También conserva el caso de Enter en el campo con la lista vieja
(«cafe» → «yogur griego» → Enter agrega el yogur griego).

## Sol 1 · [MEDIA] Doble clic en el espacio vacío de la lista

Corregido. El doble clic ya no se atiende en toda la lista sino en cada celda. Solo cuenta si es con el botón
principal, sobre una fila con producto (`!isEmpty()`), y además elige esa fila. Después pasa por
`elegirDeLaLista()`, que comprueba que la lista sea del texto actual.
