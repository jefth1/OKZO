# G2b · Revisión de código · Sonnet · ronda 5 (verificación)

Alcance: `respuesta-r4.md`: `ConexionBD.control` y `ConexionBDTest`. Lectura; el bytecode de `sqlite-jdbc` 3.47.1.0 se
volvió a inspeccionar con `javap` (copia extraída en `/tmp`), sin tocar el árbol ni correr Maven.

## Verificación

- **`DB.exec(String, boolean)`** (bytecode): prepara la sentencia, la ejecuta con un solo `step`; si devuelve DONE (101)
  llama a `ensureAutoCommit(autoCommit)` con el argumento recibido, y `ensureAutoCommit(false)` retorna de inmediato (su
  primera instrucción es `if (!autoCommit) return`). ROW (100) cierra la sentencia sin más; cualquier otro código llama
  `throwex` y la sentencia se cierra en el `finally`. Con `exec(sql, false)` no corre, pues, el `begin;`/`commit;` de
  autocommit que sí agrega `Statement.execute` tras cada sentencia (ahí `ensureAutoCommit(true)` ejecuta
  `ensureAutocommit(begin, commit)`). Después del `COMMIT` ya no hay ninguna sentencia más que pueda lanzar.
- **`COMMIT` fallido**: `exec` lanza `SQLException` vía `throwex` sin ninguna otra operación; en SQLite un `COMMIT`
  rechazado por ocupado deja la transacción abierta, así que el `ROLLBACK` posterior la deshace. Si el error fue de los
  que SQLite aborta por sí mismo (disco lleno, E/S), el `ROLLBACK` responde «no transaction is active» y se agrega como
  suprimido: el error original es el que sube y `confirmada` sigue en `false`. En ambos casos «no se registró» es cierto
  (y en el peor caso `close()` deshace lo que quedara abierto).
- **`control`**: `c.unwrap(SQLiteConnection.class).getDatabase().exec(sql, false)`. Con la conexión real (producción) y
  con el proxy de la prueba (que delega `unwrap` en la conexión real) devuelve la misma `SQLiteConnection`; las tres
  sentencias de control (`BEGIN IMMEDIATE`, `COMMIT`, `ROLLBACK`) usan la misma ruta. No hay `module-info`, así que el
  acceso a `org.sqlite.core.DB` no tiene restricciones de módulos. `DB.exec` es `synchronized` sobre la misma `DB` que
  usan las demás sentencias de la conexión: sin interbloqueos nuevos (un solo hilo por conexión).
- **Lo demás de r4 se mantiene**: `BEGIN` antes de fijar `transaccion` (si falla, solo se cierra la conexión),
  `busy_timeout` de la conexión aplica al `BEGIN IMMEDIATE` (es el manejador de ocupado de SQLite), `executeBatch` y los
  `usar()` anidados sin cambios, `enLectura` intacto. Sigue habiendo una dependencia explícita de la versión del driver
  (fijada en el pom y anotada en el Javadoc de `control`).
- **Pruebas**: `confirmaUnaSolaVezSinAbrirOtraTransaccion` ahora envuelve también los `Statement` y comprueba que
  ningún `BEGIN`/`COMMIT`/`ROLLBACK` pasa por ellos, con un control positivo (el proxy sí ve el `INSERT`). La prueba
  nueva del lote (3 filas por `executeBatch` + un `INSERT` y una excepción) verifica que nada queda guardado, lo que
  detectaría una versión futura del driver que confirmara al terminar el lote. Cierra mi nota informativa de r4.

## Hallazgos

1. **[BAJA, sin acción requerida]** Sigue sin haber prueba de los caminos «`COMMIT` que falla» y «`ROLLBACK` ya deshecho».
   La lógica es corta y está verificada en el bytecode y por lectura; no bloquea.

Veredicto: APROBADO
