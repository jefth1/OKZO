VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `RespaldoService.java:225`, `RespaldoService.java:407`, `CajaController.java:437` — El resultado compartido puede atribuir al último corte una copia anterior. La copia se sincroniza por separado de su confirmación. Si la copia del corte A ya salió, el respaldo del corte B falla y luego A termina de anotarse, A sobrescribe `FALLIDO` con `CONFIRMADO`. Si la Caja no puede leer la bitácora al actualizarse, ese `CONFIRMADO` oculta la franja aunque B siga pendiente. Si A termina en `SIN_CONSTANCIA`, `CajaController.java:451` también puede atribuirle su copia a B con la bitácora legible, aunque `corteGuardadoSinConstancia()` ya haya comprobado que la copia anterior no lo incluye.  
   Por qué importa: El cajero puede perder el acceso a «Reintentar respaldo» o recibir un aviso que da por guardada una copia que omite su último corte.  
   Sugerencia: Asociar el resultado en memoria al corte que motivó el intento y conservar hasta qué registro llega la copia. Aplicar el resultado solo al corte correspondiente y usar el aviso general con reintento si falta esa información. Agregar una prueba con dos cortes y finalización fuera de orden.

## Choques con el resto del proyecto

`contexto/05-modulos.md:584` exige que una copia contenga el registro del último corte para darlo por respaldado.

## Lo que está bien

El cambio resuelve el caso de la ronda 5 para un solo intento. El servicio publica el resultado antes de avisar a la Caja activa, que puede salir de «Guardando…» aunque el respaldo lo haya iniciado otro cajero y falle la lectura de la bitácora (`RespaldoService.java:238`, `CajaController.java:76`, `CajaController.java:460`). `FranjaRespaldoTest.java:41` verifica la decisión de mostrar el aviso con reintento a partir del resultado compartido. La revisión fue estática.