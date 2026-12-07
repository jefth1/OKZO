VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `RespaldoService.java:619`, `RespaldoService.java:688`, `RespaldoService.java:711` — Una copia nueva puede heredar la constancia de otra. Si el reloj vuelve a una fecha cuyo archivo ya se eliminó al rotar, `publicar()` puede reutilizar el nombre. La rotación acepta cualquier constancia histórica con ese nombre.  
   Por qué importa: Si la copia nueva queda guardada pero falla su constancia, `trasCorte()` llama igualmente a `rotar()` y puede borrar esa copia usando la constancia de la anterior (`RespaldoService.java:222`). La prueba actual usa un nombre sin historial (`RespaldoServiceTest.java:310`).  
   Sugerencia: Vincular cada constancia a un identificador de copia que no se reutilice. Probar una copia sin constancia después de haber rotado otra con el mismo nombre.

2. [MEDIA] `CajaController.java:371`, `CajaController.java:383`, `CajaController.java:404`, `CajaController.java:407` — Si el archivo queda guardado, falla su constancia y la bitácora sigue inaccesible, Caja conserva «Guardando el respaldo del último corte…». Ambos caminos reciben `Guardado`, pero dependen de volver a leer la bitácora para actualizar la franja. Si esa lectura falla, salen sin cambiarla.  
   Por qué importa: El trabajo ya terminó y el cajero sigue esperando, sin el aviso de que debe informar al jefe. La prueba de constancia fallida mantiene disponibles las lecturas (`RespaldoServiceTest.java:330`, `RespaldoServiceTest.java:344`).  
   Sugerencia: Mostrar el resultado de `Guardado` aunque falle la consulta posterior y comprobar el caso en Caja con la bitácora indisponible para escritura y lectura.

3. [MEDIA] `RespaldoService.java:161`, `RespaldoService.java:223`, `RespaldoService.java:271`, `CajaController.java:419` — Al reiniciar OKZO se pierde la distinción entre copia guardada sin constancia y copia fallida. El único registro de la diferencia queda en memoria.  
   Por qué importa: Al volver a Caja, el mismo corte reaparece con «Reintentar respaldo» aunque su archivo siga guardado y el problema haya sido la bitácora.  
   Sugerencia: Conservar un registro duradero de la publicación sincronizada, ligado al archivo y al corte que contiene, para recuperar ese estado al arrancar. Probarlo con una instancia nueva del servicio.

## Choques con el resto del proyecto

La reutilización del nombre permite que la rotación borre una copia sin constancia, en contra de `contexto/05-modulos.md:571`. El aviso tras reiniciar ofrece otra copia cuando el flujo acordado pide avisar al jefe (`contexto/05-modulos.md:586`, `contexto/05-modulos.md:589`).

## Lo que está bien

`corteSinRespaldo()` toma el mayor N de las confirmaciones posteriores al corte. La prueba cubre la llegada tardía de una confirmación con N menor (`RespaldoService.java:258`, `RespaldoServiceTest.java:300`). «Último respaldo correcto» se obtiene de la bitácora (`RespaldoService.java:346`). Verificación estática del código.