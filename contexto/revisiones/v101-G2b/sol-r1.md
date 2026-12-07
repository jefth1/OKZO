VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CobroDialogo.java:157` — «Corregir» devuelve el foco al campo Monto con el pago original todavía registrado. Si el cajero escribe el importe correcto y pulsa Enter, el cobro vuelve a pedir confirmación con el importe anterior.  
   Por qué importa: En el caso de las capturas, escribir $100 después de pulsar «Corregir» vuelve a mostrar $970.50 de cambio porque el pago registrado sigue siendo de $1,000.00.  
   Sugerencia: Al volver, enfocar «Quitar último pago» e indicar que debe quitarlo antes de volver a capturar el importe. Conservar los demás pagos. `CobroDialogo.java:190`, `CobroDialogo.java:261`, `Dialogo.java:232`.

2. [MEDIA] `CorteDialogo.java:113` — Si la recarga del corte falla con un error de validación, el aviso de «revisa las cifras actualizadas» sustituye el mensaje del fallo. La pantalla conserva las cifras anteriores. Un error de base de datos durante la recarga sale del diálogo sin un aviso nuevo.  
   Por qué importa: El cajero puede interpretar las cifras anteriores como vigentes y desconoce por qué el corte sigue abierto.  
   Sugerencia: Mostrar el aviso de cifras actualizadas solo tras una recarga exitosa. Si falla, retirar las cifras anteriores, conservar el efectivo contado e indicar cómo reintentar o salir. `CorteDialogo.java:51`, `Dialogo.java:280`, `ConexionBD.java:88`.

## Choques con el resto del proyecto

La ayuda «Enter finaliza la venta» también aparece cuando Enter abre la confirmación de cambio grande. El módulo exige que la ayuda describa la acción inmediata de la tecla. `CobroDialogo.java:214`, `CobroDialogo.java:229`, `contexto/05-modulos.md:100`.

## Lo que está bien

- El servicio compara el resumen completo antes de cerrar el turno y registra el corte en la misma transacción. La prueba nueva cubre una venta con tarjeta que deja intacto el efectivo esperado. `TurnoService.java:122`, `CajaReglasTest.java:440`.
- El aviso se activa por encima de $500.00. Enter con el foco inicial en «Corregir» y Esc vuelven al cobro sin registrar la venta. «Dar el cambio» requiere elegir ese botón. El aviso de impresión ya no forma parte del cobro. `CobroDialogo.java:125`, `CobroDialogo.java:226`, `ConfirmacionDialogo.java:26`, `ConfirmacionDialogo.java:57`, `Dialogo.java:110`.

Revisión estática del código, las pruebas y las capturas. Suite sin reejecutar.