VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ReportesSeccion.java:168`, `ReporteService.java:122` y `Reportes.java:63` — El aviso de costo afirma que los productos «se vendieron» en el periodo. El conteo incluye también devoluciones de ventas anteriores cuyo costo faltaba.
   Por qué importa: Al consultar un día con una devolución y cero tickets, el jefe puede ver «1 producto se vendió» junto a «Vendido $0.00». La advertencia contradice el resumen que debe aclarar.
   Sugerencia: Usar un texto que cubra ambos movimientos, por ejemplo «Hay ventas o devoluciones sin costo registrado. La ganancia estimada usa $0.00 de costo para esos movimientos». Conservar la indicación de que registrar el costo en Productos se aplica a los cobros siguientes.

2. [BAJA] `CortesSeccion.java:217` — Si falla el detalle de un corte, el mensaje pide elegir otra fila y volver. En un periodo con un solo turno, esa instrucción es imposible de seguir.
   Por qué importa: El jefe tiene una vía para recuperar el detalle, pero el aviso lo dirige a una acción que la tabla no ofrece.
   Sugerencia: Indicar «No se pudo cargar el detalle de este corte. Vuelve a aplicar el periodo para reintentar». Esa acción también sirve cuando hay un solo turno.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `11d-jefe-cortes`, los centavos de «Efectivo esperado» y «Efectivo contado» quedan alineados, y «Faltante $5.00» se distingue tanto en la fila como en el detalle. El título ya identifica el corte seleccionado antes de consultar su desglose (`CortesSeccion.java:191`). Reportes y Cortes también distinguen una consulta fallida de una lista sin movimientos (`ReportesSeccion.java:143`, `CortesSeccion.java:173`).

En `11e-jefe-reportes-1000x640`, los seis indicadores se leen completos en dos filas con letra grande y densidad táctil. Las cinco capturas corresponden al modo claro.