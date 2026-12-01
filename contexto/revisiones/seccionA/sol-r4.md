VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `VentaService.java:83`, `VentaService.java:105` — F3 y Supr comprueban la toma en una consulta separada de la escritura en bitácora. Otra ventana puede devolver la venta a pausadas después de la consulta y antes de que se registre el cambio. `VentaDAOSQLite.java:93`, `VentaDAOSQLite.java:107`, `BitacoraDAOSQLite.java:27`.  
   Por qué importa: La bitácora puede registrar una reducción o eliminación aplicada a una copia que ya perdió su toma, mientras la venta recuperada conserva el renglón original. La prueba actual pierde la toma antes de invocar Supr y deja ese intervalo sin cubrir. `CajaReglasTest.java:308`.  
   Sugerencia: Comprobar la toma y escribir la bitácora dentro de la misma transacción. Aplicar el cambio al ticket en memoria después de confirmar la escritura y cubrir la recuperación concurrente entre ambas operaciones.

2. [MEDIA] `VentaService.java:167`, `VentaService.java:196` — Al reanudar se cargan los renglones, pero se descarta la nota de la venta. Al cerrar sesión, `pausarAlSalir` la reemplaza por «Pausada al salir».  
   Por qué importa: Si el cajero reanuda la venta de «Señora del 5» y luego cierra sesión, el siguiente cajero pierde el dato que le permite identificarla en F7 entre varias ventas pendientes. La prueba de salida parte de una nota vacía y espera el texto genérico. `contexto/05-modulos.md:54`, `CajaReglasTest.java:295`.  
   Sugerencia: Conservar la nota de origen al reanudar y reutilizarla en la pausa automática. Usar el texto genérico cuando la venta carezca de nota y probar la salida con una nota existente.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- `calcularCobro` permite consultar el saldo y el cambio con pagos parciales sin escribir. El cobro definitivo usa las mismas reglas y exige saldo cero. La referencia de tarjeta admite cuatro dígitos o un campo vacío. `VentaService.java:295`, `VentaService.java:319`, `VentaService.java:335`.
- La recuperación conserva la toma del ticket en pantalla. La cancelación comprueba la toma dentro de la transacción antes de consumir la autorización del jefe. `VentaService.java:179`, `VentaDAOSQLite.java:93`, `VentaService.java:205`.
- El cobro usa la misma hora para validar alcohol y fechar la venta, y registra folio, pagos y movimientos en una sola transacción. La devolución acumula el redondeo a granel y el corte vuelve a comprobar el efectivo esperado que confirmó el cajero. `VentaService.java:255`, `DevolucionService.java:130`, `TurnoService.java:98`.

Revisión estática del código y de las pruebas fuente. Maven quedó sin ejecutar.