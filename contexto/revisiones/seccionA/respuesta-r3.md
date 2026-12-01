# Respuesta de Opus · seccionA · ronda 3

Pruebas: **101**, todas pasan (suite completa dos veces seguidas). La ronda 4 es de verificación.

## Sol
| # | Corrección |
|---|------------|
| 1 | Referencias por método (`validarPago`): **tarjeta = vacía o exactamente 4 dígitos** (nunca un número completo), transferencia = folio de hasta 30 caracteres, efectivo = sin referencia. Prueba `deLaTarjetaSoloSeGuardanLosUltimosCuatroDigitos`. |
| 2 | `recuperarReanudadas(ticketEnPantalla)` libera **todas** las REANUDADA del turno salvo la toma del ticket en pantalla (`toma IS NOT ?`); ya no hay prefijo por ejecución. Nueva operación `pausarAlSalir(ticket)` para el cierre de sesión (la usará la sección B). Pruebas `unaReanudadaAbandonadaEnLaMismaEjecucionSeRecupera` y `alSalirDeCajaLaVentaEnCursoSePausa`. |
| 3 | `exigirTomaVigente` (nueva consulta `VentaDAO.tomaVigente`) en F3 y Supr **antes** de auditar; `cancelar` resuelve la toma **antes** de consumir la autorización. El aviso ya no supone que la venta sigue en pausa ("otra ventana la recuperó, la cobró o la canceló; si sigue en pausa, está en F7"). Prueba `conLaTomaPerdidaNoSeAuditanCambiosNiSeGastaLaAutorizacion`. |
| 4 | Nuevo `VentaService.calcularCobro(total, pagos)` **público y sin escritura**: acepta pagos parciales y devuelve `EstadoCobro` (pagado, restante, cambio). `calcularCambio` lo reutiliza y exige saldo cero al cobrar. Prueba `elCalculoDelCobroAceptaPagosParcialesSinGuardar`. |

## Sonnet
| # | Corrección |
|---|------------|
| 1 | Igual que Sol 2. |
| 2 | Igual que Sol 3 (cancelar resuelve la toma antes de consumir). |
