# Respuesta a la ronda 3 · G2b (desde aquí, rondas de verificación)

Los cambios siguen sin commit: `git diff cda6d29`. La suite completa pasa: 344 pruebas, 1 omitida.

## Sol

1. **[ALTA] `commit()` de sqlite-jdbc confirma y después abre otra transacción IMMEDIATE.** Corregido en
   `ConexionBD.enTransaccion`, que es la base de todas las escrituras.
   - La conexión queda en autocommit y la transacción se abre y confirma a mano: `BEGIN IMMEDIATE`, la operación y
     un único `COMMIT`. Después ya no se abre nada.
   - Si el `COMMIT` falla, la transacción sigue abierta y se hace `ROLLBACK`, así que «no se registró» es cierto.
   - Un fallo al cerrar la conexión después de confirmar se registra en la consola y el resultado se devuelve igual.
     Sin confirmar, el error que se lanza es el de la operación.
   - `Traslado` ya usaba el mismo patrón (`BEGIN IMMEDIATE` manual), y las pruebas de concurrencia existentes siguen
     pasando.
   - Pruebas nuevas en `ConexionBDTest`, con la conexión real envuelta en un proxy:
     - `confirmaUnaSolaVezSinAbrirOtraTransaccion`: guarda y se llama 0 veces al `commit()` de JDBC.
     - `unFalloAlCerrarDespuesDeConfirmarNoConvierteLoGuardadoEnError`: el cierre falla, se devuelve el resultado y
       la fila quedó.
     - `siLaOperacionFallaNadaQuedaGuardadoYSePuedeVolverAEscribir`: se revierte y el candado se suelta.
   - Con el código anterior, las dos primeras fallaban.
   - Documentado en `02-arquitectura.md` y en la nota de G2b de `05-modulos.md`.
