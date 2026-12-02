VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `SelectorPeriodo.java:153`, `ReportesSeccion.java:123` y `CortesSeccion.java:120` — Al cambiar de periodo, el selector muestra las fechas nuevas antes de que termine la consulta. Si la lectura falla, aparece un error, pero las cifras y filas del periodo anterior siguen bajo las fechas nuevas.
   Por qué importa: El jefe puede atribuir las ventas o los faltantes al periodo equivocado.
   Sugerencia: Actualizar las fechas y los resultados juntos al completar la consulta. Si falla, conservar el periodo aplicado junto con sus cifras o mostrar el nuevo periodo con un estado de error sin cifras.

2. [MEDIA] `InicioSeccion.java:111` y `VistaSeccion.java:89` — Si falla la lectura de ventas, la consulta de stock que se ejecuta enseguida borra el mensaje de error. Los indicadores quedan con «—» en la primera visita o con los importes de la visita anterior.
   Por qué importa: Al volver a Inicio, un total anterior puede parecer la venta actual del día.
   Sugerencia: Mostrar «No se pudieron cargar las ventas» junto a los indicadores y dejarlos sin importe hasta que la lectura tenga éxito. Mantener el aviso de stock en su propia tarjeta.

3. [MEDIA] `base.css:713` e `Indicador.java:18` — La tarjeta tiene un ancho preferido de `10em` independiente del importe. En `11b-jefe-reportes-mas-vendidos`, «$1,099.55» ya ocupa casi todo el ancho interior. Una cifra como «$100,000.00» excede ese espacio y la etiqueta de una sola línea la abrevia con puntos suspensivos.
   Por qué importa: En los totales semanales y mensuales se pierde parte de la cifra que el indicador debe destacar.
   Sugerencia: Hacer que el ancho preferido tenga en cuenta el importe completo y dejar que la rejilla pase tarjetas a la siguiente fila. Verificar un total de seis dígitos a 1000 × 640 con letra de 20 px.

4. [BAJA] `11-jefe-inicio` — El detalle de «Vendido hoy» ocupa cinco líneas. «Promedio» y «devoluciones» quedan separados de sus importes, aunque hay espacio libre a la derecha de ambas tarjetas.
   Por qué importa: Se necesita recorrer varias líneas para asociar cada concepto con su monto.
   Sugerencia: Dar más ancho a los dos indicadores de Inicio y mantener cada concepto junto a su importe.

5. [BAJA] `CortesSeccion.java:156` — Cuando el periodo está vacío, la tabla dice «No hubo turnos de caja en este periodo» y el panel inferior pide «Elige un corte».
   Por qué importa: La pantalla invita a seleccionar una fila que no existe.
   Sugerencia: Ocultar el detalle mientras la tabla esté vacía y reservar la indicación para cuando haya filas seleccionables.

## Choques con el resto del proyecto

Ninguno adicional.

## Lo que está bien

En `11c-jefe-reportes-rango`, las fechas aplicadas y la duración quedan juntas, y los importes se leen alineados a la derecha. En `11d-jefe-cortes`, «Faltante $5.00» se reconoce incluso con la fila seleccionada. En `11e-jefe-reportes-1000x640`, los seis indicadores se distribuyen en dos filas sin encimarse con letra grande y densidad táctil. Las cinco capturas corresponden al modo claro.