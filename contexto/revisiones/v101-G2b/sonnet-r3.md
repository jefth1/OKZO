# G2b · Revisión de código · Sonnet · ronda 3 (verificación)

Alcance: `respuesta-r2.md` (lectura; sin Maven ni cambios).

## Verificación

- **`TurnoService.cerrar`**: devuelve el resultado de `bd.enTransaccion`, con `turnos.buscar(turnoId).orElseThrow()` como
  última sentencia de la lambda, después de `turnos.cerrar` y de la bitácora. La lectura ve el cierre propio (misma
  conexión y transacción). Si la lectura o el commit fallan, todo se deshace y el turno sigue abierto, de modo que el
  mensaje «sigue abierto» de `CorteDialogo` es cierto en todos los casos. Las validaciones previas (efectivo, turno,
  pausadas, resumen completo) y su orden no cambiaron. Misma forma que `resumen()`, que ya devolvía valor desde
  `enTransaccion`.
- **`CorteDialogo.confirmado`**: la emisión va dentro del `try` y todos los `catch` terminan en `return`; `aceptar(cerrado)`
  queda fuera, así que un fallo de la caja después del cierre ya no se anuncia como «sigue abierto». `cerrado` está
  asignado en todo camino que llega a `aceptar` (el compilador lo exige).
- **`CobroDialogo.cobrar`**: igual: `cobrada` se asigna dentro del `try`, los cuatro caminos de error (ticket cambiado,
  toma perdida, validación, técnico) retornan, y `aceptar(cobrada)` va fuera. `TomaPerdidaException` conserva su
  tratamiento (`cerrarConAviso`).

## Hallazgos

Ninguno.

Veredicto: APROBADO
