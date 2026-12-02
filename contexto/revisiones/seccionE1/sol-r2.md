VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ReporteService.java:214` y `ReportesSeccion.java:112` — «Más vendidos» puede mostrar «Sin costo» aunque la ganancia del renglón incluya un costo. Si hoy se vende una pieza de $20 sin costo registrado y se devuelve otra del mismo producto vendida ayer en $20 con costo de $12, el importe neto es $0.00, el costo neto es −$12.00 y la ganancia es $12.00. La columna Costo muestra «Sin costo» porque los indicadores de costo solo consideran las ventas del periodo.  
   Por qué importa: El jefe no puede conciliar las tres columnas y pierde de vista el costo revertido por la devolución.  
   Sugerencia: Mostrar el costo neto calculado cuando haya un costo conocido en cualquiera de los movimientos del renglón e indicar si falta el costo de alguno. Cubrir el caso con una devolución de una venta anterior al rango.

2. [MEDIA] `SelectorPeriodo.java:94` y `VistasTest.java:1020` — Enter en «Último día del rango» confirma la fecha en el `DatePicker`, pero deja el reporte en el periodo anterior. El selector espera la acción del editor de texto. Con el foco en el `DatePicker`, JavaFX 21.0.5 procesa Enter al soltar la tecla, mientras que el editor dispara su acción al presionarla. La prueba usa `Ver.fire()` para aplicar el rango.  
   Por qué importa: Tras escribir ambas fechas y pulsar Enter, el jefe sigue viendo las cifras anteriores hasta que activa «Ver».  
   Sugerencia: Conectar Enter con `aplicarRango()` cuando el calendario esté cerrado y verificar el flujo con eventos de teclado, tanto con fechas válidas como inválidas.

3. [MEDIA] `ReportesSeccion.java:45`, `ReportesSeccion.java:136`, `CortesSeccion.java:32` y `CortesSeccion.java:161` — Cuando falla una consulta, las tablas se vacían y conservan mensajes de ausencia de actividad como «No se vendió nada en este periodo» o «No se abrió ningún turno de caja en estas fechas». Además, «Más vendidos» usa el mismo mensaje si todas las ventas del periodo se devolvieron por completo, un caso cubierto en `JefeReportesTest.java:273`.  
   Por qué importa: El jefe puede interpretar una consulta fallida como un periodo sin actividad, o dar por hecho que no hubo ventas cuando el desglose neto quedó en cero.  
   Sugerencia: Mostrar el fallo y cómo reintentar dentro de la tabla. Para una consulta exitosa sin renglones en «Más vendidos», usar «No hay productos con movimientos netos en este periodo».

4. [MEDIA] `CortesSeccion.java:171` y `CortesSeccion.java:185` — Al elegir otro corte se retiran los importes anteriores, pero el título conserva el turno y el cajero previos hasta que la consulta del detalle termina bien. Si falla, la fila elegida y el título identifican cortes distintos.  
   Por qué importa: El jefe puede atribuir el fallo al corte equivocado y volver a pulsar la fila seleccionada no dispara otra consulta.  
   Sugerencia: Actualizar el título al cambiar de fila, mostrar el error dentro del detalle y ofrecer un reintento para el corte elegido.

5. [MEDIA] `CortesSeccion.java:129`, `CortesSeccion.java:178` y `TurnoService.java:170` — Si Caja registra una venta después de cargar el historial y antes de seleccionar el turno abierto, la tabla conserva «Ventas» y «Vendido» de la primera consulta. El desglose muestra cifras de la segunda consulta. La recarga solo compara el registro `Turno`, que no cambia con una venta.  
   Por qué importa: El jefe puede ver cero ventas en la fila y efectivo de ventas en el desglose del mismo turno.  
   Sugerencia: Comparar también `numeroVentas()` y `totalVendidoCentavos()` del detalle con la fila y actualizarla cuando difieran, o cargar ambos desde la misma consulta.

6. [MEDIA] `InicioSeccion.java:134` y `VistaSeccion.java:95` — Si falla la consulta de stock al volver a Inicio, la tarjeta conserva el resultado anterior, incluso «Todo en orden». El aviso genérico aparece bajo el título de la sección, lejos de la tarjeta.  
   Por qué importa: El jefe puede tomar un estado anterior por el inventario vigente al decidir qué resurtir.  
   Sugerencia: Retirar el contenido anterior si falla la consulta y mostrar en la tarjeta que no se pudo consultar el stock y cómo reintentar.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

`ReporteService.java:97`, `ReporteService.java:109`, `ReporteService.java:246` y `TurnoService.java:101` verifican el rol y la vigencia de la sesión dentro de sus transacciones. `ReporteDAOSQLite.java:30` parametriza los límites de las consultas. `VentaDAOSQLite.java:189` congela el costo en la transacción del cobro y `ReporteService.java:233` revierte el costo acumulado de las devoluciones a granel. En los cortes, la diferencia se expresa en palabras como «Faltante $5.00» (`CortesSeccion.java:81`), tal como se ve en la captura adjunta.

Revisión estática del código, las pruebas y las capturas. Sin ejecución de Maven ni cambios en archivos.