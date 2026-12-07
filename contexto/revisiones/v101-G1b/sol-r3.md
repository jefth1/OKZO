VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `RespaldoService.java:448`, `RespaldoService.java:459`, `RespaldoService.java:481`, `RespaldoService.java:602`, `RespaldoService.java:632` — Si fallan la sincronización de la carpeta y el borrado posterior, el archivo conserva su nombre final. Configuración puede mostrarlo como «Último respaldo correcto» y la siguiente rotación puede contarlo entre los 30 automáticos.  
   Por qué importa: La verificación del contenido no confirma que el nombre haya quedado guardado en disco. Con 30 copias confirmadas, una fallida que conserve su nombre y una nueva correcta, la rotación puede dejar solo 29 confirmadas.  
   Sugerencia: Excluir de la lista y la rotación los archivos cuya publicación falló. Probar el fallo de sincronización seguido de un fallo de borrado.

2. [MEDIA] `RespaldoService.java:215`, `RespaldoService.java:247`, `RespaldoService.java:315`, `RespaldoService.java:369`, `BitacoraDAOSQLite.java:57` — La copia se serializa, pero la confirmación queda fuera del bloqueo. Una copia que no contiene el último corte puede anotarse después de otra que sí lo contiene. `corteSinRespaldo()` consulta solo la última anotación y vuelve a marcar el corte como pendiente.  
   Por qué importa: Caja puede pedir un reintento aunque ya exista una copia confirmada que cubre el corte. La prueba de `RespaldoServiceTest.java:267` comprueba el orden inverso.  
   Sugerencia: Determinar la cobertura con el mayor registro incluido entre los respaldos confirmados. Probar que una confirmación tardía con un registro menor no vuelva a activar el aviso.

3. [MEDIA] `RespaldoService.java:217`, `RespaldoService.java:656`, `CajaController.java:383` — `trasCorte()` devuelve éxito aunque falle la escritura de la constancia. Tras reintentar, Caja puede mostrar «Respaldo guardado» y mantener al mismo tiempo la franja de respaldo pendiente.  
   Por qué importa: El cajero recibe dos estados contradictorios y puede volver a generar copias cuando lo que falló fue el registro en bitácora.  
   Sugerencia: Devolver por separado el resultado del guardado y el de la constancia, como hace el respaldo manual. Si quedó el archivo pero falló la constancia, explicarlo y pedir avisar al jefe.

## Choques con el resto del proyecto

Contar una publicación fallida en la rotación contradice G1.4, que excluye los intentos fallidos (`contexto/05-modulos.md:394`).

## Lo que está bien

La publicación ya no usa `REPLACE_EXISTING` (`RespaldoService.java:563`). La cobertura se lee de la copia verificada y el arranque anota el respaldo previo después de migrar (`RespaldoService.java:437`, `PuestaEnMarcha.java:144`). Configuración conserva el resultado que llega mientras se muestra otra sección (`ConfiguracionSeccion.java:197`, `ConfiguracionSeccion.java:269`). Las capturas 7d y 7f muestran el aviso del último corte y el botón de reintento bajo el escaneo. `VistasTest.java:1150` y `VistasTest.java:1175` comprueban Tab y Espacio en el código de la prueba.

Verificación estática del código y las capturas.