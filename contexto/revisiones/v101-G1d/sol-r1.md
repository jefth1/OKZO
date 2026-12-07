VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `CajaController.java:581` — Si falla el guardado al pulsar la X con «Cobrar» abierto, Caja escribe el error detrás del diálogo. El diálogo sigue activo y el escaneo queda deshabilitado (`Dialogo.java:127`, `Navegador.java:80`).  
   Por qué importa: El cajero se queda en el formulario de cobro sin una explicación en el diálogo de por qué la ventana sigue abierta ni cómo reintentar.  
   Sugerencia: Mostrar el error en el diálogo activo, conservar los pagos capturados e indicar que puede volver a intentar salir.

2. [MEDIA] `ExcelService.java:334` — Una exportación en segundo plano puede publicar el archivo después de que se confirme el cambio de contraseña y antes de que la interfaz cierre la sesión. Excel comprueba la versión al anotar «Iniciada», pero al publicar solo comprueba el identificador en memoria (`ExcelService.java:289`, `Sesion.java:69`). La contraseña se guarda antes de que el diálogo entregue el resultado que dispara el cierre (`UsuarioDialogo.java:90`, `UsuariosSeccion.java:139`).  
   Por qué importa: Una sesión cuya versión ya fue revocada todavía puede guardar datos de la tienda fuera de OKZO.  
   Sugerencia: Coordinar el cambio de versión con la publicación y comprobar ambos identificadores, el de sesión y su versión, justo antes de publicar.

3. [BAJA] `VistasTest.java:1589` y `VistasTest.java:1656` — La prueba de la X sustituye la acción real de Caja por funciones simuladas. La prueba de contraseña llama directamente a `Navegador.cerrarSesion`.  
   Por qué importa: Ambas pruebas pueden pasar aunque la X deje de guardar el ticket o el botón «Guardar» deje de llevar al jefe al login.  
   Sugerencia: Probar la X con un ticket real y verificar que aparece en F7. Cambiar la contraseña desde «Usuarios» y verificar que se abre el login con el aviso.

## Choques con el resto del proyecto

La publicación de Excel deja una excepción a la revocación de G1.7 y a la regla de vigencia de sesión de la sección E2 (`contexto/05-modulos.md:285`, `contexto/05-modulos.md:435`).

## Lo que está bien

El cambio de secreto actualiza el hash BCrypt, limpia el bloqueo, sube la versión y deja constancia en una sola transacción (`UsuarioDAOSQLite.java:175`, `UsuarioService.java:39`, `UsuarioService.java:54`). Las cancelaciones y devoluciones comprueban la versión del jefe dentro de la transacción antes de consumir la autorización (`VentaService.java:241`, `VentaService.java:258`, `DevolucionService.java:133`). Las capturas 13a y 13b muestran la advertencia antes de guardar y la instrucción para volver a entrar.

Revisión de solo lectura. Los informes existentes de Surefire registran 330 pruebas, una omitida en Linux y cero fallos o errores. No volví a ejecutar la suite.