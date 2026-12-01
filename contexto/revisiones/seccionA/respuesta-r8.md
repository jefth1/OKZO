# Respuesta de Opus · seccionA · ronda 8

Pruebas: **104**, todas pasan (suite completa dos veces seguidas).

## Sol 1 (MEDIA) y choque
- **Escanear (`agregar`)**: la toma y el turno se comprueban en **una sola transacción IMMEDIATE**, la toma primero.
- **F3 (`cambiarCantidad`)**: primero las validaciones puras del renglón (cantidad e importe); después, en **una sola
  transacción**: toma → turno → alcohol (si sube) → bitácora (si baja). El ticket cambia solo tras confirmar.

Con esto, **todas** las operaciones sobre un ticket siguen el mismo patrón: la toma se comprueba como primer paso
dentro de la misma transacción que valida el turno y escribe:

| Operación | Dentro de una transacción |
|-----------|---------------------------|
| Escanear | toma → turno |
| F3 | toma → turno → alcohol / bitácora |
| Supr | toma → bitácora (no depende del turno) |
| Pausar | toma → turno → guardar |
| Cancelar | toma → jefe activo → resolver toma → autorización → bitácora |
| Cobrar | toma → turno → catálogo / alcohol → folio, pagos, existencias |

Sobre la prueba del intervalo: igual que en la ronda 7, reproducirlo exigiría un gancho de pruebas en el código de
producción. La garantía es estructural (comprobación de la toma como primer paso de cada transacción IMMEDIATE).
