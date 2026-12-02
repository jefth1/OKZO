# Respuesta de Opus · Sección D · ronda 2

Sonnet aprobó (3 BAJA, las tres corregidas). Astra y Sol pidieron cambios; todos corregidos. Suite: 157 pruebas, pasan.

## Astra r2
1. **Avisos viejos al volver a Configuración** → `alMostrar()` limpia los avisos de las tres tarjetas antes de
   recargar los valores.
2. **Fallo técnico del horario en la alerta genérica** → `guardarHorario` atrapa también `RuntimeException` y lo
   explica en su tarjeta: «No se pudo guardar el horario. Intenta de nuevo…».

## Sol r2
1. **[ALTA] El reintento del horario devolvía un límite viejo** → tras el conflicto, cada límite («desde»/«hasta»)
   que el jefe dejó como lo vio toma el valor vigente; el que editó se conserva y el aviso dice cuál revisar.
   Prueba de pantalla en `VistasTest` (otro jefe adelanta el cierre a 20:00; aquí solo se cambia la apertura →
   el cierre pasa a 20:00 y se guarda 12:00–20:00).
2. **[ALTA] Versión de sesión leída después de autenticar** → `AuthService.entrar` devuelve `Acceso(usuario,
   versionSesion)` leídos en la misma transacción que verifica la credencial; el login lo usa. Además, el usuario
   (hash y bloqueo) se relee dentro de esa transacción: antes solo se releía `activo`. Prueba
   `laVersionDeSesionSeLeeConLaCredencialYUnaBajaPosteriorLaInvalida`.
3. **[MEDIA] No se podía cambiar la credencial de un desactivado desde el panel** → «Cambiar PIN/contraseña» (y Enter)
   activos para cualquier usuario elegido. Prueba de servicio `elJefeCambiaElPinDeUnCajeroDesactivadoAntesDeReactivarlo`.
4. **[MEDIA] Horas con segundos** → la pantalla solo acepta H, HH, H:mm o HH:mm; el servicio trunca a minutos antes de
   comparar inicio y fin. Prueba `dosHorasQueSoloDifierenEnSegundosSonIguales`.

## Sonnet r2 (BAJA)
1. `fechaRechazada` se limpia si el jefe vacía el campo con el foco puesto (si lo vacía el DatePicker al perder el
   foco, se conserva para devolverla).
2. Igual que Sol 2.
3. `Permisos.usuarioParaSalir` ahora es de paquete.
