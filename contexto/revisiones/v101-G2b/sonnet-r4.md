# G2b · Revisión de código · Sonnet · ronda 4 (verificación)

Alcance: `ConexionBD.enTransaccion` (BEGIN IMMEDIATE / COMMIT a mano) y `ConexionBDTest`, según `respuesta-r3.md`.
Lectura únicamente; para el punto de `executeBatch` se inspeccionó con `javap` el bytecode de `sqlite-jdbc` 3.47.1.0
(`~/.m2`, copia extraída en `/tmp`), sin tocar el árbol ni correr Maven.

## Verificación

- **`executeBatch` con la conexión en autocommit y una transacción manual abierta**: en 3.47.1.0, `DB.executeBatch`
  termina con `ensureAutoCommit(autoCommit)`; con `autoCommit == true` llama a `ensureAutocommit(begin, commit)`, que
  ejecuta primero `begin;` y solo si ese paso termina en DONE ejecuta `commit;`. Dentro de nuestro `BEGIN IMMEDIATE`
  el `begin;` falla («cannot start a transaction within a transaction»), el código hace `reset` de ambos y retorna sin
  lanzar ni confirmar. Es decir, el batch no confirma antes de tiempo ni rompe la transacción. Esto coincide con que los
  tres `executeBatch` de los DAO (`VentaDAOSQLite` x2, `DevolucionDAOSQLite`) corren dentro de `enTransaccion` y la
  suite completa (344) pasa.
- **`usar()` anidado**: sin cambios; con `transaccion` fijado reutiliza la misma conexión y los errores suben hasta el
  `enTransaccion` externo, que es el único que hace `ROLLBACK`. `enTransaccion` anidado también delega en `usar`.
  `transaccion.set(c)` ocurre después del `BEGIN` y `remove()` en el `finally` interno, antes de cerrar.
- **Ningún otro código usa `commit()/rollback()/setAutoCommit` de JDBC** en `src/main` salvo `enLectura`, que no cambió
  (DEFERRED, `setAutoCommit(false)` y `rollback()` final tolerante). No hay savepoints.
- **`ROLLBACK` cuando SQLite ya deshizo la transacción** (p. ej. error grave que la aborta): `ejecutar(c, "ROLLBACK")`
  lanza «no transaction is active»; `revertir` lo agrega como suprimido al error original, que es el que sube. Si la
  conexión ya está cerrada, `isClosed()` evita el intento; si `isClosed()` mismo lanza, también queda suprimido.
- **Si falla el `COMMIT`** (la transacción sigue abierta): `confirmada` queda en false, se revierte y se lanza el error;
  «no se registró» es cierto. Si falla el `BEGIN IMMEDIATE` (ocupado): ocurre antes del `try` interno, no hay
  transacción ni `transaccion.set`, se cierra la conexión y sube `DatosException`.
- **`busy_timeout`**: se fija en la configuración de la conexión (`setBusyTimeout(5000)`) al abrirla, y el `BEGIN
  IMMEDIATE` manual toma el candado de escritura con ese mismo manejador de ocupado, como antes lo hacía el driver. La
  espera de 5 s se conserva (el comentario del código lo dice).
- **Cierre**: `cerrar` va en el `finally` externo, después de todo; con la transacción confirmada, un fallo de `close()`
  se registra en consola y se devuelve el resultado; sin confirmar se ignora para no tapar el error real. Un `Error`
  (no `Exception`) escapa sin `ROLLBACK`, pero `close()` deshace lo abierto, igual que antes.
- **Documentación del `commit()` de JDBC**: `JDBC3Connection.commit` ejecuta `commit` y luego la transacción IMMEDIATE
  siguiente, que es la ventana de fallo que describe Sol; el diseño nuevo la elimina.
- **Pruebas**: `confirmaUnaSolaVezSinAbrirOtraTransaccion` (0 llamadas a `commit()` de JDBC),
  `unFalloAlCerrarDespuesDeConfirmarNoConvierteLoGuardadoEnError` y
  `siLaOperacionFallaNadaQuedaGuardadoYSePuedeVolverAEscribir` cubren lo central. `abrir()` visible al paquete y la
  subclase anónima son un cambio de visibilidad mínimo.

## Hallazgos

1. **[BAJA, sin acción requerida] Cobertura**: no hay prueba de los dos caminos de error nuevos de `revertir` (ROLLBACK
   con «no transaction is active» y COMMIT que falla). La lógica es corta y está verificada por lectura; si se quiere,
   un proxy que haga fallar `execute("COMMIT")` y compruebe que se lanza `DatosException` y que lo escrito no queda.
2. **[INFO]** Todo el comportamiento depende de que `ensureAutocommit` de `sqlite-jdbc` siga siendo no-op dentro de una
   transacción abierta (verificado en 3.47.1.0). Al subir la versión del driver conviene mantener una prueba de un
   `executeBatch` dentro de `enTransaccion` que falle y revierta (las pruebas de venta ya lo ejercitan indirectamente).

Ninguno bloquea.

Veredicto: APROBADO
