VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] [ConfiguracionInicialController.java:157](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/login/ConfiguracionInicialController.java:157) — Si otra ventana ya configuró la tienda y el formulario que quedó abierto tiene campos incompletos, «Terminar configuración» se detiene en la validación local. «Ir al inicio de sesión» solo aparece después de que el servicio rechaza el envío. La prueba actual llena todos los campos obligatorios antes de pulsar el botón. [VistasTest.java:146](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:146)  
   Por qué importa: El formulario pide completar el nombre y la contraseña de un jefe para una tienda que ya quedó configurada.  
   Sugerencia: Al pulsar «Terminar configuración», comprobar primero si la tienda sigue pendiente y ofrecer la salida al inicio de sesión de inmediato. Conservar la comprobación transaccional al guardar y cubrir el caso del formulario vacío. [ConfiguracionService.java:56](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/ConfiguracionService.java:56)

2. [BAJA] [ConfiguracionInicialController.java:143](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/login/ConfiguracionInicialController.java:143) — «Quitar seleccionado» borra cualquier aviso de cajeros al eliminar una fila, incluido el aviso de que hay un cajero escrito sin agregar. Los campos de ese cajero conservan sus valores. [ConfiguracionInicialController.java:124](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/login/ConfiguracionInicialController.java:124)  
   Por qué importa: El aviso desaparece aunque siga pendiente la acción que pide y vuelve al intentar terminar.  
   Sugerencia: Limpiar el aviso de duplicado cuando se resuelva ese conflicto y mantener el aviso de captura pendiente hasta agregar o borrar los datos.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- La prueba de concurrencia ya usa dos conexiones con sus propios DAO sobre el mismo archivo, propaga errores de ambos hilos y comprueba que el PIN correcto se rechaza mientras el bloqueo sigue vigente. El login también relee si la cuenta sigue activa dentro de la transacción que decide el acceso. [AuthServiceTest.java:155](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/core/service/AuthServiceTest.java:155), [AuthService.java:64](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/AuthService.java:64)
- Con los datos completos, la captura `1c-configuracion-ya-configurada.png` muestra el aviso y la salida. La prueba comprueba que el botón abre el selector de usuarios. [VistasTest.java:149](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/test/java/com/pos/app/VistasTest.java:149)
- La base ofrece verificación del jefe activo en el servicio, autorización para Caja con bloqueo compartido, bitácora transaccional y cálculo de importes en centavos. [Permisos.java:28](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/Permisos.java:28), [AuthService.java:103](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/AuthService.java:103), [UsuarioService.java:33](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/UsuarioService.java:33), [Dinero.java:53](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/util/Dinero.java:53)

Revisión estática del código, las pruebas y las capturas adjuntas. Las pruebas se revisaron por lectura.