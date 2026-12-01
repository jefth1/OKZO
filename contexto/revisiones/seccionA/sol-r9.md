VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `VentaService.java:75` y `VentaService.java:82` — El escaneo comprueba la toma y el turno en la misma transacción, pero la cierra antes de releer el producto, validar el alcohol y agregar el renglón. Si otra ventana recupera y cobra la venta durante esa consulta al catálogo, `agregar` todavía devuelve el índice del renglón agregado a la copia que perdió la toma.
   
   Por qué importa: La pantalla recibe una señal de éxito para un producto que solo quedó en la copia local. Al intentar pausar o cobrar, el servicio detecta la toma perdida y descarta el ticket con ese producto. `VentaService.java:137`, `VentaService.java:266`, `VentaService.java:462`.
   
   Sugerencia: Validar la toma, el turno, el catálogo y el alcohol, y resolver la incorporación del renglón en la misma transacción. La prueba actual termina la recuperación y el corte antes de llamar a `agregar`. Un doble de `ProductoDAO` puede coordinar una segunda conexión durante la consulta al catálogo para cubrir el intervalo pendiente. `CajaReglasTest.java:355`.

2. [BAJA] `VentaService.java:88` y `VentaService.java:95` — F3 valida el índice, la cantidad y el importe antes de comprobar la toma. Si otra ventana ya recuperó la venta y el cajero confirma una cantidad inválida, recibe el error de captura y conserva la copia desactualizada.
   
   Por qué importa: El aviso le pide corregir un renglón de una venta que su ventana ya no controla.
   
   Sugerencia: Comprobar la toma antes de validar el renglón y conservar la comprobación y la escritura de bitácora en la misma transacción.

## Choques con el resto del proyecto

Ambos caminos pueden dejar visible una copia después de perder la toma. La decisión de Caja es descartarla con aviso. `contexto/05-modulos.md:18`.

## Lo que está bien

- La corrección de la ronda 8 cierra el intervalo entre consultar la toma y consultar el turno. En F3, las reducciones también quedan auditadas dentro de esa transacción `IMMEDIATE`. `VentaService.java:75`, `VentaService.java:95`, `ConexionBD.java:115`.
- El cobro usa la misma hora para validar el alcohol y fechar la venta. Folio, pagos y movimientos de inventario se guardan juntos. La devolución calcula el reembolso acumulado y el corte vuelve a comprobar el efectivo esperado que confirmó el cajero. `VentaService.java:277`, `DevolucionService.java:117`, `TurnoService.java:98`.

Revisión estática del código y las pruebas fuente. La suite de Maven quedó sin ejecutar.