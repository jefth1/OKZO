# Módulo 1 · Resumen de revisión — APROBADO

| Ronda | Astra (UI) | Sol (UX y seguridad) | Sonnet (código) |
|-------|-----------|----------------------|-----------------|
| 1 | Cambios (5 media, 1 baja) | Cambios (4 alta, 6 media) | Cambios (3 media, 6 baja) |
| 2 | Cambios (2 media, 2 baja) | Cambios (2 alta, 3 media) | Cambios (1 media, 4 baja) |
| 3 | Cambios (1 media, 1 baja) | Cambios (1 alta, 2 media) | Cambios (1 media, 2 baja) |
| 4 | **Aprobado** (2 baja) | Cambios (2 media) | Cambios (1 media) |
| 5 | **Aprobado** (1 baja) | Cambios (1 media, 1 baja) | **Aprobado** (1 baja) |
| 6 | — | **Aprobado** (1 baja, corregido) | — |

## Lo más importante que cambió gracias a la revisión
- **Seguridad:** permisos de jefe tomados de la sesión y releídos de la BD; bloqueo por intentos persistente y
  atómico (probado con dos ventanas a la vez); autorización del jefe para Caja con contrato "fuera de transacción";
  bitácora de auditoría; transacciones IMMEDIATE; errores técnicos sin detalles para el usuario.
- **Dinero:** `Dinero.aCentavos` ya no convierte "12,50" en $1,250.00.
- **UI:** contraste verificado automáticamente (texto ≥ 4.5, indicadores ≥ 3); anillo de foco distinto de la
  selección; todo en `em`; PIN con 4 posiciones; pastilla en la barra; miniaturas redondeadas.
- **UX:** Cancelar/Esc en el asistente sin perder el panel; avisos junto a cada campo; salida al login si otra
  ventana ya configuró la tienda; flechas del teclado sincronizadas.
- **Actualización segura** de la base real de la tienda (V1 → V2) probada con datos.

Pruebas al cierre: 44, todas pasan (suite repetida varias veces sin fallos).
Pendiente heredado para la sección D: prueba de `NO_DISPONIBLE` al desactivar usuarios.
