VEREDICTO: APROBADO

Verificación del diff 464b199. `mvn -q clean test` código 0, 158 pruebas. No modificó archivos.

## Hallazgos
1. [BAJA] `quitarLeySeca(null)` lanzaría NPE; la pantalla siempre pasa el día elegido. Sin acción.

## Respuestas
`exigirUsuario()` es lo primero dentro de la transacción de `autorizarJefe`: un rechazo no cuenta intentos ni escribe
bitácora; el contrato "fuera de transacción" sigue. `quitarLeySeca` busca, compara y borra dentro de la transacción
IMMEDIATE; la pantalla avisa en la tarjeta y refresca la lista.

## Choques
Ninguno.
