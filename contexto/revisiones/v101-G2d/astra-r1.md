VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `BusquedaDialogo.java:71` y `BusquedaDialogo.java:76` — Enter dentro de la lista y el doble clic aceptan el renglón seleccionado sin comprobar que corresponda al texto del campo. La prueba confirma que, al cambiar de «yogur» a «cafe de olla», los dos yogures siguen visibles durante la espera (`VistasTest.java:476`).
   Por qué importa: Si el cajero activa una de esas filas antes de que se actualice la lista, puede agregar al ticket un producto de la búsqueda anterior.
   Sugerencia: Comprobar la vigencia en ambas rutas. Si la lista cambia, mostrar los resultados actuales y esperar una nueva selección antes de agregar.

2. [MEDIA] `BusquedaDialogo.java:83` — Al escribir una consulta y pulsar «Agregar» sin elegir una fila, el resultado depende de si ya pasaron los 150 ms. Durante la espera, el botón agrega la primera coincidencia. Después, la actualización deja la lista sin selección y el mismo botón muestra «Elige un producto de la lista.» (`BusquedaDialogo.java:108`, `BusquedaDialogo.java:128`).
   Por qué importa: El cajero ve el mismo botón «Agregar Enter», pero un clic y Enter en el campo pueden producir resultados distintos para la misma búsqueda.
   Sugerencia: Seleccionar visiblemente la primera coincidencia al actualizar la lista y hacer que «Agregar» use la selección vigente. Así queda claro qué producto se agregará y se respeta cualquier elección posterior.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `16d-busqueda-f2.png` se leen completos los nombres, precios y códigos de ambos productos. «Agregar» es la única acción primaria del diálogo y «Cancelar» conserva visible su atajo. La lista y la tarjeta usan medidas en `em` (`base.css:173`, `base.css:589`). La captura documenta Invierno claro a 1280 × 800.