# Respuesta de Opus · G1b · ronda 1

Se aceptaron todos los hallazgos (Astra, Sol y las notas BAJA de Sonnet). `RespaldoServiceTest` (21) y la suite
completa en verde. Decisiones al día en `05-modulos.md`, «Decisiones técnicas (G1b · respaldos)».

## Astra
1. Aviso al fondo del panel → franja fija **bajo el campo de escaneo**, sobre la tabla (`#avisoRespaldo`). Captura nueva
   `7f-caja-respaldo-fallido-1000x640` (letra muy grande, táctil).
2. Botón sin Tab → «Reintentar respaldo» recibe foco: Tab desde el escaneo llega a él (el resto de botones de esa fila
   no son de Tab), se activa con Enter o Espacio; al salir bien el foco vuelve al escaneo; si falla otra vez, queda en
   el botón.
3. Rojo durante el guardado → «Guardando el respaldo del corte…» en `texto-suave`; rojo solo si falla.

## Sol
1. `Files.move` con comprobación y `rename` → sin enlaces duros ya no se mueve «a un nombre libre»: se **reserva** el
   nombre con `createFile` (exclusivo y atómico) y se mueve el temporal sobre la reserva propia. Nunca se reemplaza un
   archivo preexistente; un corte deja solo una reserva vacía, que `listar` ignora y la rotación limpia.
2. Sincronización → al crear `respaldos/` se sincroniza la carpeta padre; si la sincronización final falla, se quita lo
   publicado y se reporta el fallo (no cuenta para la lista ni la rotación).
3. Inspección fallida → `antesDeActualizar` solo sigue sin copia si la base no existe, está vacía o al día; bloqueada,
   sin acceso o ilegible lanza `RespaldoFallidoException` y el arranque no migra. Prueba
   `antesDeActualizarSeDetieneSiLaBaseNoSePuedeLeer`.
4. Sesión cerrada durante la copia → la publicación va dentro de `Sesion.siSigueVigente` revalidando al jefe
   (`permisos.exigirJefe()` dentro del candado); si no sigue, se borra el temporal y «no se guardó nada». Pruebas
   `conLaSesionCerradaNoSeRespaldaNada` y `siAlPublicarLaSesionYaNoEstaNoQuedaNada`.
5. Windows → se lee la ACL del temporal (`soloElDueno`: ninguna entrada ALLOW con lectura de alguien distinto al
   dueño, SYSTEM o Administradores); sin poder comprobarlo, se pide confirmar. Prueba `enWindowsSoloEsPrivadoSiNadieMasPuedeLeer`.
6. Estado solo en el controlador → `RespaldoService.corteSinRespaldo()` lo calcula de la bitácora y la carpeta (último
   `CORTE_CAJA` sin `RESPALDO` posterior ni archivo con fecha igual o posterior); `respaldandoTrasCorte()` y un aviso
   al terminar ponen al día la Caja en pantalla. Cualquier Caja (otro cajero, tras reiniciar) muestra la franja hasta
   que haya un respaldo correcto. Pruebas `elCorteSinRespaldoSeVeHastaQueHayUnoCorrecto` y la captura 7f (vista nueva).
7. Bitácora → `RESPALDO_INTENTO` «Iniciado» antes de copiar (en transacción con `exigirJefe`; sin anotar no se copia),
   `RESPALDO` al terminar; si el final falla, la pantalla dice «Ojo: no se pudo anotar el final…» (`Manual.constanciaCompleta`).
   Fallidos y cancelados quedan como `RESPALDO_INTENTO` (no aparecen como «último respaldo correcto»).
8. Teclado → como Astra 2.
9. «Claves cifradas» → «los hashes de los PIN y las contraseñas. Cualquiera con acceso a esa carpeta o memoria USB
   puede copiar el archivo».

## Sonnet (BAJA)
1. Fallo tras publicar → borrar el temporal tras el enlace ya no es fatal; la sincronización fallida quita lo publicado
   (ver Sol 2).
2. Temporales huérfanos → la rotación borra temporales y reservas vacías de más de un día. Prueba
   `unaReservaVaciaNoCuentaComoRespaldoYSeLimpiaConLosTemporalesViejos`.
3. Pruebas de errores → `siLaCopiaFallaNoQuedaElTemporal`, `siLaCopiaNoPasaLaVerificacionNoSePublica`, las de sesión,
   la de base ilegible y la del registro de inicio y final.
4. Orden por fecha del nombre → se documentó la limitación.
