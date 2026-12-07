VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest='RespaldoServiceTest,FranjaRespaldoTest'`: 28 + 5 pruebas, 0 fallos. Verificó el orden de
candados (monitor del servicio → `Sesion` → base en `respaldarAhora`; `trasCorte` nunca toma `Sesion`; nadie toma
`Sesion` y luego el monitor: sin ciclo), esperas acotadas en hilos de fondo, el resultado en memoria y `franja()`. Sin
desacuerdos de criterio.

1. [BAJA] `alTerminarTrasCorte.run()` se ejecuta dentro del monitor: hoy solo hace `Platform.runLater`, pero es frágil.
   Sugerencia: avisar fuera del bloque.
2. [BAJA] Con la bitácora ilegible, `franja()` ignora `enCurso` y ofrece reintentar mientras otra copia se guarda.

Choques: ninguno.
