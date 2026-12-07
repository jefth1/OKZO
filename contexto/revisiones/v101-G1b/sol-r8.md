VEREDICTO: APROBADO

## Hallazgos

Ninguno.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

El hallazgo de la ronda 7 queda resuelto. Si la bitácora es ilegible y hay un respaldo en curso, Caja muestra «Guardando el respaldo del último corte…» y oculta «Reintentar respaldo». La prueba cubre ese caso con un intento previo fallido. `CajaController.java:437`, `CajaController.java:493`, `FranjaRespaldoTest.java:41`.

La copia, la constancia y el resultado compartido siguen serializados. El `finally` descuenta el intento antes de avisar a Caja, y el aviso vuelve a consultar el estado vigente. El orden de llegada de los avisos no cambia qué resultado lee Caja. `RespaldoService.java:225`, `RespaldoService.java:240`, `CajaController.java:76`, `CajaController.java:463`.

Verificación estática, sin ejecutar pruebas.