# Respuesta de Opus · seccionA · ronda 6

Pruebas: **104**, todas pasan (suite completa dos veces seguidas).

## Sol 1 (MEDIA) y choque
- Toda operación sobre un ticket reanudado (**agregar, F3, Supr, pausar, cancelar, cobrar**) llama a
  `verificarToma` **antes** de validar el turno. Si otra ventana ya recuperó, cobró o canceló la venta (aunque
  además haya cerrado la caja o abierto otro turno), el cajero recibe el aviso de toma perdida y la copia se
  descarta, tal como dice `05-modulos.md`. La comprobación transaccional al resolver la venta se conserva.
- Prueba `siOtraVentanaCobraLaVentaYCierraLaCajaLaPrimeraRecibeElAvisoCorrecto`: tres ventas reanudadas en esta
  ventana; otra ventana las recupera, las cobra y hace el corte; aquí `agregar`, `pausar` y `cobrar` reciben
  `TomaPerdidaException` (no el aviso de turno) y las tres copias quedan vacías.
