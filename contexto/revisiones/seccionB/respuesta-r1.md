# Respuesta de Opus · seccionB · ronda 1

Pruebas: **107**, todas pasan (suite completa dos veces seguidas).

## Sonnet
| # | Corrección |
|---|------------|
| 1 | `Dialogo` recuerda qué diálogo estaba arriba al abrirse (`debajo`, propiedad `okzo.dialogoActivo` de las capas). Al cerrarse, el foco vuelve al `enfoqueInicial()` del diálogo de abajo (nunca a la barra superior). Prueba con ventana real: Esc en el diálogo de arriba cierra solo ese y el foco queda en el campo del de abajo. |
| 2 | `Dialogo.cerrablePorEsc()`; `AperturaDialogo` devuelve `false`: la apertura no se descarta con Esc (para salir está "Cerrar sesión" en la barra, fuera de la capa). Probado. |
| 3 | `CorteDialogo.cerrarTurno` con `resumen == null` vuelve a cargar (y muestra el motivo si falla) en lugar de lanzar NullPointerException; `cargar()` reinicia `resumen` antes de intentar. |
| 4 | `DevolucionDialogo`: `buscar()` olvida la venta y las líneas **antes** de buscar, y cambiar el texto del folio también las olvida. Prueba: un folio inexistente no deja filas para devolver. |
| 5 | Si reanudar falla después de pausar la venta actual, aviso: "Tu venta anterior quedó en pausa (F7)." |
| 6 | `CobroDialogo`: ante `TomaPerdidaException` se cierra con `cerrarConAviso` y el mensaje aparece en la pantalla de Caja (nuevo `Dialogo.alAviso`, que Caja conecta a su mensaje de error). |

Además: las pruebas de vista desactivan `Platform.implicitExit` para que cerrar una ventana real no apague JavaFX.
