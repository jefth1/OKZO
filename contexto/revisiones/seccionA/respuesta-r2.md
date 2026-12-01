# Respuesta de Opus · seccionA · ronda 2

Pruebas: **96**, todas pasan (suite completa dos veces seguidas). V3 se volvió a ajustar en su sitio
(columna `ventas.toma`): la base real de la tienda sigue en **V1** y no hay otra base que haya aplicado V3;
a partir de que V3 se publique, todo cambio irá en V4 (Sonnet 4).

## Sol
| # | Corrección |
|---|------------|
| 1 | `Sesion` genera un **identificador nuevo en cada inicio de sesión** (`Sesion.id()`, UUID). La autorización guarda ese id, exige sesión activa al emitirse y no vale tras cerrar y volver a entrar el mismo usuario. Prueba `laAutorizacionNoSobreviveACerrarYVolverAEntrar`. |
| 2 | El último renglón de una venta reanudada no se puede quitar: "usa Cancelar (F8)" (con jefe). `Ticket.cargar` rechaza cargar otra venta mientras haya un origen pendiente. Prueba `elUltimoProductoDeUnaReanudadaNoSeQuitaSeCancela`. |
| 3 | **Toma** por venta reanudada (`ventas.toma` = prefijo de la ejecución + aleatorio). La recuperación libera solo tomas de otras ejecuciones; resolver (cobrar, pausar, cancelar) borra la venta solo si la toma sigue siendo del ticket (`eliminarReanudada(id, toma)`); si se perdió, `TomaPerdidaException` con mensaje de negocio y el ticket se descarta (la venta sigue guardada en pausadas). Prueba `siOtraVentanaRecuperaLaVentaLaPrimeraPierdeSuTomaSinDanarDatos`. |
| 4 | El cobro toma **una sola lectura del reloj** (`LocalDateTime ahora`) para validar el alcohol de todos los renglones (`ReglaAlcoholService.validar(…, ahora)`) y para fechar la venta (`Fechas.marca(ahora)`). |
| 5 | F3: se valida el renglón completo (`validarCantidad` + `validarImporte`) **antes** de escribir la bitácora. Prueba `reducirAUnPesoQueValeCeroNoDejaRegistroFalso`. |
| 6 | Límite por pago = total máximo del ticket + $10,000 de margen para el cambio. Prueba con efectivo exacto de $125,000.00. |
| 7 | `normalizarPagos`: lista nula = vacía; pago nulo o sin método → `ValidacionException`; la **misma** lista se valida y se guarda. Prueba `unPagoIncompletoSeRechazaConMensaje`. |
| Choque | `TurnoService.abierto()` y `exigirAbierto()` exigen sesión (prueba en `lasConsultasDeCajaExigenSesion`). |

## Sonnet
| # | Corrección |
|---|------------|
| 1 | Igual que Sol 3: la recuperación nunca libera la venta que la misma ejecución tiene en pantalla (prueba: `recuperarReanudadas()` devuelve 0 con el ticket cargado). |
| 2 | Igual que Sol 2. |
| 3 | Igual que Sol 5. |
| 4 | Aceptado como regla (ver arriba). |
