VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `ConexionBD.java:95` — El `COMMIT` SQL todavía puede lanzar un error después de confirmar la venta o el corte. `ConexionBD.java:113` lo ejecuta con `Statement.execute`. En sqlite-jdbc 3.47.1.0 (`pom.xml:54`), esa llamada ejecuta el `COMMIT` solicitado y, con autocommit activo, pasa por `ensureAutoCommit`, que abre una transacción diferida vacía y propaga un error si falla su `COMMIT`. Para entonces los datos ya quedaron guardados y `confirmada` sigue en `false`. [Ejecución de la sentencia](https://github.com/xerial/sqlite-jdbc/blob/3.47.1.0/src/main/java/org/sqlite/core/DB.java#L893-L909) · [Confirmación adicional](https://github.com/xerial/sqlite-jdbc/blob/3.47.1.0/src/main/java/org/sqlite/core/DB.java#L1122-L1164)

   Por qué importa: El cobro muestra «la venta no se registró» y ofrece reintentar. Un ticket nuevo sigue en pantalla y el reintento puede emitir otro folio y descontar existencias otra vez. En el corte, el mismo error muestra «sigue abierto» para un turno ya cerrado. `CobroDialogo.java:288`, `VentaService.java:308`, `VentaService.java:317`, `CorteDialogo.java:140`.

   Sugerencia: Ejecutar el `COMMIT` por una ruta del controlador que omita `ensureAutoCommit` y registrar el éxito antes de liberar los recursos. Ampliar la prueba para verificar que la confirmación ejecuta un solo `COMMIT` SQL. La aserción actual cuenta llamadas a `Connection.commit()` y no detecta el segundo `COMMIT` interno. `ConexionBDTest.java:37`, `ConexionBDTest.java:65`.

## Choques con el resto del proyecto

Si el corte queda guardado y se propaga ese error posterior, Caja no inicia el respaldo automático ni ofrece abrir el siguiente turno. Ambas acciones dependen de recibir el turno cerrado. `contexto/05-modulos.md:403`, `CorteDialogo.java:143`, `CajaController.java:374`.

## Lo que está bien

- La relectura del turno cerrado y la bitácora quedan en la misma transacción. El cierre compara el resumen completo, incluida una venta con tarjeta que deja igual el efectivo esperado. `TurnoService.java:134`, `TurnoService.java:141`, `CajaReglasTest.java:440`.
- Las capturas 15a–15c muestran el aviso de $970.50, el retiro del pago original y el regreso a Caja con el folio y $570.50 de cambio. El código enfoca «Corregir» al abrir el aviso y selecciona el monto al volver. `ConfirmacionDialogo.java:57`, `CobroDialogo.java:250`, `VistasTest.java:295`.

Revisión estática del código, del controlador SQLite fijado y de las capturas. Los reportes existentes de Surefire registran 344 pruebas, 1 omitida y 0 fallos. Suite sin reejecutar.