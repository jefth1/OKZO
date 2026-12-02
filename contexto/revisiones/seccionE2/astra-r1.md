VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `12d-jefe-importar-1000x640.png` — A 1000 × 640, con letra de 20 px y densidad táctil, el aviso pide corregir el archivo, pero el resumen, la fila seleccionada y la causa del error quedan fuera de la vista inicial. El espacio visible lo ocupan las instrucciones y los botones que el jefe acaba de usar.
   
   Por qué importa: El jefe tiene que desplazarse para descubrir qué celda corregir, aunque la aplicación ya identificó el primer error.
   
   Sugerencia: Al terminar el análisis, desplazar el cuerpo del diálogo hasta el resumen y el detalle seleccionado. En esta captura debería poder leerse «Fila 4» y la indicación de escribir la unidad sin desplazar la vista a mano.

2. [MEDIA] `ImportarDialogo.java:101` — Si el jefe elige un archivo y después pulsa «Descargar plantilla», la confirmación de descarga sustituye el nombre del archivo elegido. La tabla y el botón «Importar» conservan el estado del archivo anterior. Además, `ImportarDialogo.java:99` borra el aviso si había errores pendientes.
   
   Por qué importa: La única ruta visible pasa a ser la de la plantilla recién guardada, mientras que «Importar» sigue actuando sobre el archivo analizado.
   
   Sugerencia: Mantener «Archivo: …» junto al resumen y mostrar la confirmación de descarga junto a «Descargar plantilla», conservando cualquier error de la vista previa.

3. [MEDIA] `InventarioSeccion.java:116` — Las cuatro acciones de inventario comparten un `HBox` que impide repartirlas en dos filas. En `12b-jefe-importar-listo.png` el grupo ya ocupa unos 828 px con letra normal. A 1000 px de ancho, el menú lateral y los márgenes dejan menos espacio, incluso antes de aumentar la letra.
   
   Por qué importa: Los textos completos y los atajos de «Registrar entrada» y «Ajustar existencia» compiten por espacio con las dos acciones nuevas de Excel.
   
   Sugerencia: Usar un `FlowPane` con la clase `opciones`, como en Reportes, y verificar los cuatro botones con el menú lateral, letra de 20 px y densidad táctil.

4. [BAJA] `ImportarDialogo.java:138` — La frase «Corrige en el archivo los renglones con error (columna “Qué pasará”)» puede hacer que el jefe busque esa columna en Excel. «Qué pasará» es un encabezado de la vista previa.
   
   Por qué importa: La corrección se hace en una columna distinta de la plantilla, como «Unidad» en la fila 4 de `12-jefe-importar-vista-previa.png`.
   
   Sugerencia: Usar «Consulta el detalle de cada fila con error. Corrige esas filas en Excel y vuelve a elegir el archivo».

## Choques con el resto del proyecto

`ImportarDialogo.java:62` fija la altura preferida de la tabla en 260 px. `contexto/03-ui.md` establece medidas en `em` para acompañar la letra del usuario. Conviene trasladar esa altura a una clase de `base.css`.

## Lo que está bien

En `12-jefe-importar-vista-previa.png`, la fila seleccionada muestra «Error» en palabras y el detalle completo se lee encima de la tabla aunque la celda termine en puntos suspensivos. En `12b-jefe-importar-listo.png` se distinguen las altas de las entradas. En `12c-jefe-exportar-productos.png` la confirmación indica la cantidad exportada y el destino, y «Nuevo producto» conserva la jerarquía de acción principal.