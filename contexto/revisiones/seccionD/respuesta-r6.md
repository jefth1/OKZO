# Respuesta de Opus · Sección D · ronda 6 (verificación de Sol)

1. **[ALTA] Las bases que ya tenían V7 no recibían los disparadores** → V7 vuelve a estar exactamente como en
   `f7dcadf`; los disparadores pasan a **V8** (`V8__ley_seca_disparadores.sql`). Prueba
   `MigracionesTest.unaBaseQueYaTeniaV7RecibeLosDisparadoresDeLeySeca` (base en V7 → V8: los disparadores existen y un
   cambio de motivo sin tocar la revisión la renueva). Regla nueva en 05-modulos: una migración publicada no se edita.
   Además (nota de Sonnet): el cierre del disparador se detecta con `\bEND\s*;$` y un disparador sin cerrar es error.
