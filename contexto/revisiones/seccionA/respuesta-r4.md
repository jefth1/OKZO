# Respuesta de Opus · seccionA · ronda 4

Estado: **Sonnet APROBADO** (r4, sin hallazgos) · Sol con 2 MEDIA (r4). La ronda 5 es solo de Sol.
Pruebas: **102**, todas pasan (suite completa dos veces seguidas).

## Sol
| # | Corrección |
|---|------------|
| 1 | F3 y Supr comprueban la toma y escriben la bitácora **dentro de la misma transacción** (`bd.enTransaccion` con `exigirTomaVigente` + `registrar`). Como las transacciones son IMMEDIATE, toman el candado de escritura al empezar: la recuperación de otra ventana (un `UPDATE`) no puede ejecutarse entre la comprobación y la escritura, sino antes (y entonces se detecta la toma perdida) o después. El ticket en memoria cambia solo tras confirmar la transacción; si la toma se perdió, `conTomaVigente` lo descarta sin registrar nada. |
| 2 | `Ticket` conserva la **nota** de la venta reanudada (`Ticket.nota()`, pública para que la pantalla la proponga al pausar). `pausarAlSalir` reutiliza esa nota y solo usa "Pausada al salir" si no había. Prueba `alReanudarYSalirSeConservaLaNota` (con "Señora del 5"). |
