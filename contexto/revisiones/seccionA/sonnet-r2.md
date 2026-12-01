VEREDICTO: CAMBIOS

Pruebas: `mvn -q clean test` dos veces: 90 pruebas, sin fallos.

## Hallazgos
1. [MEDIA] VentaService.recuperarReanudadas — libera todas las REANUDADA del turno, incluida la que el ticket en memoria tiene cargada; después cobrar/pausar/cancelar fallan con DatosException genérico (callejón sin salida).
2. [MEDIA] VentaService.quitar — quitar todos los renglones de una venta reanudada deja el ticket vacío con `ventaReanudadaId` y el registro REANUDADA en la BD; bloquea el corte sin forma de resolverlo.
3. [BAJA] VentaService.cambiarCantidad — la bitácora de reducción se escribe antes de `ticket.cambiarCantidad`, que todavía puede fallar por importe $0.00.
4. [BAJA] V3 se editó en su sitio; una base que ya aplicó la V3 anterior queda con esquema viejo. Aceptable solo mientras la tienda siga en V1; después, todo cambio va en V4.

## Choques con el resto del proyecto
Ninguno nuevo.

## Lo que está bien
Autorización anidada (operación, sesión, uso único, vencimiento exacto), reembolso acumulado, pagos en orden, REANUDADA resuelta en la misma transacción, límites y desbordamiento, corte confirmado, consultas con sesión, cobro con catálogo vigente.
