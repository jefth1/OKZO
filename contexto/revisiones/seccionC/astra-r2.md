VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `EntradaDialogo.java:62`, `EntradaDialogo.java:72` y `EntradaDialogo.java:122` — Si otra ventana cambia un producto de pieza a kilo mientras está abierta «Entrada de mercancía», el diálogo actualiza la existencia y el ejemplo de cantidad, pero el campo sigue diciendo «Costo por pieza». El mismo desfase ocurre al cambiar de kilo a pieza.  
   Por qué importa: Al revisar la captura antes de volver a guardar, el jefe ve dos unidades distintas en el mismo formulario. Puede confirmar un costo por pieza creyendo que esa sigue siendo la unidad de compra.  
   Sugerencia: Actualizar el rótulo «Costo por kilo» o «Costo por pieza» dentro de `mostrarProducto`, junto con la existencia y el ejemplo de cantidad. En el aviso de cambio de unidad, pedir que se revisen tanto la cantidad como el costo.

2. [BAJA] `EntradaDialogo.java:63` e `InventarioService.java:66` — La ayuda dice «Si lo escribes, pasa a ser el costo del producto». Sin embargo, escribir `0` conserva el costo anterior.  
   Por qué importa: El jefe puede interpretar que dejó el costo del catálogo en `$0.00`.  
   Sugerencia: Usar «Un costo mayor que cero actualiza el catálogo. Si lo dejas vacío o escribes 0, se conserva el costo anterior».

## Choques con el resto del proyecto

El rótulo de costo desactualizado contradice el aviso que pide revisar la cantidad con la nueva unidad antes de guardar (`InventarioService.java:192`, `EntradaDialogo.java:62`).

## Lo que está bien

Verifiqué las cinco correcciones visuales de la ronda anterior. La leche con existencia −1 aparece en Inicio y lleva la marca «Negativo» en Productos. Tras registrar la merma, «Papas sal 45 g» queda visible y seleccionado con existencia 38, y el historial muestra el ajuste de −2 (`9-jefe-inicio-menu`, `9b-jefe-productos`, `9e-jefe-inventario-historial`).

A 1000 × 640 con letra 20 y densidad táctil, el selector y las casillas crecieron, los filtros caben en dos filas y el borde de «Productos» se ve completo (`9h-jefe-productos-1000x640`). Los mensajes de lista vacía ya indican cómo consultar los registros desactivados (`ProductosSeccion.java:170`, `CategoriasSeccion.java:107`).