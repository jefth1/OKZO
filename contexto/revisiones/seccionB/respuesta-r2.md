# Respuesta de Opus · seccionB · ronda 1 de Astra y Sol (ronda 2 de Sonnet)

Pruebas: **109**, todas pasan. Capturas nuevas: `8-caja-seleccion`, `8b-caja-enter-unico`, `8c-caja-peso-invalido`,
`8d-devolucion-larga-1000x640` (letra 20, táctil), además de las de `7-*`.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (foco no confinado) | Al abrir un diálogo, `Dialogo` **deshabilita todo lo de abajo** (pantalla de Caja y diálogos inferiores): Tab, Mayús+Tab y Enter no salen del diálogo de arriba. La barra superior también se deshabilita, salvo con la apertura de caja (su salida es "Cerrar sesión"). `CobroDialogo` además verifica que el total no haya cambiado antes de cobrar. |
| Sol 2 (pausa al salir) | `Navegador.alSalir(BooleanSupplier)`: la acción se conserva hasta que sale bien; si falla (o lanza un error), la sesión **no** se cierra y un nuevo intento la repite. Caja: toma perdida → sale (la venta ya está guardada); otro rechazo → explica qué hacer y no cierra sesión. |
| Astra 1 / Sol 3 (cobro) | Métodos enfocables (Tab y flechas), botón **"Agregar pago"**, "Quitar último pago" deshabilitado sin pagos, **efectivo exacto con un solo Enter** (monto vacío, sin pagos previos). Prueba `cajaFlujosDeTeclado` (paso 2). |
| Sol 4 (selección tras escanear) | Se vuelve a pintar la tabla **antes** de seleccionar el renglón devuelto por el servicio. Prueba (paso 1): tras escanear leche y refresco, queda elegido el refresco. |
| Astra 3 / Sol 5 (teclado y táctil) | ↑↓ desde el escaneo eligen renglón; **F4** Ventas del turno; **F10** Corte; botón **"Quitar Supr"**. Barra de teclas actualizada; `04-ux-seguridad.md` actualizado. |
| Astra 4 / Sol 6 (ver detalle) | `DetalleVentaDialogo` de solo lectura (productos, lo devuelto, cada pago, cambio, total) desde Ventas del turno con Enter, doble clic o botón; al cerrarlo, el foco vuelve a la tabla con la misma venta elegida. |
| Astra 2 / Sol 7 (devolución larga) | El cuerpo de **todo** diálogo es desplazable (título y botones siempre visibles) y la tarjeta mide como máximo el 92 % de la pantalla. Al probarlo se encontró que la **columna lateral de Caja no cabía a 1000 × 640 con letra 20 y táctil**: ahora es desplazable. Captura `8d`. |
| Sol 8 (devolución antes del jefe) | Cada cantidad se valida contra lo disponible **antes** de pedir la contraseña; se enfoca el campo inválido. |
| Sol 9 (corte sin confirmación) | El corte pide **confirmación explícita** (`ConfirmacionDialogo`): contado, esperado, diferencia y la consecuencia de cerrar. Si el resumen se actualiza, se vuelve a pedir. |
| Sol 10 (cantidad) | `CantidadDialogo` aplica el cambio **con el diálogo abierto**: un error corregible (p. ej. peso 0) lo deja abierto con lo capturado; toma perdida → se cierra con aviso. Prueba (paso 3). |
| Astra 5 (alineación) | Cifras del corte, del cobro (lista de pagos) y del detalle en columna alineada a la derecha. |
| Astra choque (velo gris) | Nueva sombra `Estacion.SOMBRA` (`-okzo-sombra`) que oscurece en claro y en oscuro; lo deshabilitado bajo la capa no se desvanece (`.capa-base`). |
