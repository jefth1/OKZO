VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `ReporteService.java:111` y `ReporteService.java:210` — La ganancia total se calcula después de descartar los productos cuya cantidad e importe netos son cero, aunque tengan un costo neto distinto de cero. Si hoy se vende una pieza en $20 con costo de $12 y se devuelve otra pieza del mismo producto vendida ayer en $20 con costo de $10, el renglón desaparece y la ganancia omite una pérdida de $2.
   Por qué importa: El jefe recibe una ganancia estimada incorrecta precisamente cuando combina devoluciones de ventas anteriores con costos que cambiaron.
   Sugerencia: Calcular la ganancia con todos los movimientos del periodo y conservar en el desglose los renglones con costo neto distinto de cero.

2. [MEDIA] `ReporteService.java:203`, `ReporteDAOSQLite.java:80` y `DevolucionService.java:178` — El reporte redondea el costo de cada devolución a granel por separado. A $31.25/kg, una venta de 100 g tiene un costo de $3.13, pero dos devoluciones de 50 g revierten solo $3.12.
   Por qué importa: La ganancia de cada día puede quedar descuadrada y una devolución completa puede dejar costo residual. Caja ya evita ese problema en el reembolso con redondeo acumulado.
   Sugerencia: Calcular el costo de cada devolución como la diferencia entre el costo acumulado antes y después de esa devolución. Incluir en el acumulado las devoluciones anteriores al periodo consultado.

3. [MEDIA] `SelectorPeriodo.java:148`, `ReportesSeccion.java:122` y `CortesSeccion.java:119` — El selector cambia el periodo aplicado y el texto «Viendo…» antes de consultar. Si la lectura falla, los indicadores, las filas y el detalle anteriores permanecen bajo las fechas nuevas.
   Por qué importa: Aunque aparezca un error, el jefe puede atribuir ventas o faltantes al día equivocado.
   Sugerencia: Actualizar juntos el periodo aplicado, su descripción y los resultados cuando la consulta termine correctamente. Si falla, dejar identificado el periodo de las cifras que permanecen visibles.

4. [MEDIA] `InicioSeccion.java:109`, `InicioSeccion.java:142` y `VistaSeccion.java:87` — Si falla la carga de ventas, el intento de cargar stock borra el aviso de ventas. Al volver a Inicio, la fecha puede actualizarse mientras los indicadores conservan cifras de la visita anterior.
   Por qué importa: El jefe puede tomar el importe anterior por lo vendido hoy sin ver que falló la consulta.
   Sugerencia: Mostrar el error junto a los indicadores de ventas y retirar los importes anteriores cuando falle esa lectura. Mantener el mensaje de stock en su propia tarjeta.

5. [MEDIA] `ReporteService.java:204`, `ReportesSeccion.java:85` y `ReportesSeccion.java:133` — Si el mismo producto se vendió primero sin costo y luego con costo, «Más vendidos» muestra «Sin costo» para todo el renglón, aunque ya descuenta el costo conocido de la ganancia. El aviso también sugiere que capturar el costo ahora corregirá la estimación, pero el cero ya quedó congelado en las ventas V6.
   Por qué importa: El jefe no puede conciliar importe, costo y ganancia en ese renglón y puede esperar que cambie un reporte histórico al editar el producto.
   Sugerencia: Mostrar el costo conocido con un aviso de costo parcial y aclarar que registrar el costo lo aplica a cobros futuros. Indicar en la explicación que las ventas anteriores a V6 usan el costo actual (`ReporteDAOSQLite.java:73`).

6. [MEDIA] `ReporteDAOSQLite.java:102`, `CortesSeccion.java:30` y `JefeReportesTest.java:231` — El historial filtra por fecha de apertura. Un turno abierto el 30 de noviembre y cerrado el 1 de diciembre queda fuera de «Hoy» el 1 de diciembre. La pantalla muestra «Viendo…» con la fecha, pero no indica que se refiere a la apertura.
   Por qué importa: El jefe que busca el corte que acaba de hacerse puede interpretar el resultado vacío como ausencia de cortes.
   Sugerencia: Identificar el filtro y el estado vacío como «turnos abiertos en estas fechas» para que el jefe sepa qué día buscar.

7. [MEDIA] `CortesSeccion.java:159` y `TurnoService.java:100` — El detalle combina el estado del turno que quedó en la tabla con cifras consultadas de nuevo. Si Caja cierra el turno antes de que el jefe seleccione la fila, el detalle todavía dice «sigue abierto» y omite contado y diferencia.
   Por qué importa: Un corte ya confirmado puede seguir apareciendo como pendiente justo cuando el jefe intenta revisar su diferencia.
   Sugerencia: Devolver en la misma consulta el turno vigente y su desglose. Usar ambos para mostrar el detalle y actualizar la fila si cambió su estado.

8. [MEDIA] `Reportes.java:24` y `ReporteService.java:73`, `ReporteService.java:102` y `ReporteService.java:223` — La validación vive en la fábrica `rango`, pero `generar` y `cortes` aceptan directamente un `Periodo` que puede construirse con fechas nulas, invertidas o fuera del límite.
   Por qué importa: La restricción de tres años depende de que el llamador use la fábrica. Los servicios pueden recibir periodos que devuelvan resultados vacíos engañosos o provoquen errores técnicos.
   Sugerencia: Aplicar una validación común en ambas entradas del servicio o impedir que se construyan periodos inválidos.

## Choques con el resto del proyecto

El redondeo por devolución de Reportes difiere del criterio acumulado que Caja ya usa para devoluciones a granel (`contexto/05-modulos.md:37`, `DevolucionService.java:158`). El promedio también convierte centavos a `double` en `Reportes.java:94` e `InicioSeccion.java:147`, contra la regla de aritmética monetaria de `contexto/02-arquitectura.md:37`.

## Lo que está bien

Inicio, Reportes, historial y detalle verifican el rol de jefe dentro de la transacción. `Permisos` relee el usuario y comprueba la vigencia de la sesión. Las consultas de E1 usan parámetros y el efectivo por forma de pago descuenta el cambio y presenta las devoluciones aparte. En `11d-jefe-cortes`, «Faltante $5.00» se identifica por texto. La revisión se basó en el código, las pruebas escritas y las capturas adjuntas.