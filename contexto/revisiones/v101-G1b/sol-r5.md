VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:76`, `CajaController.java:431`, `CajaController.java:454`, `RespaldoService.java:229` — La Caja del siguiente cajero puede quedarse en «Guardando…» después de que termine el respaldo. Si entra mientras la copia está en curso, su vista muestra la franja. Al terminar, esa vista recibe una notificación sin resultado. Si entonces falla la lectura de la bitácora, `franja()` recibe `Intento.NINGUNO` y conserva el texto anterior. El resultado directo solo llega al controlador que inició la copia (`CajaController.java:371`, `CajaController.java:384`).  
   Por qué importa: Si el archivo se guardó pero falló su constancia, el cajero que está en Caja sigue viendo «Guardando…» y no puede reintentar desde la franja.  
   Sugerencia: Entregar a la Caja activa el resultado del intento asociado al corte. Agregar una prueba donde cambie el cajero durante la copia y falle la lectura de la bitácora al terminar. La prueba actual comprueba que `NINGUNO` deja la franja como estaba (`FranjaRespaldoTest.java:38`).

## Choques con el resto del proyecto

`contexto/05-modulos.md:588` establece que el siguiente cajero también ve el estado del respaldo. `contexto/05-modulos.md:594` exige usar el resultado directo cuando falla la lectura al terminar.

## Lo que está bien

`publicar()` descarta los nombres con constancia histórica, incluso cuando el archivo ya no existe. La prueba cubre dos copias con la misma fecha (`RespaldoService.java:635`, `RespaldoServiceTest.java:371`). «Reintentar respaldo» está disponible tanto cuando se guardó sin constancia como cuando, tras reiniciar, aparece el aviso general. Ese cambio de criterio es coherente con el flujo documentado (`CajaController.java:445`, `contexto/05-modulos.md:591`). Revisión estática del código y las pruebas.