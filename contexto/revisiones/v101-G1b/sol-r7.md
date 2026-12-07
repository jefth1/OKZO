VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:435`, `CajaController.java:381`, `RespaldoService.java:225` — Si ya terminó un intento y la bitácora falla mientras hay otro respaldo en curso, `franja()` ignora `enCurso` y ofrece «Reintentar respaldo». Pulsar el botón encola otra copia detrás de la que ya se está guardando.  
   Por qué importa: Caja muestra el respaldo como pendiente mientras lo guarda y permite iniciar una copia redundante.  
   Sugerencia: Conservar «Guardando…» y ocultar «Reintentar respaldo» mientras `enCurso` sea verdadero, también si falla la lectura. Agregar a `FranjaRespaldoTest.java:33` el caso con `pendiente == null`, `enCurso == true` y un intento previo terminado.

## Choques con el resto del proyecto

`contexto/05-modulos.md:588` indica que la franja muestra «Guardando…» durante el respaldo y ofrece el reintento si falla.

## Lo que está bien

El cambio corrige la atribución de la ronda 6. Copiar, anotar y publicar el resultado compartido se ejecutan bajo el mismo bloqueo (`RespaldoService.java:225`). El aviso «sin constancia» exige que la copia alcance el registro del último corte (`RespaldoService.java:294`, `CajaController.java:451`). Con la bitácora ilegible y el intento terminado, la franja conserva el reintento sin dar el corte por respaldado (`FranjaRespaldoTest.java:33`). La verificación fue estática.