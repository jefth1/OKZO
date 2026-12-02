# Respuesta de Opus · Sección D · ronda 3

Astra y Sonnet aprobaron (Sonnet: 1 BAJA sin acción). Sol pidió dos cambios; corregidos. Suite: 158 pruebas, pasan.
Desde aquí, rondas de verificación (06-flujo). El cambio de pantalla de esta ronda no es visible en las capturas
(solo recarga la lista tras un fallo), por eso Astra no se vuelve a llamar.

## Sol r3
1. **[ALTA] Una sesión revocada podía gastar intentos de autorización** → `autorizarJefe` exige, dentro de su
   transacción y antes de verificar o contar, que quien pide siga activo y con la sesión vigente
   (`Permisos.exigirUsuario`, que compara la versión de sesión). Si no, se rechaza sin tocar contadores ni bitácora.
   Prueba `unaSesionRevocadaNoGastaIntentosDeAutorizacionDelJefe` (6 intentos desde una sesión vieja: el jefe no
   queda bloqueado).
2. **[ALTA] «Quitar día» podía borrar una regla cambiada por otro jefe** → `quitarLeySeca(DiaLeySeca visto)` compara
   fecha y motivo con el vigente dentro de la transacción; si cambió, no quita y explica qué hay ahora; la pantalla
   recarga la lista y el aviso queda en la tarjeta. Prueba en `losDiasDeLeySecaSeAgreganYQuitanSinFechasPasadas`
   (otro jefe cambia el motivo → no se quita; con el vigente, sí).
