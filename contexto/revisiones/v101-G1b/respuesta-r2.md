# Respuesta de Opus · G1b · ronda 2

Astra y Sonnet aprobaron (sus notas BAJA, atendidas). Hallazgos de Sol aceptados. `RespaldoServiceTest` (23) y suite
completa en verde.

## Sol
1. Reserva + `REPLACE_EXISTING` → se quitó la reserva. Solo operaciones con garantía del sistema: enlace duro; en
   Windows sin enlaces, `Files.move` sin `REPLACE_EXISTING` (`MoveFileEx` sin reemplazo: un paso, falla si existe); en
   otro sistema sin enlaces (FAT en Linux) **no se guarda**: `RespaldoFallidoException` con «Esa carpeta (o memoria) no
   permite guardar el respaldo sin riesgo de reemplazar otro archivo. Usa «Respaldar ahora» (carpeta de OKZO) y después
   copia el archivo a la memoria.» (mismo criterio que la exportación a Excel en E2).
2. Publicación sin confirmar en la lista → el **estado del corte** ya no mira la carpeta: solo respaldos confirmados en
   bitácora (punto 3). Lo que queda en la carpeta es siempre una copia verificada (`integrity_check`, tablas, versión)
   con su contenido sincronizado antes de publicar; si la sincronización de la carpeta falla, se intenta quitarla. Si
   además ese borrado fallara, el archivo que queda sigue siendo una copia completa y correcta: ocupar un lugar de la
   rotación con ella no pierde datos (desplaza a la automática más vieja, nunca a una más reciente que ella).
3. Fecha del mismo segundo / `RESPALDO` posterior que no contiene el corte → cada respaldo confirmado anota en bitácora
   «incluye hasta el registro N» (el registro más reciente **dentro de la copia verificada**); el corte está cubierto
   solo si N ≥ id del `CORTE_CAJA`. Sin fallback por fecha. El respaldo previo a actualizar se anota en cuanto la base
   migró (`anotarAntesDeActualizar`), así cubre los cortes que contiene. Pruebas
   `unRespaldoQueNoContieneElCorteNoLoCubre` (respaldo previo, uno anotado después sin contener el corte, intento
   fallido) y `elRespaldoPrevioAActualizarAnotadoCubreLosCortesQueContiene`.
4. Resultado perdido al cambiar de sección → si el resultado llega con Configuración fuera de pantalla, se conserva y
   se muestra al volver (`resultadoSinVer`).

## Astra (BAJA)
1. «Corte cerrado» con un turno nuevo abierto → «El respaldo del último corte quedó pendiente. Revisa que haya espacio
   libre en el disco y pulsa «Reintentar respaldo».» (y «…sigue pendiente. Avisa al jefe…», «Guardando el respaldo del
   último corte…»).
2. Recorrido real con teclado → la prueba enfoca el escaneo, envía Tab y comprueba que el foco llega a «Reintentar
   respaldo»; lo activa con Espacio (pulsar y soltar) y comprueba que la franja se va.

## Sonnet (BAJA)
1. Contador `AtomicInteger` en lugar de booleano.
2. `corteSinRespaldo()` ya no lista la carpeta: son dos consultas de una fila a la bitácora (índice por id).
3. Un manual en otra carpeta cubre el corte solo si su copia contiene el registro del corte (punto 3 de Sol).
