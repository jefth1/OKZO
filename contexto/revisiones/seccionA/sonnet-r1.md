VEREDICTO: APROBADO

Pruebas: `mvn -q clean test` sin fallos (68 pruebas).

## Hallazgos
1. [BAJA] DevolucionService/VentaService — la `Autorizacion` se consume antes de validar; un error corregible obliga a pedir otra vez la contraseña del jefe.
2. [BAJA] DevolucionService — valores nulos en el mapa de cantidades lanzan NullPointerException en vez de ValidacionException.
3. [BAJA] ReglaAlcoholService — con horario que cruza la medianoche, después de las 00:00 se consulta la ley seca del día siguiente, no la del día en que empezó la jornada.
4. [BAJA] VentaService.cobrar — no se vuelve a comprobar que el producto siga activo.
5. [BAJA] VentaService.reanudar — borra la pausada al reanudar; un cierre inesperado pierde la venta.
6. [BAJA] El jefe autorizante se guarda por nombre en el detalle de la bitácora, no por id; `Evento.AUTORIZACION_JEFE` no se usa.
7. [BAJA] Pruebas faltantes: rollback de cobrar a medias, alcohol al subir cantidad con F3, restricciones de V3, movimiento de `moverExistencia`.

## Choques con el resto del proyecto
Ninguno.

## Lo que está bien
Dinero en centavos y cambio correcto; reembolso exacto del resto a granel; folio dentro de la transacción con UNIQUE y CHECK; transacciones atómicas; SQL parametrizado sin doble conteo; alcohol al agregar, al subir cantidad y al cobrar; autorización de un solo uso; un solo turno abierto.
