# Respuesta de Opus · seccionC · ronda 2 (Astra CAMBIOS, Sol CAMBIOS, Sonnet APROBADO con 3 BAJA)

Pruebas: **138**, todas pasan (dos corridas seguidas). Nuevas en `JefeCatalogoTest`:
`unConteoDetectaMovimientosAunqueElSaldoQuedeIgual`, `unaMermaNegativaSeRevisaSiLaExistenciaCambioDesdeQueSeConfirmo`;
`VistasTest.jefeCatalogoEInventario` paso 3b (captura `9c2`): conflicto de edición en pantalla.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (el formulario se ponía al día con una lectura distinta a la comparada) | `ProductoDesactualizadoException` trae `vigente()`: la MISMA versión que comparó el servicio. El formulario se pone al día con ella: los campos que el jefe dejó como estaban toman el valor nuevo (p. ej. la marca de alcohol), los que capturó se conservan, y si un campo cambió en ambas ventanas se le pide revisarlo. Prueba de pantalla 3b: otra ventana marca alcohol, el jefe cambia el nombre → aviso, la casilla se pone al día sola, el segundo Guardar conserva ambos cambios. |
| Sol 2 / Astra 1 (rótulo "Costo por pieza/kilo" desactualizado) | La etiqueta del costo se actualiza con la unidad vigente; si la unidad cambió, **se vacían cantidad y costo** para recapturarlos ("Vuelve a escribir la cantidad y el costo"). El ajuste vacía su cantidad igual. El aviso final usa la unidad **del movimiento guardado** (`CambioExistencia.unidad`). |
| Sol 3 (merma negativa confirmada sobre otra existencia) | La merma manda la `Referencia` vista; si la existencia cambió y el resultado sería negativo, `InventarioDesactualizadoException` muestra la nueva cifra y se confirma otra vez. Prueba: `unaMermaNegativaSeRevisaSiLaExistenciaCambioDesdeQueSeConfirmo`. |
| Sol 4 (conteo con saldo igual tras movimientos) | `Referencia(existencia, ultimoMovimientoId)`, leída al abrir el diálogo (`InventarioService.referencia`). El conteo compara ambos dentro de la transacción: una venta y una entrada iguales ya no pasan inadvertidas ("la existencia sigue en 20, pero hubo ventas o entradas"). Prueba: `unConteoDetectaMovimientosAunqueElSaldoQuedeIgual`. |
| Sol 5 (falla técnica al recargar tras guardar) | `VistaSeccion.intentar` también atrapa fallas técnicas (detalle a la consola, mensaje claro); al venir de un guardado, `confirmar` dice que el cambio **sí se guardó** y cómo actualizar la vista. No llega al manejador global con "intenta de nuevo". |
| Astra 2 (ayuda del costo) | "Un costo mayor que cero actualiza el del producto. Vacío o 0: se conserva el anterior." |
| Sonnet 1 (el modo "ver todos" se perdía al recargar) | Solo se vuelve al historial del producto cuando el jefe elige OTRO producto. |
| Sonnet 2 (Pieza/Kilo sin refrescar tras el conflicto) | Se recalcula `unidadFija` al ponerse al día. |
| Sonnet 3 (orden con acentos) | Las listas se ordenan con el nombre normalizado ("Águila" junto a "aguacate"). |
