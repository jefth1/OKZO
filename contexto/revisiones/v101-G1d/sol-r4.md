VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `Permisos.java:52` — El plazo de tres segundos solo limita la espera del candado de publicación. Una vez adquirido, el cambio sigue en el hilo de JavaFX y abre una transacción que puede esperar hasta cinco segundos adicionales si SQLite está ocupado (`Permisos.java:63`, `UsuarioService.java:42`, `UsuarioService.java:58`, `UsuarioService.java:76`, `ConexionBD.java:75`, `ConexionBD.java:134`, `ConexionBD.java:143`, `UsuarioDialogo.java:91`, `UsuariosSeccion.java:156`, `UsuariosSeccion.java:164`).  
   Por qué importa: La ventana puede seguir congelada más de tres segundos y el jefe queda sin indicación de si el acceso ya se revocó.  
   Sugerencia: Ejecutar en segundo plano la espera y la transacción completas. Mostrar que se está guardando, impedir envíos repetidos y cerrar la sesión propia tras confirmar el cambio.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

La lectura conjunta de usuario, identificador y versión elimina la carrera que podía registrar un cierre de sesión como fallo. Excel y el respaldo conservan la comprobación final del identificador antes de publicar (`Sesion.java:59`, `Sesion.java:94`, `Permisos.java:134`, `ExcelService.java:339`, `RespaldoService.java:370`).

Las pruebas esperan a que el hilo esté en la cola del candado, comprueban que al vencer el plazo se conservan el PIN y la versión, y verifican por la ruta real de Excel que la revocación previa deja la exportación como «Cancelada» y sin archivo (`JefeAdministracionTest.java:331`, `JefeAdministracionTest.java:345`, `JefeExcelTest.java:57`). Verificación por lectura de código, sin ejecutar pruebas.