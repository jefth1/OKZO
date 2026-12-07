# Respuesta a la ronda 4 · G2b (verificación)

Los cambios siguen sin commit: `git diff cda6d29`. La suite completa pasa: 345 pruebas, 1 omitida.

## Sol

1. **[ALTA] El `COMMIT` por `Statement.execute` pasaba por `ensureAutoCommit`.** Corregido. Lo comprobé desensamblando
   `org.sqlite.core.DB` de 3.47.1.0: `exec(String, boolean)` llama a `ensureAutoCommit(autoCommit)` solo si se le pasa
   `true`.
   - Las tres sentencias de control (`BEGIN IMMEDIATE`, `COMMIT` y `ROLLBACK`) van ahora por
     `ConexionBD.control(c, sql)`, que llama a `c.unwrap(SQLiteConnection.class).getDatabase().exec(sql, false)`.
     Es la misma ruta que usa el propio driver para su control de transacciones, y no corre después el
     `begin`/`commit` de autocommit.
   - Tras el `COMMIT` ya no hay ninguna sentencia que pueda lanzar. El cierre de la conexión, si falla, se registra y
     se devuelve el resultado.
   - La prueba `confirmaUnaSolaVezSinAbrirOtraTransaccion` ahora también envuelve los `Statement` y comprueba que
     ningún `BEGIN`, `COMMIT` ni `ROLLBACK` pasa por un `Statement`. Como control, comprueba que el proxy sí ve el
     `INSERT` de la operación.

## Sonnet (aprobado en la ronda 4)

- Nota sobre `executeBatch`: prueba nueva `unLoteDentroDeLaTransaccionSeRevierteCompletoSiAlgoFallaDespues`. Un lote
  y un `INSERT` dentro de `enTransaccion`, seguidos de una excepción, no dejan nada guardado. Si una versión futura
  del driver confirmara al terminar el lote, la prueba lo detecta.
