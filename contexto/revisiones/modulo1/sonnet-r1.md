VEREDICTO: CAMBIOS

Pruebas: corrí `mvn -q test` y pasaron las 19 (VistasTest 4, CapturasDemoTest 1, AparienciaYTemaTest 3, AuthServiceTest 5, ConfiguracionServiceTest 6). Con pantalla disponible, las pruebas de vistas sí corren. No existe `respuesta-r1.md` de Opus, así que no hay nada descartado. Las rutas son relativas a la raíz del repositorio.

## Hallazgos
1. [MEDIA] src/main/java/com/pos/app/MainApp.java:19-24 y src/main/java/com/pos/core/db/ConexionBD.java:62,88 — un fallo técnico de base de datos se muestra al usuario tal cual.
   `ConexionBD` crea `DatosException("Error de base de datos: " + e.getMessage(), e)`. Ningún controlador captura `DatosException`: `ConfiguracionInicialController.terminar()` (:95), `LoginController.entrar()` (:164) y `AsistenteAparienciaController.guardar()` (:132) solo atrapan `ValidacionException`. El manejador global de `MainApp` muestra `error.getMessage()` en el `Alert`, o un cuadro vacío si el mensaje es null.
   Por qué importa: contradice `04-ux-seguridad.md` regla 11 y `02-arquitectura.md` regla 6 (mensaje genérico, sin rutas ni SQL). Un fallo de SQLite, como la base bloqueada o el disco lleno, mostraría texto técnico al cajero.
   Sugerencia: que el manejador muestre un mensaje genérico en español y registre el detalle en consola. Si `DatosException` ya trae texto técnico, no mostrar `getMessage()` de ninguna excepción que no sea `ValidacionException`.

2. [MEDIA] src/main/resources/com/pos/vistas/login/asistente-apariencia.fxml:84-89 y AsistenteAparienciaController.java:115-122 — el asistente abierto desde "Apariencia" no tiene forma de salir sin guardar.
   La barra inferior solo tiene "Usar la de la tienda" y "Guardar y entrar". No hay Cancelar ni Volver, y la barra superior (:24-27) no trae "Cerrar sesión". Cada clic ya cambió el tema de toda la escena con `Navegador.previsualizar` aunque no se haya guardado. Cancelar no está implementado, tampoco con Esc: no hay ningún manejo de teclado en el código.
   Por qué importa: un cajero que entra a mirar "Apariencia" queda obligado a guardar, o a restablecer y luego guardar. Rompe `04-ux-seguridad.md` UX 6 ("todo se cierra con Esc y se puede volver atrás"). Además, `BarraSuperiorController.abrirApariencia` (:27-29) hace `Navegador.mostrar`, que recarga el panel. Cuando Caja tenga venta en curso, volver al panel la pierde.
   Sugerencia: agregar "Cancelar" (y Esc) que restaure `Sesion.apariencia()` y vuelva con `entrarAlPanel()` solo si hay sesión. Antes de que existan las ventas del Módulo 2, definir que Apariencia no destruya el estado del panel (diálogo modal o panel que se conserva).

3. [MEDIA] src/main/java/com/pos/core/service/AuthService.java:39 y src/main/java/com/pos/core/dao/UsuarioDAO.java:12-27 — falta la base que piden los módulos 2 y 3 para autorizar y verificar roles en el servicio.
   Lo único que existe es `autenticar(int usuarioId, String secreto)`. Cancelar venta, devolución, ajuste y reabrir turno (`04` seguridad 3-4, `05` Módulo 2) necesitan "validar la contraseña de cualquier jefe activo sin saber su id". Esa operación no existe, y tendría que compartir el bloqueo por intentos.
   Tampoco hay una comprobación de rol que los servicios puedan usar: `Sesion` es estática y vive en la capa de sesión.
   Hacen falta `DAO.listarJefesActivos`/contar jefes (para "no desactivar al último jefe"), cambiar secreto y desactivar usuario, y ninguna migración prepara la bitácora de auditoría (`V1__inicial.sql`).
   Por qué importa: es deuda que estorbará pronto, no un error del Módulo 1. Si cada módulo improvisa su propio chequeo de contraseña, se salta el bloqueo de 5 intentos.
   Sugerencia: `AuthService.autorizarJefe(contrasena)` con el mismo contador de fallos, y una forma estándar para que los servicios exijan rol (por ejemplo pasar el `Usuario` actuante). Dejar claro en `05-modulos.md` que la bitácora y las demás tablas entran en V2.

