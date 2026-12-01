# Sección A (Caja: datos y servicios) · Resumen de revisión — APROBADO

| Ronda | Sol (UX y seguridad) | Sonnet (código) |
|-------|----------------------|-----------------|
| 1 | Cambios (6 alta, 7 media, 2 choques) | **Aprobado** (7 baja, corregidos) |
| 2 | Cambios (4 alta, 3 media) | Cambios (2 media, 2 baja) |
| 3 | Cambios (1 alta, 3 media) | Cambios (1 media, 1 baja) |
| 4 | Cambios (2 media) | **Aprobado** |
| 5–9 | Cambios (1–2 media por ronda: carreras entre dos ventanas con una venta reanudada) | — |
| 10 | **Aprobado** (1 baja, prueba agregada) | — |

(Astra no participa: la sección no tiene pantallas.)

## Lo más importante que cambió gracias a la revisión
- **Autorización del jefe** de un solo uso, para una operación y un inicio de sesión, que vence a los 2 minutos;
  solo `AuthService` puede crearla.
- **Catálogo vigente** al agregar y al cobrar (producto activo, alcohol, precio).
- **Dinero:** pagos validados en orden, tarjeta solo con los últimos 4 dígitos, total máximo y aritmética
  comprobada, ticket de $0.00, reembolso a granel acumulado (restos de $0.00 incluidos).
- **Corte coherente:** se confirma contra el turno y el efectivo esperado que vio el cajero.
- **Ventas reanudadas** que no se pierden si la app se cierra (estado REANUDADA + toma), sin duplicados entre
  ventanas; toda operación comprueba la toma primero, dentro de su transacción.
- **Integridad:** rollback probado de un cobro a medias; todo cambio de existencias deja su movimiento.

Pruebas al cierre: 105 (suite completa varias veces sin fallos).
Límite aceptado y documentado: el instante entre operaciones de un ticket en memoria (ver `respuesta-r9.md`).
