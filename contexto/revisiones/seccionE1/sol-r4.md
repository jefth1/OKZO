VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `JefeReportesTest.java:311` — La prueba de concurrencia abre `enLectura` directamente, modifica `productos` y compara dos conteos de `ventas`. La escritura concurrente deja intacto el dato que se compara.
   Por qué importa: La prueba detecta si esa escritura queda bloqueada, pero el conteo también coincidiría si cada consulta leyera una instantánea distinta. La prueba seguiría pasando si `ReporteService.generar` volviera a usar `IMMEDIATE`.
   Sugerencia: Ejecutar `ReporteService.generar`, confirmar un cobro real desde otra conexión entre dos consultas y comprobar que el reporte en curso conserva las cifras anteriores y que el siguiente incluye el cobro.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

En `ac20d1f`, Inicio, Reportes, el historial y el detalle de cortes usan `enLectura` con `DEFERRED` y WAL. Caja conserva `IMMEDIATE` para cobrar (`ReporteService.java:100`, `ReporteService.java:114`, `ReporteService.java:248`, `TurnoService.java:102`, `ConexionBD.java:134`, `VentaService.java:290`).

El aviso de costos cubre ventas y devoluciones y explica cómo se calcula la ganancia estimada (`ReportesSeccion.java:168`). Reaplicar el periodo vuelve a consultar el detalle aunque haya un solo corte. En un rango, se reaplica con «Ver» o Enter en la última fecha (`CortesSeccion.java:167`, `CortesSeccion.java:217`, `SelectorPeriodo.java:94`).

Verificación estática, sin ejecutar Maven ni modificar archivos.