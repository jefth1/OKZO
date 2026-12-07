VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `TurnoService.java:144` — El servicio vuelve a consultar el turno después de confirmar el cierre y su registro en bitácora. Si esa consulta falla, `CorteDialogo.java:134` le dice al cajero que el turno «sigue abierto» aunque el cierre ya quedó guardado.  
   Por qué importa: El cajero recibe una instrucción de reintento para un turno ya cerrado. Además, Caja omite la ruta de éxito que inicia el respaldo automático y ofrece abrir el siguiente turno. `ConexionBD.java:79`, `CajaController.java:374`.  
   Sugerencia: Obtener el `Turno` cerrado dentro de la transacción y devolverlo como resultado de esta. Separar los fallos al guardar de los fallos posteriores al cierre.

## Choques con el resto del proyecto

El fallo posterior al cierre también deja sin ejecutar el respaldo automático previsto después de cada corte. `contexto/05-modulos.md:403`, `CajaController.java:374`.

## Lo que está bien

- «Corregir» con Enter o Esc retira el último pago, conserva los anteriores y deja seleccionado su importe para corregirlo. La ayuda de Enter anuncia la confirmación cuando el cambio supera $500. Las capturas 15a–15c muestran el aviso, la corrección y el cobro con $570.50 de cambio. `ConfirmacionDialogo.java:71`, `CobroDialogo.java:214`, `CobroDialogo.java:250`.
- Si falla la recarga del corte, se retiran las cifras anteriores y se conserva el efectivo contado. El servicio compara el resumen completo dentro de la transacción y la prueba cubre una venta con tarjeta que deja intacto el efectivo esperado. `CorteDialogo.java:51`, `CorteDialogo.java:127`, `TurnoService.java:122`, `CajaReglasTest.java:440`.

Revisión estática del código, las pruebas y las capturas. Suite sin reejecutar.