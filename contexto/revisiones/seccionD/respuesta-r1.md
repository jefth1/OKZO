# Respuesta de Opus · Sección D · ronda 1

Sonnet aprobó (3 notas BAJA, sin cambios requeridos; la del secreto de usuarios desactivados queda documentada como
decisión en `contexto/05-modulos.md`). Astra y Sol pidieron cambios; todos se corrigieron. Suite: 154 pruebas, pasan.

## Astra r1
1. **Mensajes lejos de los controles** → cada tarjeta de Configuración tiene su propio mensaje (error o confirmación)
   debajo de sus controles (`ConfiguracionSeccion.decir/intentarEn`). Captura `10d`.
2. **La barra superior no cambiaba el nombre** → al guardar, se actualiza `#nombreTienda` en la escena. El login ya
   leía el nombre de la base. Prueba en `VistasTest` (la barra muestra el nombre nuevo).
3. **El usuario nuevo no quedaba elegido** → `UsuarioDialogo` devuelve `Resultado(usuarioId, aviso)`; la sección lo
   elige y desplaza la tabla hasta él. Prueba en `VistasTest` y captura `10-jefe-usuarios`.

## Sol r1
1. **[ALTA] Cajero desactivado con venta en pantalla sin salida** → `pausarAlSalir` usa
   `Permisos.usuarioParaSalir()` (no exige cuenta activa) y el turno sin volver a exigir usuario
   (`TurnoService.exigirAbiertoParaSalir`, de paquete). La venta queda en pausa y la sesión se cierra. Las demás
   operaciones siguen exigiendo usuario activo. Prueba `unCajeroDesactivadoConVentaEnPantallaLaPausaAlSalir`.
2. **[ALTA] Reactivar revive sesiones viejas** → V5 agrega `usuarios.version_sesion`; `cambiarActivo` la sube; el login
   la guarda en `Sesion`; `Permisos.exigirUsuario/exigirJefe` la comparan. Prueba
   `reactivarNoReviveUnaSesionAbiertaAntesDeLaBaja`.
3. **[ALTA] Horario guardado desde pantalla vieja** → `guardarHorarioAlcohol(visto, inicio, fin)` compara dentro de la
   transacción; si cambió lanza `HorarioDesactualizadoException` con el vigente. La pantalla conserva la captura,
   muestra el horario vigente y el aviso en la tarjeta. Prueba `guardarElHorarioDesdeUnaPantallaViejaNoPisaElCambioDeOtroJefe`.
4. **[ALTA] Fecha imposible (30/02 → 28/02)** → formato `dd/MM/uuuu` con `ResolverStyle.STRICT`. Se rechaza en la
   tarjeta, el foco vuelve a la fecha y la captura se conserva (también si el DatePicker la vació al perder el foco).
   Pruebas en `VistasTest` (30/02/2027 y 31/04/2027 no se guardan).
5. **[MEDIA] Contacto editado pisa la corrección de otro jefe** → `DirectorioService.editar(id, original, …)` compara
   con el vigente; `ContactoDesactualizadoException` dice qué cambió. El diálogo actualiza lo que el jefe no tocó y
   conserva lo que sí. Prueba `editarUnContactoQueOtraVentanaCambioNoPisaSuCorreccion`.
6. **[MEDIA] Avisos de ley seca bajo el título** → igual que Astra 1: dentro de la tarjeta «Días de ley seca»; en
   error de fecha el foco vuelve al campo.
