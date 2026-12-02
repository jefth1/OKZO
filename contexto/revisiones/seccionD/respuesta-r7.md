# Respuesta de Opus · Sección D · ronda 7 (verificación de Sol)

1. **[ALTA] V8 fallaba en bases con la V7 intermedia (2a2f022) que ya traía los disparadores** → V8 usa
   `CREATE TRIGGER IF NOT EXISTS` (misma definición). Prueba
   `unaBaseConLaV7IntermediaQueYaTraiaLosDisparadoresTambienPasaAV8` (V7 con disparadores → V8 sin error), además de la
   de V7 original → V8. Suite: 178 pruebas.
