VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `contexto/05-modulos.md:340`, `ConexionBD.java:142`, `Contenedor.java:70` — La restauración programa el reemplazo y migra después, sin exigir acceso exclusivo a la base ni definir qué hacer si falla la migración. OKZO abre conexiones en modo WAL y admite que otra instancia esté usando la base.  
   Por qué importa: Cerrar la ventana que pidió restaurar no detiene a otra instancia. Una escritura posterior a la copia previa puede perderse. Un corte de energía o una migración fallida también puede dejar la tienda sin una base que arranque.  
   Sugerencia: Bloquear el arranque y las escrituras de otras instancias durante la restauración. Conservar una copia verificada de la base vigente, validar y migrar una copia privada de la seleccionada y publicar el reemplazo de forma atómica solo cuando esté listo. Vincular la confirmación a esa copia exacta y definir cómo recuperarse si se interrumpe el proceso.

2. [ALTA] `contexto/05-modulos.md:340`, `VentaDAOSQLite.java:161`, `V1__inicial.sql:16`, `V5__directorio.sql:10` — Fecha y número de ventas no bastan para confirmar una restauración. La copia trae también las cuentas y los datos de clientes de la tienda de origen. Además, el siguiente folio se calcula a partir del mayor folio guardado.  
   Por qué importa: Restaurar una copia antigua puede reutilizar folios ya entregados, retirar cobros y devoluciones del historial activo y reactivar credenciales revocadas. Una copia de otra tienda puede parecer válida.  
   Sugerencia: Identificar la tienda de origen, mostrar el último folio y el estado del turno, advertir qué movimientos y accesos retroceden y pedir confirmación explícita. Preservar el máximo de folio conocido para evitar reutilizarlo y guardar la auditoría de la restauración fuera de la base que se reemplaza.

3. [ALTA] `contexto/05-modulos.md:336`, `MainApp.java:35`, `ConfiguracionService.java:38` — Falta una ruta de recuperación cuando se pierde la computadora o la base. Los respaldos automáticos quedan bajo `~/.okzo/` y, sin base, el arranque lleva a configurar una tienda nueva.  
   Por qué importa: Una falla del disco puede llevarse la base y los 30 respaldos. Aunque el dueño haya guardado una copia manual fuera del equipo, el plan no dice cómo recuperarla en una instalación limpia.  
   Sugerencia: Incluir «Restaurar respaldo» en el arranque de recuperación, con autenticación contra un jefe activo de la copia cuando no haya base vigente. Hacer visible el último respaldo correcto, explicar cómo conservar una copia protegida fuera del equipo y verificar el flujo en una instalación limpia.

4. [ALTA] `contexto/05-modulos.md:337`, `contexto/05-modulos.md:343`, `TurnoService.java:119`, `V1__inicial.sql:20` — Falta especificar cómo se publica un respaldo, qué pasa si falla y cómo se protege fuera de la carpeta privada. El corte ya tiene su propia transacción y la copia completa contiene hashes de las credenciales.  
   Por qué importa: Si el corte se confirma y después falla la copia, un aviso genérico puede hacer creer al cajero que debe repetir el corte. Una copia parcial puede entrar en la rotación. Los permisos del perfil tampoco separan al jefe del cajero si ambos usan la misma cuenta del sistema operativo.  
   Sugerencia: Crear y verificar las copias en un temporal privado, publicar solo las completas y rotar después. Distinguir «Corte cerrado» de «Respaldo fallido» y permitir reintentar solo el respaldo. Exigir jefe vigente en el servicio para la copia manual, auditar su publicación y definir protección para destinos compartidos o extraíbles y para los equipos donde se comparte la cuenta del sistema.

5. [ALTA] `contexto/05-modulos.md:334`, `Migraciones.java:46`, `ConexionBD.java:124` — La comprobación de versión debe ocurrir antes de abrir la base por la ruta normal. Hoy esa apertura configura WAL y la migración ejecuta DDL antes de leer `version_esquema`. La 1.0.0 tampoco rechaza una base futura.  
   Por qué importa: Agregar la comprobación dentro de la migración no cumple la promesa de abrir sin escribir. Volver a ejecutar la 1.0.0, por ejemplo desde una copia portable, deja una vía para operar sobre una base ya actualizada.  
   Sugerencia: Hacer una lectura inicial sin escritura antes de configurar WAL o migrar. Identificar la versión de OKZO compatible en el aviso y documentar cómo volver a una versión anterior usando su respaldo previo a la migración.

6. [ALTA] `contexto/05-modulos.md:371`, `InventarioService.java:89`, `InventarioSeccion.java:104`, `EntradaDialogo.java:90` — «Registrar entradas» y «Cambiar precios» se solapan sobre el costo. Hoy una entrada con costo actualiza el costo del catálogo. El historial y el diálogo de entrada también muestran costos ya registrados.  
   Por qué importa: Con los permisos por omisión, un cajero podría cambiar el costo usado en la ganancia estimada y consultar costos ajenos a la factura que está capturando.  
   Sugerencia: Separar en el servicio el costo de la factura del costo del catálogo. Exigir el permiso correspondiente para modificar este último y devolver al cajero solo los campos autorizados, incluidos los del historial, los valores sugeridos y los mensajes de conflicto.

