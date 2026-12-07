VEREDICTO: APROBADO

## Hallazgos

Ninguno.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

Al editar y volver al texto anterior antes de los 150 ms, F2 recupera la primera fila si la selección quedó vacía. La prueba cubre esa secuencia con «Agregar» y comprueba que el café llega al ticket. El doble clic solo confirma al pulsar con el botón principal sobre una fila con producto (`BusquedaDialogo.java:45`, `BusquedaDialogo.java:119`, `VistasTest.java:473`, `VistasTest.java:505`).

En `16d-busqueda-f2.png` se distingue el yogur seleccionado, se leen completos los nombres, precios y códigos, y «Agregar» es la única acción primaria del diálogo. La comprobación visual corresponde a Invierno claro a 1280 × 800.