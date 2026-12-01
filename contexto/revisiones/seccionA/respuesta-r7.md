# Respuesta de Opus · seccionA · ronda 7

Pruebas: **104**, todas pasan (suite completa dos veces seguidas).

## Sol 1 (MEDIA) y choque
- En las transacciones de **pausar, cobrar y cancelar**, `exigirTomaVigente` es ahora el **primer paso dentro de la
  transacción**, antes de `turnoDelTicket` y de cualquier escritura. Se conserva también la eliminación
  condicionada a la toma (`eliminarReanudada(id, toma)`).
- Por qué cierra el intervalo: las transacciones son IMMEDIATE (toman el candado de escritura al empezar). Si otra
  ventana recupera, cobra y cierra la caja *antes* de que empiece nuestra transacción, la primera instrucción dentro
  de ella ve la toma perdida y lanza `TomaPerdidaException` (el ticket se descarta con su aviso), sin llegar a
  validar el turno. Si lo intenta *después*, tiene que esperar a que nuestra transacción termine.
- Sobre la prueba: reproducir ese intervalo exacto (entre la comprobación previa y el inicio de la transacción)
  requeriría insertar un gancho de pruebas en el código de producción; se optó por no hacerlo. La garantía es
  estructural (comprobación como primer paso dentro de la misma transacción IMMEDIATE) y la prueba
  `siOtraVentanaCobraLaVentaYCierraLaCajaLaPrimeraRecibeElAvisoCorrecto` sigue cubriendo el resultado visible.
