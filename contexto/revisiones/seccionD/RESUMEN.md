# Resumen · Sección D (Jefe: usuarios, proveedores, clientes y configuración)

**Aprobada por los tres revisores** (Astra r3, Sonnet r4, Sol r8), todos a esfuerzo medio y con capturas `10*`.
3 rondas completas + 5 de verificación (Sol). Suite final: 178 pruebas.

## Lo que cambió por la revisión
- **Sesiones:** versión de sesión (V5): desactivar/reactivar invalida sesiones abiertas; se lee en la misma
  transacción que la credencial (`AuthService.entrar`); el login relee hash y bloqueo dentro de esa transacción.
- **Baja con venta en pantalla:** «Cerrar sesión» pausa la venta aunque la cuenta ya esté desactivada.
- **Autorización del jefe:** una sesión revocada no puede gastar intentos ni bloquear a los jefes.
- **Ediciones concurrentes:** contactos y horario de alcohol comparan lo visto con lo vigente; lo no tocado toma
  el valor nuevo. Ley seca: revisión por día (V7) renovada por disparadores de la base (V8, idempotente) y
  comparación de revisión y motivo al quitar.
- **Entrada estricta:** fechas `dd/MM/uuuu` STRICT (la captura inválida se conserva), horas sin segundos.
- **Pantalla:** mensajes por tarjeta en Configuración, barra superior con el nombre nuevo, usuario nuevo elegido,
  cambiar PIN/contraseña de un desactivado.
- **Migraciones:** `Migraciones` admite `CREATE TRIGGER`; regla: una migración publicada no se edita.

Detalle: `respuesta-r1..r7.md` y los reportes de cada revisor en esta carpeta.
