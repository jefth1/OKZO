VEREDICTO: APROBADO

Verificación del diff 9c27ec5. `mvn -q clean test` código 0, 157 pruebas. No modificó archivos.

## Hallazgos
1. [BAJA] `AuthService.entrar` aún lee `usuario` antes de la transacción, solo para `esJefe()` en el mensaje de
   rechazo; el rol no cambia. Sin acción.

## Respuestas
Bloqueo y conteo de fallos se mantienen con el usuario releído; la versión sale de la misma transacción; el login
usa `entrar`; `horaOpcional`/`sincronizarHora` correctos; truncado a minutos antes de comparar; Cambiar PIN para
desactivados habilitado; `usuarioParaSalir` de paquete.

## Choques
Ninguno.
