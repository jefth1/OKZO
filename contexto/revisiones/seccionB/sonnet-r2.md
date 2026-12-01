VEREDICTO: APROBADO

Pruebas: `mvn -q clean test` dos veces: 107 pruebas, 0 fallos.

## Hallazgos
1. [BAJA] DevolucionDialogo.enfoqueInicial — tras cerrar la autorización el foco vuelve al folio, no a la cantidad que se capturaba. (Corregido después: primera cantidad editable si hay venta cargada.)
2. [BAJA] VistasTest — la prueba del foco anidado usa un diálogo de prueba, no Pausadas/Devolución con Autorización encima; por lectura el caso real es correcto.

## Choques con el resto del proyecto
Ninguno.

## Lo que está bien
Foco al diálogo de abajo sin referencias colgadas; apertura obligatoria sin callejón; corte sin NullPointerException; devolución sin venta vieja; aviso al reanudar; TomaPerdida en cobro cierra con aviso; pruebas nuevas.