4. [BAJA] src/main/java/com/pos/modulos/login/LoginController.java:117,153-161 — el botón "Entrar" del teclado numérico envía el PIN aunque tenga menos de 4 dígitos.
   `entrar()` no valida la longitud, así que un PIN corto cuenta como intento fallido en `AuthService:57` y hace una verificación BCrypt. Cuatro toques accidentales en "Entrar" más uno cualquiera bloquean al cajero 30 s.
   Sugerencia: si `campoPin.getText().length() < LONGITUD_PIN`, mostrar "Escribe los 4 dígitos" sin llamar al servicio.

5. [BAJA] src/main/java/com/pos/core/service/AuthService.java:47 y :61 — el mensaje de espera es inconsistente.
   Al quinto fallo dice "Espera 30 segundos". Un intento inmediato después calcula `toSeconds()+1` y dice "Espera 31 segundos". Además `fallos` es un `HashMap` sin sincronizar, aceptable con un solo hilo de JavaFX, pero conviene anotarlo en el Javadoc.

6. [BAJA] src/main/java/com/pos/core/service/Secretos.java:23-30,33 — no se valida un máximo ni espacios en la contraseña.
   BCrypt (jbcrypt 0.4) ignora en silencio todo lo que pase de 72 bytes. Una contraseña de 8 espacios es válida (`length() >= 8`).
   Sugerencia: limitar el largo máximo y rechazar contraseñas en blanco.

7. [BAJA] src/main/java/com/pos/core/dao/AparienciaDAOSQLite.java:36-41 — `Enum.valueOf` sobre texto de la base lanza `IllegalArgumentException` si se renombra un valor del enum.
   Ocurriría después de una actualización, y el login falla justo al entrar (`LoginController:162`).
   Sugerencia: usar la apariencia predeterminada para los valores desconocidos.

8. [BAJA] src/main/java/com/pos/core/util/ (falta `Dinero.java`) — la arquitectura la promete y no existe.
   `02-arquitectura.md` (estructura, "util: Fechas, Controles, Dinero…") y la regla 5 exigen `Dinero.formato(...)`. El Módulo 2 lo necesita desde el primer día. La vista previa del asistente usa el texto fijo "Cobrar  $398.00" (asistente-apariencia.fxml:74).
   Sugerencia: crearla con su prueba al empezar el Módulo 2, o quitar `Dinero` del documento.

9. [BAJA] Pruebas — cobertura incompleta del Módulo 1.
   No hay pruebas de `Migraciones`: aplicar dos veces es idempotente y registra la versión. Tampoco de `Migraciones.ejecutarScript`, que separa por `;` (Migraciones.java:61) y quitaría cualquier `;` dentro de un texto del script.
   En `AuthServiceTest` faltan: el contador se reinicia tras un acceso correcto, los bloqueos son independientes por usuario, y el mensaje del jefe ("Contraseña incorrecta.").
   `ConfiguracionServiceTest` no prueba que `Secretos.validarPin` rechace PIN no numérico.
   `VistasTest` no ejercita `LoginController.entrar` ni el flujo asistente→panel.

## Choques con el resto del proyecto
Ninguno. Verifiqué que no hay colores fijos en FXML, CSS ni controladores (el único valor que coincidió con la búsqueda fue "Color.*" en un nombre de método). El SQL es parametrizado, y `ConexionBD.enTransaccion` revierte todo, como confirma la prueba "siUnDatoFallaNoSeGuardaNada".

## Lo que está bien
- Las capas están respetadas. Los controladores no hacen SQL y los servicios se obtienen de `Contenedor`.
- La transacción por hilo (`ThreadLocal`) y el rollback son correctos, y las llaves foráneas se activan en cada conexión.
- Los secretos se guardan solo con BCrypt costo 10 y el hash no viaja en `Usuario`.
- El bloqueo de 5 intentos por usuario está probado con un reloj inyectable.
- La configuración inicial es atómica, valida nombres duplicados sin distinguir mayúsculas y rechaza una segunda configuración.
- El esquema V1 tiene `CHECK` en rol y tienda con `id = 1`, y el nombre de usuario es único con `COLLATE NOCASE`.
