VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `VentaService.java:137`, `VentaService.java:144`, `VentaService.java:264`, `VentaService.java:273` — Al pausar o cobrar, la consulta inicial de la toma ocurre fuera de la transacción. Si otra ventana recupera y cobra la venta y cierra el turno entre esa consulta y el inicio de la transacción, `turnoDelTicket` falla antes de que `resolverReanudada` vuelva a comprobar la toma. La prueba nueva completa el corte antes de invocar esas operaciones, así que ese intervalo queda sin cubrir. `VentaService.java:408`, `VentaService.java:421`, `CajaReglasTest.java:368`.  
   Por qué importa: El cajero sigue viendo una venta ya cobrada y recibe un aviso para abrir Caja, o un aviso de cambio de turno si ya hay uno nuevo. El ticket solo se limpia cuando se lanza `TomaPerdidaException`. `TurnoService.java:56`, `VentaService.java:455`.  
   Sugerencia: Dentro de las transacciones de pausa y cobro, llamar a `exigirTomaVigente` antes de `turnoDelTicket` y conservar la eliminación condicionada a la toma. Probar que la otra conexión pueda completar el corte justo después de la consulta inicial y que la operación devuelva `TomaPerdidaException` con el ticket vacío.

## Choques con el resto del proyecto

En ese intervalo, conservar la copia en pantalla contradice la decisión de descartarla con aviso al perder la toma. `contexto/05-modulos.md:18`.

## Lo que está bien

- Cuando la otra ventana termina el cobro y el corte antes de que el cajero actúe, la comprobación inicial detecta la toma perdida. La prueba de la ronda verifica el aviso y el descarte al agregar, pausar y cobrar. `CajaReglasTest.java:355`, `CajaReglasTest.java:378`.
- El cobro usa la misma hora para validar el alcohol y fechar la venta. Folio, pagos y movimientos de inventario se guardan en una sola transacción. El corte vuelve a comprobar el efectivo esperado que confirmó el cajero. `VentaService.java:271`, `TurnoService.java:98`.

Revisión estática del código y las pruebas fuente. La suite de Maven quedó sin ejecutar.