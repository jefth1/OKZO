VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `SegundoPlano.java:41` — La recuperación cubre `hilo.start()`, pero la creación del hilo y `setDaemon(true)` quedan fuera del `try` (`SegundoPlano.java:53`). Si falla la creación, por ejemplo por falta de memoria, el error no llega a `alFallar`.  
   Por qué importa: Usuarios y el diálogo ya activaron el bloqueo de salida. Pueden quedarse ocupados indefinidamente (`UsuariosSeccion.java:179`, `UsuarioDialogo.java:119`).  
   Sugerencia: Incluir la creación, la configuración y el arranque del hilo en el mismo bloque de recuperación.

2. [BAJA] `Navegador.java:175` — El aviso abre una alerta modal que permanece visible al terminar el cambio. En el cambio de contraseña propia puede quedar encima del inicio de sesión, porque este se carga en la misma ventana (`Navegador.java:101`, `Navegador.java:153`, `UsuariosSeccion.java:147`).  
   Por qué importa: El jefe tiene que descartar un aviso de espera que ya caducó antes de volver a intentar salir o ingresar con su contraseña nueva.  
   Sugerencia: Mostrar el aviso en la pantalla actual y retirarlo cuando termine el último cambio pendiente.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

La X, Alt+F4 y «Cerrar sesión» pasan por el aviso de salida rechazada (`Navegador.java:69`, `Navegador.java:83`, `Navegador.java:138`). `VistasTest.java:1713` comprueba dos emisiones del aviso sustituyendo la alerta real. Si falla `hilo.start()`, se llama a `alFallar` en el hilo de la interfaz, donde ambos flujos liberan el bloqueo y muestran el error (`SegundoPlano.java:54`, `UsuarioDialogo.java:130`, `UsuariosSeccion.java:188`). Revisión estática, sin ejecutar pruebas.