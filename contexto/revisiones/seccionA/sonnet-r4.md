VEREDICTO: APROBADO

Pruebas: `mvn -q clean test` dos veces: 101 pruebas, 0 fallos, 0 errores.

## Hallazgos
Ninguno.

## Choques con el resto del proyecto
Ninguno. `recuperarReanudadas` y `calcularCambio` solo los usan VentaService y las pruebas.

## Lo que está bien
`recuperarReanudadas(Ticket)` libera todas salvo la toma en pantalla (`toma IS NOT ?`, también con toma nula); `exigirTomaVigente` en F3 y Supr antes de auditar; `cancelar` resuelve la toma antes de consumir; `pausarAlSalir` reutiliza `pausar`; `calcularCobro` sin escritura con pagos parciales; `validarPago` con tarjeta de 4 dígitos; sin regresiones.
