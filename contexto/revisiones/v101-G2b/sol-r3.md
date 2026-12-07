VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `ConexionBD.java:75` — El cobro y el corte pueden quedar guardados aunque la pantalla indique que fallaron. En la versión fijada en `pom.xml:54`, `commit()` ejecuta `COMMIT` y después abre otra transacción. OKZO usa `BEGIN IMMEDIATE`. Si otra conexión toma el bloqueo de escritura entre ambos pasos y lo mantiene hasta agotar la espera, `commit()` lanza una excepción cuando los cambios ya están guardados. El `rollback()` de `ConexionBD.java:83` no puede revertirlos. [Código de sqlite-jdbc](https://github.com/xerial/sqlite-jdbc/blob/3.47.1.0/src/main/java/org/sqlite/SQLiteConnection.java#L445-L453) · [Transacciones de SQLite](https://www.sqlite.org/lang_transaction.html#deferred_immediate_and_exclusive_transactions)

   Por qué importa: `CobroDialogo.java:288` dice que la venta no se registró e invita a reintentar. Como el ticket nuevo se limpia después de que retorna la transacción, el reintento puede generar otro folio y descontar inventario dos veces (`VentaService.java:308`, `VentaService.java:317`). En el corte, el mismo fallo produce el aviso «sigue abierto» para un turno ya cerrado (`CorteDialogo.java:140`).

   Sugerencia: Terminar la transacción de `ConexionBD` con una operación que confirme una sola vez, sin abrir otra transacción. Preservar el resultado confirmado si falla la liberación de la conexión y cubrir ese caso con una prueba que compruebe que el cobro no se ofrece para reintento.

## Choques con el resto del proyecto

Un corte confirmado que cae en ese manejo de errores omite el respaldo automático y la apertura del siguiente turno. Ambas acciones dependen de la devolución del resultado a Caja (`CorteDialogo.java:143`, `CajaController.java:374`, `contexto/05-modulos.md:403`).

## Lo que está bien

- El corte compara el resumen completo antes de escribir. La relectura del turno cerrado y la bitácora quedan dentro de la misma transacción, lo que corrige el fallo de relectura señalado en la ronda 2 (`TurnoService.java:134`, `TurnoService.java:141`). La prueba cubre una venta con tarjeta que mantiene igual el efectivo esperado (`CajaReglasTest.java:440`).
- Para un cambio mayor a $500.00, Enter empieza en «Corregir». Enter y Esc retiran el último pago y dejan su monto listo para corregir, conservando los demás. Las capturas 15a–15c muestran el aviso, la corrección y el regreso a Caja con el folio y el cambio final (`ConfirmacionDialogo.java:71`, `CobroDialogo.java:228`, `CobroDialogo.java:250`, `VistasTest.java:295`).

Revisión estática del código, la dependencia fijada y las capturas. Suite sin reejecutar.