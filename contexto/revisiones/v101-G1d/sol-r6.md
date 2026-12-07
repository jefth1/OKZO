VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `Navegador.java:79` — Si el jefe inicia una baja o reactivación y cambia de sección, la X y Alt+F4 se bloquean sin mostrar un aviso en la pantalla actual. «Cerrar sesión» sigue disponible en la barra y tampoco da respuesta visible al pulsarlo. El progreso solo se muestra en Usuarios (`Navegador.java:133`, `BarraSuperiorController.java:31`, `UsuariosSeccion.java:75`, `UsuariosSeccion.java:175`).  
   Por qué importa: El jefe puede interpretar que OKZO dejó de responder y forzar el cierre mientras el cambio de acceso sigue pendiente.  
   Sugerencia: Cuando se rechace un intento de cierre, mostrar en la pantalla actual que hay un cambio de acceso en curso y pedir que vuelva a intentar salir cuando termine.

2. [BAJA] `SegundoPlano.java:54` — Si falla el arranque del hilo, el bloqueo de salida queda activo. El diálogo y la sección lo registran antes de llamar a `ejecutar`, y solo lo liberan en las devoluciones de éxito o error. El manejador de errores de `SegundoPlano` está dentro del hilo (`UsuarioDialogo.java:118`, `UsuarioDialogo.java:126`, `UsuariosSeccion.java:179`, `UsuariosSeccion.java:183`, `SegundoPlano.java:41`).  
   Por qué importa: Un fallo al iniciar el trabajo puede dejar la X y «Cerrar sesión» bloqueados indefinidamente.  
   Sugerencia: Si el hilo no puede arrancar, ejecutar la misma recuperación que libera el bloqueo, rehabilita los controles y muestra el error.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

La revisión de código confirma las tres correcciones de la ronda 5. La X y «Cerrar sesión» respetan el bloqueo durante el cambio, la contraseña propia libera ese bloqueo antes de volver al login y Usuarios recupera el progreso o muestra el resultado pendiente al regresar (`Navegador.java:65`, `Navegador.java:132`, `UsuarioDialogo.java:126`, `UsuariosSeccion.java:144`, `UsuariosSeccion.java:75`, `UsuariosSeccion.java:182`, `VistaSeccion.java:50`). La captura `13d-contrasena-guardando` muestra el aviso y los botones deshabilitados. `VistasTest.java:1705` comprueba ambos intentos de cierre durante el guardado y `VistasTest.java:1751` comprueba el aviso del login y la sesión cerrada. Revisión estática y de la captura, sin ejecutar pruebas.