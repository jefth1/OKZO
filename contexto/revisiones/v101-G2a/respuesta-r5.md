# Respuesta a la ronda 5 · G2a (verificación)

Los cambios siguen sin commit: `git diff 86e5a75`. La suite completa pasa: 339 pruebas, 1 omitida.

## Sol

1. **[MEDIA] Un fallo técnico al cancelar, después de confirmar, se escapaba sin aviso.** Corregido en
   `CajaController.intentar`, que usan todas las acciones de la caja, cancelar incluida.
   - Atrapa además los `RuntimeException`: registra el detalle en la consola y muestra `FALLO_TECNICO`, «No se pudo
     completar por un problema técnico. Revisa la venta en pantalla y vuelve a intentarlo.». El foco vuelve al
     escaneo.
   - El `refrescar()` posterior va en su propio `try`. Si falla, solo pone «No se pudo actualizar la caja…» cuando no
     hay otro aviso a la vista, así que el de la operación se conserva.
   - La transacción de cancelación se deshace al fallar y el ticket sigue en pantalla, listo para reintentar.

## Sonnet (aprobado en la ronda 5) y Astra (aprobado en la ronda 4)

Sin cambios pendientes de su parte.
