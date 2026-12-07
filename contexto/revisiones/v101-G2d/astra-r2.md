VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `BusquedaDialogo.java:54` — Si el cajero añade una letra a «cafe de olla» y la borra antes de que pasen los 150 ms, el café sigue visible, pero pierde el resaltado. Al volver al texto original, la consulta coincide con `buscado` y la actualización termina antes de seleccionar la primera fila (`BusquedaDialogo.java:110`, `BusquedaDialogo.java:119`).
   Por qué importa: Con una sola coincidencia visible, «Agregar» pide «Elige un producto de la lista», mientras que Enter en el campo sí agrega el café. La prueba ya reproduce una edición de ida y vuelta, pero confirma desde el campo (`VistasTest.java:467`).
   Sugerencia: Al volver a la consulta vigente, seleccionar la primera coincidencia si la lista tiene resultados y quedó sin selección. Cubrir esa secuencia pulsando «Agregar» y comprobando que agrega el producto resaltado.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

Enter en la lista, el doble clic y «Agregar» comparten la comprobación de vigencia. Si cambió la consulta, la primera activación muestra los resultados actuales y espera otra confirmación. La prueba comprueba que el café queda seleccionado y el ticket sigue vacío (`BusquedaDialogo.java:75`, `BusquedaDialogo.java:95`, `VistasTest.java:487`).

En `16d-busqueda-f2.png` se distingue la fila seleccionada, se leen completos ambos nombres, precios y códigos, y «Agregar» es la única acción primaria. La comprobación visual corresponde a Invierno claro a 1280 × 800.