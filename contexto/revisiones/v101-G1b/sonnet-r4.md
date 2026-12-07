VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest='RespaldoServiceTest'`: 26 pruebas, 0 fallos. Verificó `Guardado`, la constancia con nombre,
`rotar()` con confirmados (sin bitácora no borra nada), `corteSinRespaldo` con el mayor N, `ultimo()` desde bitácora,
`corteGuardadoSinConstancia` y el sondeo de enlaces.

1. [BAJA] «Guardado sin constancia» oculta «Reintentar», aunque el fallo de anotar puede ser pasajero; además el estado
   vive en memoria y tras reiniciar vuelve el aviso con reintento. Sugerencia: dejar el botón también ahí.
2. [BAJA] `sinEnlaces` también trataría como «sin enlaces» un disco lleno al crear la entrada del enlace (raro; la causa
   queda en la excepción).

Choques: ninguno.
