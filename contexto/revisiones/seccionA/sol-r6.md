VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `VentaService.java:73`, `VentaService.java:142`, `VentaService.java:269` — Si otra ventana recupera y cobra una venta reanudada y luego cierra el turno, escanear, pausar o cobrar desde la primera ventana falla al comprobar el turno, antes de detectar que la toma se perdió. Si ya se abrió otro turno, esas acciones también fallan antes de comprobar la toma. En ambos casos, la copia queda en el ticket.
   
   Por qué importa: El cajero sigue viendo una venta que ya se cobró. Recibe un aviso sobre el turno y pierde la indicación de que el ticket quedó desactualizado. Supr sí detecta la toma perdida y limpia la copia. `TurnoService.java:56`, `VentaService.java:110`, `VentaService.java:394`, `VentaService.java:404`, `VentaService.java:447`.
   
   Sugerencia: Para los tickets reanudados, comprobar la toma antes de validar el turno y conservar la comprobación transaccional al resolver la venta. Ampliar la prueba de dos ventanas para cubrir una venta ya cobrada con el turno cerrado y con un turno nuevo. `CajaReglasTest.java:340`.

## Choques con el resto del proyecto

La copia que permanece en el ticket contradice la decisión de descartarla con aviso al perder la toma. `contexto/05-modulos.md:18`.

## Lo que está bien

- Con el mismo turno abierto, escanear comprueba la toma antes de agregar el producto y Supr la comprueba antes de indicar F8. La prueba nueva cubre ambos casos. `VentaService.java:71`, `VentaService.java:110`, `CajaReglasTest.java:340`.
- El cobro usa una sola hora para validar alcohol y fechar la venta. Folio, pagos y movimientos de inventario se guardan en la misma transacción. La devolución calcula el reembolso acumulado a granel y el corte vuelve a comprobar el efectivo esperado que confirmó el cajero. `VentaService.java:267`, `DevolucionService.java:117`, `TurnoService.java:98`.

Revisión estática del código y las pruebas fuente. Maven quedó sin ejecutar.