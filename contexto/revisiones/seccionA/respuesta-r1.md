# Respuesta de Opus · seccionA · ronda 1

Estado: **Sonnet APROBADO** (r1, 7 BAJA) · **Sol con cambios** (r1). Se corrigió todo, incluidos los BAJA de Sonnet.
Pruebas: **90**, todas pasan (suite completa dos veces seguidas). Nueva clase `CajaReglasTest` (22 pruebas),
una por cada hallazgo.

V3 aún no se publica (la base real de la tienda está en V1), por eso se ajustó en el mismo script.

## Sol
| # | Corrección |
|---|------------|
| 1 | `Autorizacion` es ahora clase anidada de `AuthService` con **constructor privado** (nadie más puede crearla). Lleva la **operación** (`CANCELAR_VENTA`, `CANCELAR_PAUSADA`, `DEVOLUCION`) y la **sesión** que la pidió; `consumir` rechaza otra operación, otra sesión, uso repetido y vencimiento **desde el instante exacto** de los 2 minutos. Se consume como último paso antes de escribir, dentro de la transacción (Sonnet 1). |
| 2 | `agregar` relee el producto por id (activo, alcohol, precio vigente). `cobrar` relee dentro de la transacción: producto inexistente o inactivo → "quítalo del ticket"; alcohol si el catálogo **o** el renglón lo marcan. |
| 3 | Reembolso por importe acumulado (`importeADevolver`): lo que corresponde a todo lo devuelto menos lo ya reembolsado. Se permiten reembolsos de $0.00 (CHECK `>= 0` en V3). Prueba con 13 g a $1.00/kg: 6 g → $0.01, 7 g → $0.00, existencias completas. |
| 4 | `Ticket.totalCentavos` con `Math.addExact`; total máximo $1,000,000.00; cada cambio se deshace si excede o desborda; importe de renglón desbordado → mensaje de negocio. |
| 5 | El ticket queda ligado a su turno (rechaza cobrar o modificar en otro turno). `resumen()` se lee en una transacción. `cerrar(turnoId, contado, esperadoConfirmado)`: si cambió el turno o el esperado → `CorteDesactualizadoException` y se pide confirmar de nuevo. |
| 6 | Reanudar marca la venta como **REANUDADA** (no la borra; `UPDATE ... WHERE estado = 'PAUSADA'` impide que dos ventanas la tomen). Se elimina en la misma transacción que la cobra, la vuelve a pausar o la cancela. `recuperarReanudadas()` (al entrar a Caja) la devuelve a pausadas tras un cierre inesperado. El corte cuenta PAUSADA + REANUDADA como pendientes. |
| 7 | Pagos validados **en orden** contra el saldo restante (efectivo $80 y luego tarjeta $50 sobre $100 → rechazado). |
| 8 | Total $0.00: se cierra **sin pagos**; con pagos se rechaza. Un peso cuyo importe sería $0.00 (precio > 0) no se agrega. |
| 9 | `Ticket.agregar` valida la cantidad recibida **antes** de combinarla. |
| 10 | Reducir/quitar: se escribe la bitácora primero y luego se modifica el ticket. |
| 11 | `pausadas`, `ventasDelTurno`, `resumen` y `buscar` (devolución) exigen sesión activa. |
| 12 | Efectivo contado con límite técnico de $10,000,000.00 (el del fondo sigue en $100,000.00). |
| 13 | `VentaDetalle` incluye `cambioCentavos` y la lista de `pagos` (método, monto, referencia). |
| Choque 1 | Nueva columna `bitacora.autorizo_id` (V3) y `BitacoraDAO.registrar(usuario, autorizo, evento, detalle)`; cancelaciones y devoluciones guardan el **id** del jefe. |
| Choque 2 | `ProductoDAO.insertar` rechaza existencia ≠ 0; la existencia inicial entra como movimiento ENTRADA (así lo hacen las pruebas; la sección C lo usará en Productos). |

## Sonnet (BAJA)
| # | Corrección |
|---|------------|
| 1 | La autorización se consume al final; prueba `unErrorCorregibleNoGastaLaAutorizacion`. |
| 2 | Cantidades nulas → `ValidacionException` (prueba). |
| 3 | Con horario que cruza la medianoche, después de las 00:00 también se revisa la ley seca del día en que empezó la jornada (lo más restrictivo); prueba. |
| 4 | Igual que Sol 2. |
| 5 | Igual que Sol 6. |
| 6 | Igual que Choque 1; se eliminó `Evento.AUTORIZACION_JEFE` (sin uso). |
| 7 | Pruebas nuevas: rollback de un cobro que falla a medias (trigger que aborta el movimiento: no queda venta, la existencia no cambia y el folio no se gasta); alcohol al subir cantidad con F3; restricciones de V3 (dos turnos abiertos, COBRADA sin folio); movimientos de existencias (signo, tipo, referencia). |
