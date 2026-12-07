VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `RespaldoService.java:371` — Si falla el enlace duro, la publicación recurre a `Files.move`. En el JDK de Linux verifiqué que esa operación comprueba si existe el destino y después ejecuta `rename`. Un archivo que aparezca entre ambos pasos puede quedar reemplazado. El candado de OKZO solo coordina sus propias instancias.
   Por qué importa: G1.4 garantiza que el respaldo nunca sobrescribirá otro archivo, incluso cuando el jefe elija una carpeta compartida.
   Sugerencia: Usar una operación que garantice la publicación sin reemplazo. Si el destino carece de esa garantía, explicar el motivo y ofrecer «Respaldar ahora» en la carpeta de OKZO.

2. [ALTA] `RespaldoService.java:277`, `RespaldoService.java:297`, `RespaldoService.java:394` — Al crear `respaldos/`, se sincroniza esa carpeta, pero su entrada en la carpeta padre queda sin sincronizar. Además, si la sincronización falla después de publicar, el archivo conserva el nombre final y `listar()` lo cuenta como correcto por ese nombre.
   Por qué importa: Un apagón puede hacer desaparecer el primer respaldo después de que OKZO ya migró la base. Un intento que la aplicación reportó como fallido también puede contarse entre los 30 automáticos y desplazar una copia correcta.
   Sugerencia: Sincronizar la carpeta padre al crear `respaldos/`, como hace el traslado en `Traslado.java:69`. Excluir de la lista y de la rotación las publicaciones cuya sincronización quedó sin confirmar.

3. [ALTA] `RespaldoService.java:152`, `PuestaEnMarcha.java:132` — Si la segunda inspección de la base devuelve bloqueo, falta de acceso o un error de lectura, `antesDeActualizar()` devuelve vacío. `abrir()` procede a inicializar y migrar.
   Por qué importa: Si el error es transitorio y se resuelve al abrir la conexión normal, la migración puede ejecutarse sin el respaldo previo obligatorio.
   Sugerencia: Distinguir una base nueva o al día de una inspección fallida. Ante un estado inesperado, detener la apertura y mostrar el aviso antes de actualizar.

4. [ALTA] `ConfiguracionSeccion.java:238`, `RespaldoService.java:191`, `RespaldoService.java:297` — El trabajo manual queda ligado a la sesión que lo pidió, pero solo comprueba el permiso al comenzar. Si el jefe cierra sesión durante la copia, el trabajo todavía puede publicar la base completa en la carpeta elegida.
   Por qué importa: Los datos de la tienda y los hashes de credenciales pueden quedar en una memoria USB después de que terminó la sesión que autorizó la copia. La exportación a Excel ya protege ese paso.
   Sugerencia: Revalidar al jefe antes de publicar y coordinar ese paso con `Sesion.siSigueVigente`, como en `ExcelService.java:327`. Si la sesión terminó, limpiar el temporal y cancelar la publicación.

5. [ALTA] `RespaldoService.java:343`, `ConfiguracionSeccion.java:246` — En Windows, el servicio considera privado cualquier temporal en NTFS cuya ruta real esté dentro del perfil. Esa comprobación admite carpetas del perfil que conceden lectura a otras cuentas mediante sus permisos de acceso.
   Por qué importa: El jefe puede guardar una copia legible por terceros sin recibir la advertencia ni confirmar el destino.
   Sugerencia: Comprobar los permisos efectivos del temporal. Si la privacidad no se puede verificar, pedir confirmación antes de escribir los datos.

6. [MEDIA] `CajaController.java:343`, `CajaController.java:364`, `Navegador.java:76` — El respaldo pendiente y su fallo solo se reflejan en los controles de la Caja que cerró el turno. Si el cajero cierra sesión antes de que termine el trabajo o después del fallo, la siguiente Caja se carga sin el aviso ni el botón de reintento.
   Por qué importa: En un relevo de turno, quien recibe la caja puede seguir vendiendo sin saber que el corte anterior quedó sin respaldo.
   Sugerencia: Conservar el estado pendiente o fallido asociado al corte fuera del controlador y recuperarlo al entrar a Caja. Quitar el aviso cuando se confirme una copia correcta.

7. [MEDIA] `RespaldoService.java:194`, `RespaldoService.java:433`, `ConfiguracionSeccion.java:242` — El respaldo manual se publica antes de registrar el evento. Si falla la bitácora, el servicio solo escribe el error en consola y la pantalla confirma el guardado. Una copia externa puede quedar sin registro y fuera de «Último respaldo correcto».
   Por qué importa: La operación extrae todos los datos de la tienda y G1.4 exige dejar constancia. El jefe también puede terminar consultando la fecha y ubicación de una copia anterior.
   Sugerencia: Registrar el inicio antes de publicar y el resultado después. Si la copia quedó guardada y falla el registro final, comunicar ambos hechos al jefe.

8. [MEDIA] `panel-trabajador.fxml:73`, `CajaController.java:212` — «Reintentar respaldo» queda fuera de la navegación con Tab y carece de atajo.
   Por qué importa: El cajero necesita ratón o pantalla táctil para resolver el fallo, aunque el resto de Caja se maneje con teclado.
   Sugerencia: Permitir llegar al botón con Tab y activarlo con Enter o Espacio. Al terminar, devolver el foco al escaneo cuando Caja esté libre de diálogos.

9. [BAJA] `ConfiguracionSeccion.java:250`, `Secretos.java:52` — La advertencia dice «claves cifradas». Las credenciales se guardan como hashes BCrypt y la copia contiene los datos de la tienda.
   Por qué importa: El texto puede hacer creer al jefe que el archivo tiene una protección adicional.
   Sugerencia: Usar «El respaldo contiene los datos de la tienda y los hashes de PIN y contraseñas. Cualquiera con acceso a esta carpeta o memoria puede copiar el archivo».

## Choques con el resto del proyecto

La publicación manual queda fuera de la protección de sesión que ya usa la exportación a Excel. La recuperación con «Reintentar respaldo» también queda fuera de la regla de teclado primero en Caja. `ExcelService.java:327`, `contexto/04-ux-seguridad.md:4`.

## Lo que está bien

El corte se confirma antes de iniciar el respaldo. El reintento ejecuta únicamente la copia. Las capturas 7d y 7e muestran el aviso y la confirmación posterior. La copia usa `VACUUM INTO` parametrizado y comprueba integridad, tablas y versión antes de publicar. `CajaController.java:343`, `CajaController.java:374`, `RespaldoService.java:260`, `RespaldoService.java:289`.

Revisión estática. No ejecuté Maven.