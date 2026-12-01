VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `src/main/java/com/pos/core/service/UsuarioService.java:24` y `:31` — Las altas de cajeros y jefes aceptan llamadas sin comprobar la sesión ni el rol.  
   Por qué importa: El servicio que usará el panel de administración permite crear cuentas privilegiadas sin aplicar la regla de autorización de `contexto/04-ux-seguridad.md:22`.  
   Sugerencia: Reservar el alta sin sesión para la configuración inicial y exigir una sesión de jefe en las operaciones de alta administrativa.

2. [ALTA] `src/main/java/com/pos/core/service/ConfiguracionService.java:42` y `:48` — La comprobación de que falta el jefe se hace antes de la transacción. La escritura del nombre de tienda permite actualizar la fila existente (`src/main/java/com/pos/core/dao/TiendaDAOSQLite.java:30`).  
   Por qué importa: Dos instancias sobre la misma base pueden superar la comprobación inicial. Si sus escrituras se ejecutan en secuencia y los nombres son distintos, ambas pueden completar el alta, crear dos jefes y dejar el nombre de tienda de la segunda.  
   Sugerencia: Comprobar la precondición y completar el alta dentro de una transacción que serialice la inicialización entre conexiones.

3. [ALTA] `src/main/java/com/pos/core/service/AuthService.java:25` y `src/main/java/com/pos/app/Contenedor.java:36` — El contador de intentos y el vencimiento del bloqueo viven en memoria y se reinician al arrancar.  
   Por qué importa: El bloqueo de 30 segundos deja de aplicarse tras reiniciar la aplicación, lo que debilita la protección del PIN de cuatro dígitos.  
   Sugerencia: Persistir el contador y el vencimiento por usuario, con actualizaciones atómicas.

4. [ALTA] `src/main/java/com/pos/core/service/Secretos.java:23`, `:32` y `:42` — El alta acepta contraseñas de cualquier longitud y jBCrypt 0.4 solo incorpora los primeros 72 bytes UTF-8 al hash.  
   Por qué importa: La contraseña del jefe puede contener un sufijo que la autenticación ignora. Con caracteres multibyte, el límite puede alcanzarse antes de 72 caracteres.  
   Sugerencia: Validar el límite en bytes al establecer y verificar contraseñas, mostrarlo en el formulario y prever un cambio seguro para las credenciales existentes que lo excedan.

5. [MEDIA] `src/main/java/com/pos/app/MainApp.java:19` y `src/main/java/com/pos/core/db/ConexionBD.java:62` — El manejador global muestra `error.getMessage()` en la alerta, y los errores de datos incorporan detalles de SQLite o rutas (`ConexionBD.java:35` y `:88`).  
   Por qué importa: Un fallo técnico durante la configuración, el acceso o el guardado de apariencia puede exponer detalles internos sin decirle al usuario cómo continuar.  
   Sugerencia: Registrar el detalle en consola y mostrar mensajes genéricos con una acción acorde al paso que falló.

6. [MEDIA] `src/main/java/com/pos/modulos/login/LoginController.java:83` y `:132`, y `src/main/java/com/pos/modulos/login/AsistenteAparienciaController.java:94` y `:109` — Los controladores actualizan su estado mediante `onAction`, pero las flechas de JavaFX cambian la selección del `ToggleGroup` sin disparar esa acción.  
   Por qué importa: En el login puede quedar resaltada una tarjeta distinta de la cuenta que recibe la credencial. En el asistente puede quedar marcada una opción distinta de la que se guarda.  
   Sugerencia: Sincronizar el estado con `selectedToggleProperty()` y verificar que el foco siga un recorrido coherente desde las tarjetas hasta la credencial.

7. [MEDIA] `src/main/java/com/pos/modulos/login/LoginController.java:115` y `:159` — El botón «Entrar» del teclado táctil envía el PIN vacío o incompleto al servicio, donde se cuenta como fallo (`src/main/java/com/pos/core/service/AuthService.java:57`).  
   Por qué importa: Un error de captura puede consumir intentos y bloquear al cajero antes de que haya ingresado un PIN completo.  
   Sugerencia: Deshabilitar el botón hasta tener cuatro dígitos y validar el formato en el servicio antes de contabilizar un fallo de credencial.

8. [MEDIA] `src/main/java/com/pos/modulos/login/ConfiguracionInicialController.java:67` y `:86` — «Terminar configuración» guarda solo los cajeros de la lista e ignora los campos de un cajero pendiente de agregar.  
   Por qué importa: El jefe puede completar el formulario creyendo que dio de alta al cajero y descubrir en el login que su cuenta no aparece.  
   Sugerencia: Si hay datos pendientes, avisar junto a esos campos y devolverles el foco para que el jefe pueda agregar o descartar el cajero antes de terminar.

9. [MEDIA] `src/main/resources/com/pos/vistas/login/asistente-apariencia.fxml:84` y `src/main/java/com/pos/modulos/login/AsistenteAparienciaController.java:125` — El asistente, tanto al primer acceso como al reabrirlo, solo ofrece restablecer la apariencia o guardar y entrar. La captura `3-asistente-jefe` muestra ambas acciones.  
   Por qué importa: Quien abre «Apariencia» para probar un cambio no puede regresar al panel conservando su configuración anterior. En el primer acceso tampoco puede volver al selector de usuarios desde el asistente.  
   Sugerencia: Añadir «Cancelar» y Esc. Al editar, regresar al panel con la apariencia guardada. En el primer acceso, cerrar la sesión y volver al login.

10. [MEDIA] `src/main/java/com/pos/core/service/UsuarioService.java:27` y `:34` — Las altas iniciales insertan las cuentas sin registrar un evento de auditoría. `src/main/resources/db/migraciones/V1__inicial.sql:7` define las tablas de tienda, usuarios y apariencia.  
    Por qué importa: La bitácora requerida en `contexto/04-ux-seguridad.md:25` no puede reconstruir quiénes fueron dados de alta durante la configuración inicial.  
    Sugerencia: Registrar las altas iniciales con su origen dentro de la misma transacción, sin incluir credenciales ni hashes.

## Choques con el resto del proyecto

`src/main/java/com/pos/core/service/AuthService.java:39` autentica al usuario elegido, pero su contrato no distingue la autorización de una operación sensible por un jefe activo. Antes de conectar cancelaciones, devoluciones, ajustes desde Caja y reaperturas, los servicios de Caja necesitan esa comprobación de rol y contraseña, con el mismo control de intentos. `contexto/04-ux-seguridad.md:20`.

## Lo que está bien

- Los DAO parametrizan los datos de entrada. El alta inicial agrupa tienda y usuarios en una transacción, y hay una prueba específica de reversión ante un PIN inválido. `src/main/java/com/pos/core/dao/UsuarioDAOSQLite.java:67`, `src/main/java/com/pos/core/service/ConfiguracionService.java:48`, `src/test/java/com/pos/core/service/ConfiguracionServiceTest.java:52`.
- El PIN completo se envía automáticamente. El modelo de usuario excluye el hash y cerrar sesión limpia el estado y sale de pantalla completa antes de volver al login. `src/main/java/com/pos/modulos/login/LoginController.java:63`, `src/main/java/com/pos/core/model/Usuario.java:12`, `src/main/java/com/pos/app/Navegador.java:61`.

Revisión estática del código y las capturas adjuntas. La ejecución de Maven quedó fuera de esta revisión de solo lectura.