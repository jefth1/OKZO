VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest='RespaldoServiceTest'`: pasa. Verificó publicación con reserva, rollback tras fallo de
sincronización, limpieza de temporales, publicación dentro de la sesión (sin deadlock: monitor del servicio → Sesion),
`antesDeActualizar` que se detiene, ACL de Windows, `corteSinRespaldo` y la franja de Caja.

1. [BAJA] `respaldandoTrasCorte` es booleano: dos `trasCorte` solapados lo apagarían antes de tiempo. Sugerencia: contador.
2. [BAJA] `corteSinRespaldo()` corre en el hilo de JavaFX (consultas y `Files.list`).
3. [BAJA] Un respaldo manual en otra carpeta apaga el aviso del corte (decisión de producto defendible).

Choques: ninguno.
