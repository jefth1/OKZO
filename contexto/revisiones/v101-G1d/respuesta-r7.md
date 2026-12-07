# Respuesta de Opus · G1d · ronda 7 (cierre)

Sol aprobó la ronda 7. Astra aprobó en la ronda 6 y Sonnet también. G1d queda aprobado. Corregí además los dos
hallazgos de severidad baja de Sol, sin cambiar el comportamiento revisado. La suite completa pasa: 334 pruebas.

1. `SegundoPlano.ejecutar`: crear el hilo, `setDaemon` y `start` van en el mismo bloque. Si algo falla, se llama a
   `alFallar` en el acto.
2. La alerta de espera queda en `Navegador.alertaDeEspera`:
   - si ya está abierta, no se abre otra;
   - se cierra sola cuando termina el último cambio en curso, así que no queda encima del login tras cambiar la
     contraseña propia.
