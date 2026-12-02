VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ReportesSeccion.java:45`, `ReportesSeccion.java:136`, `CortesSeccion.java:32` y `CortesSeccion.java:161` — Si falla la consulta, se retiran correctamente las cifras anteriores, pero las tablas vacías muestran mensajes como «No se vendió nada en este periodo» o «No se abrió ningún turno de caja en estas fechas».
   Por qué importa: La pantalla afirma que no hubo actividad cuando la consulta falló. En una ventana de 1000 × 640, el aviso superior y la tabla pueden quedar en tramos distintos del desplazamiento.
   Sugerencia: Mostrar en la tabla «No se pudo cargar el reporte» o «No se pudieron cargar los cortes» mientras dure el error. Reservar los mensajes de ausencia de actividad para una consulta completada.

2. [MEDIA] `CortesSeccion.java:171`, `CortesSeccion.java:177` y `CortesSeccion.java:185` — Al pasar de un corte a otro se limpian los importes, pero el título del detalle conserva el turno y el cajero anteriores hasta que se completa la lectura. Si falla, la fila seleccionada y el título identifican cortes distintos.
   Por qué importa: El jefe pierde la referencia de qué corte está consultando justo cuando necesita interpretar el error.
   Sugerencia: Al cambiar de fila, retirar también el título anterior. Si falla la lectura, mostrar «No se pudo cargar el detalle de este corte» dentro de la tarjeta.

3. [BAJA] `11d-jefe-cortes` y `CortesSeccion.java:204` — En el desglose, los importes de fondo, ventas, devoluciones, esperado y contado se alinean por el signo de pesos. Los centavos quedan en posiciones distintas.
   Por qué importa: Es más difícil comparar de un vistazo los $1,202.95 esperados con los $1,197.95 contados.
   Sugerencia: Alinear los importes al borde derecho de la misma columna, como en el historial de arriba.

## Choques con el resto del proyecto

Ninguno adicional.

## Lo que está bien

En `11-jefe-inicio`, el detalle de «Vendido hoy» cabe en dos líneas y cada importe queda junto a su concepto. El error de ventas ya tiene un mensaje propio junto a los indicadores (`InicioSeccion.java:132`). En `11e-jefe-reportes-1000x640`, las seis cifras se leen completas en dos filas con letra grande y densidad táctil. En `11d-jefe-cortes`, «Faltante $5.00» sigue siendo reconocible con la fila seleccionada, y el detalle se oculta cuando la consulta devuelve cero turnos (`CortesSeccion.java:154`). Las cinco capturas muestran el modo claro.