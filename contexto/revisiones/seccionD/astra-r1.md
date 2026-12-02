VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ConfiguracionSeccion.java:187` — El error de fecha aparece debajo del título «Configuración», lejos del campo que hay que corregir. La confirmación de «Agregar día» aparece en el mismo sitio (`10d-jefe-configuracion`). A 1000 × 640 con letra 20, hay que desplazarse más allá de la cabecera para llegar a «Días de ley seca» (`10e-jefe-configuracion-1000x640`).
   Por qué importa: El jefe puede pulsar «Agregar día» y quedarse viendo el formulario sin saber si la fecha se guardó o qué debe corregir.
   Sugerencia: Mostrar el error o la confirmación dentro de la tarjeta que originó la acción, junto a sus controles.

2. [MEDIA] `ConfiguracionSeccion.java:155` — Al guardar el nombre de la tienda se actualizan el campo y el aviso, pero la barra superior conserva el nombre anterior. `BarraSuperiorController.java:20` solo carga el nombre al inicializarse.
   Por qué importa: El jefe ve dos nombres distintos en la misma pantalla, justo donde se le indica que el cambio aparece en la barra superior.
   Sugerencia: Actualizar la etiqueta de la barra con el nombre que devuelve el guardado.

3. [MEDIA] `UsuariosSeccion.java:119` — Después de dar de alta a un usuario, la tabla vuelve a seleccionar al usuario anterior o al primero de la lista (`UsuariosSeccion.java:93`). El aviso identifica al recién creado, mientras «Cambiar PIN» o «Cambiar contraseña» actúa sobre otra persona.
   Por qué importa: Si el jefe continúa desde la tabla, puede abrir el cambio de credencial para la cuenta equivocada.
   Sugerencia: Seleccionar el usuario recién creado y desplazar la tabla hasta su renglón, como ya hace el directorio.

## Choques con el resto del proyecto

El alta en Usuarios difiere del patrón visible en `10b-jefe-proveedores` y `10c-jefe-clientes`, donde el aviso y el renglón seleccionado identifican al mismo contacto.

## Lo que está bien

Las capturas de Usuarios, Proveedores y Clientes mantienen una sola acción primaria, muestran los atajos en los botones y conservan la jerarquía visual en claro y oscuro. En `10e-jefe-configuracion-1000x640`, «Guardar horario» pasa a la fila siguiente y deja legibles ambos campos con letra 20 y densidad táctil.