VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `CajaController.java:434`, `VentaService.java:155`, `Navegador.java:79` — Si el jefe desactiva a un cajero con una venta en pantalla, «Cerrar sesión» intenta pausarla con la cuenta desactivada y deja la sesión abierta cuando el servicio rechaza la operación. El aviso pide cobrar, pausar o cancelar, acciones que también exigen un usuario activo (`VentaService.java:155`, `:234`, `:286`).  
   Por qué importa: El cajero queda sin una salida desde Caja y el siguiente cajero no puede tomar el relevo desde el login.  
   Sugerencia: Dar al jefe una vía de traspaso autenticada que preserve el ticket y permita cerrar la sesión desactivada.

2. [ALTA] `UsuarioService.java:88`, `UsuarioDAOSQLite.java:187`, `Permisos.java:28`, `:53` — Reactivar una cuenta vuelve a habilitar las sesiones que seguían abiertas desde antes de la baja. La baja cambia `activo` y las comprobaciones de sesión consultan el valor actual de esa bandera.  
   Por qué importa: Una sesión antigua de jefe recupera acceso al panel y a sus operaciones sin volver a introducir la contraseña.  
   Sugerencia: Invalidar las sesiones previas al desactivar la cuenta y exigir un nuevo inicio de sesión después de reactivarla.

3. [ALTA] `ConfiguracionSeccion.java:147`, `:163`, `TiendaService.java:85` — Guardar el horario desde una pantalla desactualizada puede restaurar un límite que otro jefe ya corrigió. Si una ventana adelanta el cierre de 22:00 a 20:00 y otra cambia solo la apertura, la segunda envía también las 22:00 que conservaba en pantalla. El servicio lee el horario vigente para la bitácora y guarda el par recibido.  
   Por qué importa: Caja aplica el cambio al escanear y cobrar, por lo que vuelve a permitir ventas de alcohol entre las 20:00 y las 22:00 (`VentaService.java:84`, `:299`).  
   Sugerencia: Comparar el horario que vio el jefe con el vigente dentro de la transacción. Si cambió, mostrar ambos límites y pedir que revise el horario antes de guardar.

4. [ALTA] `ConfiguracionSeccion.java:34`, `:84`, `:185` — El formateador de fecha usa la resolución `SMART`. Una fecha imposible como `30/02/2027` se convierte en `28/02/2027` y se guarda como día de ley seca.  
   Por qué importa: Caja bloquea la venta en una fecha distinta de la capturada y el día que el jefe quería configurar puede quedar sin registrar.  
   Sugerencia: Usar `dd/MM/uuuu` con `ResolverStyle.STRICT`, conservar la captura inválida y señalar el campo de fecha.

5. [MEDIA] `ContactoDialogo.java:33`, `:55`, `DirectorioService.java:45` — Editar un contacto envía los tres campos que se cargaron al abrir el diálogo. Si otro jefe corrige el teléfono y el primero solo cambia las notas, el guardado restaura el teléfono anterior.  
   Por qué importa: Se pierde una corrección del directorio sin que ninguno de los dos jefes reciba un aviso.  
   Sugerencia: Comparar el contacto original con el vigente dentro de la transacción y conservar lo capturado al mostrar el conflicto.

6. [MEDIA] `ConfiguracionSeccion.java:187`, `:196`, `:211`, `VistaSeccion.java:38` — Los errores y confirmaciones de ley seca se muestran bajo el título «Configuración». A 1000 × 640 con letra 20 y densidad táctil, el jefe debe bajar para llegar a los controles, fuera de la zona donde aparece el mensaje (`10e-jefe-configuracion-1000x640`).  
   Por qué importa: Al agregar o quitar un día, el jefe puede quedarse sin ver si la regla cambió o qué debe corregir.  
   Sugerencia: Mostrar los avisos dentro de la tarjeta «Días de ley seca» y devolver el foco a la fecha cuando haya un error de captura.

## Choques con el resto del proyecto

- La baja con un ticket abierto deja a Caja sin una vía de cierre de sesión, en contra de `contexto/04-ux-seguridad.md:37`. La recuperación debe conservar la venta en curso según `contexto/05-modulos.md:95`.
- Los avisos de ley seca quedan lejos del control que requiere atención, en contra de `contexto/03-ui.md:54`.

## Lo que está bien

Las escrituras administrativas verifican al jefe activo dentro de la transacción. Los cambios de credenciales guardan un hash BCrypt, limpian el bloqueo y registran el evento sin incluir el secreto. El diálogo limpia ambos campos al cerrarse (`UsuarioService.java:39`, `:54`, `DirectorioService.java:47`, `TiendaService.java:83`, `UsuarioDAOSQLite.java:175`, `Secretos.java:51`, `UsuarioDialogo.java:91`). Las bajas conservan los registros y la pantalla pide confirmación al desactivar una cuenta o quitar un día de ley seca (`UsuarioDAOSQLite.java:189`, `UsuariosSeccion.java:141`, `ConfiguracionSeccion.java:205`). Revisé las cinco capturas y el código de las pruebas sin ejecutar Maven.