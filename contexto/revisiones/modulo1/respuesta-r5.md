# Respuesta de Opus · modulo1 · ronda 5

Estado: **Astra APROBADO** (r5) · **Sonnet APROBADO** (r5) · Sol con cambios (r5). La ronda 6 es solo de Sol.
Pruebas: 44 de 44, suite completa dos veces seguidas sin fallos.

## Sol 1 (MEDIA) · tienda ya configurada con el formulario incompleto
- `terminar()` comprueba **primero** `requiereConfiguracionInicial()`: si la tienda ya se configuró, ofrece de
  inmediato «Ir al inicio de sesión» (método `ofrecerIrAlLogin`), sin validar ni pedir datos. La comprobación
  transaccional del servicio se conserva (si la tienda se configura mientras se llena el formulario, el rechazo
  del servicio también lleva a `ofrecerIrAlLogin`).
- La prueba `siOtraVentanaYaConfiguroLaTiendaSeOfreceIrAlLogin` ahora usa el **formulario vacío**.
- La prueba del nombre repetido usa una base nueva (tienda sin configurar).

## Sol 2 y Astra 1 (BAJA) · «Quitar seleccionado»
- Solo se oculta el aviso de **nombre repetido**, y solo si ya no queda ningún cajero con el nombre del jefe
  (`avisoDeNombreRepetido` + `cajeroConNombreDelJefe()`). El aviso de "cajero sin agregar" se mantiene.

## Sonnet 1 (BAJA) · prueba directa de NO_DISPONIBLE
- Se agrega en la sección D, cuando exista "desactivar usuario" (entonces el caso es alcanzable y se prueba
  desactivando entre la lectura y la autenticación). Anotado para esa sección.