7. [ALTA] `contexto/05-modulos.md:374`, `ProductoService.java:91`, `ProductoService.java:121`, `VentaService.java:296` — El permiso de alta y edición no define qué datos puede fijar el cajero al crear un producto vendible. El alta actual lo activa con precio, costo, unidad y clasificación de alcohol. La edición actual también recibe esos campos aunque la pantalla los oculte.  
   Por qué importa: Un precio inicial y una clasificación de alcohol incorrectos pasan directamente a Caja. Autorizar el método entero también permitiría cambiar campos que el plan reserva al jefe.  
   Sugerencia: Validar en el servicio cada campo permitido al editar. Para el alta delegada, definir un borrador que el jefe completa y activa, o exigir su autorización antes de que el producto quede disponible para venta con esos datos.

8. [MEDIA] `contexto/05-modulos.md:331`, `contexto/05-modulos.md:350`, `TurnoService.java:127`, `VentaService.java:149`, `CajaController.java:434` — Un ticket nuevo que queda en memoria mientras se visita el panel es invisible para el corte de otra instancia. Si esa instancia cierra el turno, cobrar y pausar el ticket fallan porque sigue ligado al turno anterior.  
   Por qué importa: La X y «Cerrar sesión» también quedan bloqueados porque dependen de poder pausarlo. El mensaje actual ofrece salidas que el servicio ya rechaza y deja la cancelación como única salida normal.  
   Sugerencia: Impedir una segunda instancia operativa sobre la misma base, en consonancia con la decisión de una sola caja, o definir una recuperación explícita cuando cambie el turno. Desde el panel, llevar al usuario de vuelta al ticket si no puede salir.

9. [MEDIA] `contexto/05-modulos.md:345`, `AuthService.java:140`, `AuthService.java:211`, `Permisos.java:44` — Subir `version_sesion` invalida las sesiones del usuario, pero las autorizaciones que ese jefe ya dio en sesiones de cajeros no guardan su versión.  
   Por qué importa: Si se cambia una contraseña por haber quedado expuesta, una autorización previa sigue siendo consumible hasta dos minutos después mientras el jefe siga activo.  
   Sugerencia: Guardar la versión del jefe en la transacción que valida su contraseña y volver a comprobarla al consumir la autorización. Si el jefe cambia su propia contraseña desde Usuarios, llevarlo al inicio de sesión por la ruta que conserva cualquier ticket pendiente.

10. [MEDIA] `contexto/05-modulos.md:359`, `VentaService.java:180`, `Ticket.java:141` — Repreciar todas las líneas al reanudar contradice el precio congelado al agregar. Quitar automáticamente los productos desactivados deja sin definir qué ocurre si era el único renglón de una venta con toma.  
    Por qué importa: Una pausa rutinaria puede cambiar el importe ya comunicado al cliente. Si se quita la única línea, la venta puede quedar sin una resolución clara mientras su registro sigue pendiente para el corte.  
    Sugerencia: Conservar el precio congelado, salvo que el dueño apruebe cambiar la regla. Mostrar los productos desactivados antes de cobrar y pedir confirmación para quitarlos. Si no queda ninguno, ofrecer cancelar con autorización o dejar la venta en pausa.

11. [MEDIA] `contexto/05-modulos.md:361`, `ProductoDAOSQLite.java:82`, `BusquedaDialogo.java:37` — La búsqueda propuesta solo menciona el nombre y difiere los resultados. F2 hoy busca también por código y Enter agrega inmediatamente el primer resultado de la consulta visible.  
    Por qué importa: Se puede perder la búsqueda por código y, durante la espera, Enter puede elegir un producto de la consulta anterior si la lista sigue activa.  
    Sugerencia: Mantener la búsqueda por nombre o código. Invalidar los resultados al cambiar el texto y hacer que Enter resuelva la consulta vigente sin esperar los 150 ms.

12. [MEDIA] `contexto/05-modulos.md:325`, `V3__caja.sql:144`, `ConfiguracionService.java:52` — La versión comercial puede empezar a vender alcohol con el horario provisional de 10:00 a 22:00. El alta inicial configura la tienda y las cuentas sin pedir que el jefe revise ese horario.  
    Por qué importa: El bloqueo funciona con el horario guardado, aunque la tienda nunca lo haya confirmado.  
    Sugerencia: Mantener habilitada la venta de los demás productos y pedir al jefe que confirme el horario de su tienda antes de permitir el primer cobro de alcohol.

## Choques con el resto del proyecto

- `contexto/05-modulos.md:50` congela el precio al agregar. G2.5 lo cambia al reanudar. Hace falta una decisión explícita del dueño.
- `contexto/04-ux-seguridad.md:26` exige contraseña del jefe para cancelar una venta completa y para ajustes desde Caja. G2.1 exime al jefe al cancelar y G3 no aclara si un ajuste delegado desde el panel del cajero conserva la autorización. Si se aprueban esas excepciones, deben delimitarse en el servicio, conservar la confirmación y la bitácora, y actualizar la regla escrita.
- `contexto/05-modulos.md:158` establece que el costo de una entrada actualiza el catálogo. G3 separa el permiso de registrar entradas del de cambiar costos. La regla debe distinguir qué se registra en la factura y quién puede actualizar el catálogo.

## Lo que está bien

- `VACUUM INTO` responde al requisito de obtener una copia coherente con WAL. Comparar todo el resumen del corte corrige el caso en que cambian los importes por método pero el efectivo esperado queda igual. La confirmación de cambio grande con foco en «Corregir» protege el flujo de Enter.
- Las ventas y devoluciones ya registran al usuario que las ejecuta. La caja del jefe puede conservar esa atribución al compartir el turno.
- Revisión estática del plan contra `version-1.0.1`, cuyo código coincide con `v1.0.0`. La captura indicada no existe.