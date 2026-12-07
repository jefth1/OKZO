# Respuesta de Opus · G1b · ronda 3

Sonnet aprobó (sus dos notas BAJA, atendidas). Hallazgos de Sol aceptados. `RespaldoServiceTest` (26) y suite completa
en verde.

## Sol
1. Publicación fallida que conserva su nombre → **confirmado = anotado en bitácora**. La constancia guarda el nombre
   del archivo («<archivo> (incluye hasta el registro N)»). «Último respaldo correcto» sale solo de la bitácora (ya no
   de la carpeta). La rotación (`rotar()` de instancia) cuenta y borra **solo automáticos confirmados**; primero se
   anota y luego se rota. Un archivo sin confirmar ni cuenta ni desplaza a uno confirmado y la rotación no lo borra
   (si la bitácora no se puede leer, no se borra nada). `antesDeActualizar` ya no rota: se rota al anotarlo, ya migrada
   la base. Prueba `unArchivoSinConfirmarNoCuentaNiDesplazaALosConfirmados`: un archivo con nombre válido y fecha más
   reciente sin constancia (el estado que deja «falla la sincronización y falla el borrado») + 31 cortes → siguen 30
   confirmados, el archivo no se borra y el último correcto es el confirmado.
2. Confirmación tardía con registro menor → `corteSinRespaldo` toma el **mayor N** entre todos los `RESPALDO` anotados
   después del corte (`BitacoraDAO.desde(evento, id)`, nuevo). Prueba
   `unaConfirmacionTardiaDeUnaCopiaMasViejaNoReabreElAviso`.
3. `trasCorte()` con constancia fallida → devuelve `Guardado(respaldo, constanciaCompleta)` (el record `Manual` pasó a
   llamarse `Guardado` y lo usan ambos). Si el archivo quedó pero falló anotarlo, el servicio lo recuerda
   (`corteGuardadoSinConstancia()`) y la Caja muestra en rojo «El respaldo del último corte se guardó, pero no se pudo
   anotar en el registro. Avisa al jefe; el corte sí quedó guardado.» **sin** «Reintentar respaldo»; tampoco dice
   «Respaldo guardado». Prueba `siFallaLaConstanciaElCorteSigueSinConfirmarYSeSabePorQue`.

## Sonnet (BAJA)
1. Antes de copiar (y antes de pedir confirmar la privacidad), fuera de Windows se prueba un enlace duro del temporal
   vacío a otro nombre oculto (que se borra; si quedara, la rotación lo limpia como temporal). Sin enlaces → el mensaje
   de «sin publicación segura» de inmediato.
2. Solo cuenta como «sin enlaces» `UnsupportedOperationException` o un `FileSystemException` genérico (no
   `AccessDeniedException`, `NoSuchFileException` ni `FileAlreadyExistsException`): la carpeta ya dejó crear el
   temporal, así que un fallo genérico al enlazar es la falta de enlaces. Las demás causas dan el mensaje general de
   escritura.
