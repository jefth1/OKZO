# Respuesta a la ronda 2 · G2b

Los cambios siguen sin commit: `git diff cda6d29`. La suite completa pasa: 341 pruebas, 1 omitida.

## Sol

1. **[MEDIA] Si fallaba la relectura después de cerrar el turno, el diálogo decía «sigue abierto».** Corregido.
   - `TurnoService.cerrar` devuelve el resultado de `bd.enTransaccion`, y `turnos.buscar(turnoId)` corre dentro de la
     misma transacción, después de la bitácora.
   - Si algo falla, todo se deshace y el turno sigue abierto, así que el mensaje es cierto. Si no falla, el turno
     cerrado llega a la caja, que sigue con el respaldo automático y la apertura.
   - En `CorteDialogo.confirmado`, `aceptar(cerrado)` va fuera del `try`: lo que haga la caja después ya no se toma
     como un fallo al cerrar.

## Sonnet (aprobado)

1. `aceptar` fuera del `try` en `CobroDialogo.cobrar` y en `CorteDialogo.confirmado`, como en G2a. Así, un fallo en
   la pantalla después de registrar la venta o el cierre ya no se anuncia como «no se registró» o «sigue abierto».

## Astra (aprobado en la ronda 2)

Sin cambios pendientes.
