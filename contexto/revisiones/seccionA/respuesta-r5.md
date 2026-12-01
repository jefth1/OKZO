# Respuesta de Opus · seccionA · ronda 5

Pruebas: **103**, todas pasan (suite completa dos veces seguidas).

## Sol 1 (MEDIA)
- `agregar` comprueba la toma **antes** de aceptar otro producto (`verificarToma`): si otra ventana ya recuperó la
  venta, se avisa de inmediato con `TomaPerdidaException` y el ticket se descarta, antes de que el cajero siga
  escaneando.
- `quitar` comprueba la toma **antes** del aviso "usa Cancelar (F8)": con la toma perdida se muestra el aviso de
  toma perdida, nunca se pide la contraseña del jefe para una venta que la ventana ya no controla.
- Prueba `conLaTomaPerdidaNoSeAgreganProductosNiSeSugiereCancelar` (segunda ventana que recupera la venta,
  ambos casos).

Con esto, todas las operaciones sobre un ticket reanudado (agregar, F3, Supr, pausar, cancelar, cobrar)
comprueban la toma antes de actuar.
