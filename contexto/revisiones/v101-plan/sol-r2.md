VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `contexto/05-modulos.md:406`, `contexto/05-modulos.md:413`, `ProductoService.java:91`, `VentaService.java:81` — «Por revisar» avisa al jefe después de que el producto ya quedó vendible. Caja aplica la restricción de alcohol según la clasificación guardada.  
   Por qué importa: Un alta con precio equivocado o con alcohol sin marcar puede cobrarse antes de que el jefe la revise. Reservar al jefe la posibilidad de quitar la marca protege los productos ya clasificados.  
   Sugerencia: Permitir al cajero capturar el alta y exigir aprobación del jefe en el servicio para publicar su precio, unidad y clasificación de alcohol.

2. [ALTA] `contexto/05-modulos.md:404`, `contexto/05-modulos.md:406`, `contexto/05-modulos.md:408`, `ProductoService.java:91`, `ProductoService.java:133`, `Unidad.java:39` — El plan delega el alta y el cambio de unidad, pero deja sin resolver su efecto sobre permisos separados. El alta actual acepta costo y existencia inicial y registra esta última como entrada. Cambiar la unidad de un producto existente también cambia cómo se aplica su precio, aunque la cifra quede igual.  
   Por qué importa: Si se conserva ese contrato, «Alta y edición» puede autorizar una entrada que el jefe deshabilitó o cambiar la base de cobro de un producto sin permiso para cambiar precios.  
   Sugerencia: Exigir «Registrar entradas» para la existencia inicial y «Cambiar precios y costos» para fijar el costo de catálogo o cambiar la unidad de un producto existente. Conservar los bloqueos de unidad por movimientos y ventas guardadas.

3. [ALTA] `contexto/05-modulos.md:333`, `contexto/05-modulos.md:342`, `contexto/05-modulos.md:359`, `MainApp.java:35`, `ConexionBD.java:146`, `Migraciones.java:46` — El candado nuevo coordina las versiones que lo respeten. La 1.0.0 abre la misma base en WAL sin tomarlo y su migrador permite continuar cuando el esquema es posterior al que conoce.  
   Por qué importa: Una copia anterior puede seguir escribiendo entre el respaldo previo y la sustitución, o abrir la base actualizada sin aplicar las restricciones nuevas.  
   Sugerencia: Definir cómo se retira el acceso de la 1.0.0 a la base operativa antes de actualizar o restaurar. Verificar el caso con el ejecutable portable anterior.

4. [ALTA] `contexto/05-modulos.md:362`, `VentaDAOSQLite.java:161`, `VentaService.java:307` — El máximo de los folios guardados puede quedar por debajo del mínimo que dejó una restauración anterior. En una instalación limpia tampoco existe la base reemplazada de la que el plan toma ese máximo.  
   Por qué importa: Una segunda restauración antes del siguiente cobro puede olvidar folios ya entregados. Una copia antigua recuperada en otro equipo tampoco puede acreditar los folios emitidos después de la copia.  
   Sugerencia: Conservar el mayor valor entre los mínimos ya registrados y el siguiente folio según las ventas de ambas bases. Para recuperación en otro equipo, definir cómo recuperar un límite verificable o iniciar una serie distinta antes de cobrar.

5. [ALTA] `contexto/05-modulos.md:354`, `contexto/05-modulos.md:356`, `V1__inicial.sql:8`, `V1__inicial.sql:16` — La confirmación muestra el nombre de la tienda, pero el esquema solo tiene un ID fijo y un nombre editable. El plan carece de una regla para distinguir y rechazar una copia de otra tienda cuando ya hay una base vigente.  
   Por qué importa: Dos sucursales pueden compartir nombre. Elegir la copia equivocada sustituiría las cuentas y las operaciones por las de otra tienda.  
   Sugerencia: Comparar un identificador persistente de tienda antes de autorizar la sustitución. Definir una confirmación específica para copias anteriores a ese identificador.

6. [MEDIA] `contexto/05-modulos.md:354`, `contexto/05-modulos.md:359`, `MainApp.java:35`, `ConfiguracionService.java:38` — La instalación limpia tiene una ruta de recuperación, pero una base existente e ilegible puede impedir llegar tanto a Configuración como al asistente inicial. El arranque actual inicializa la base antes de mostrar cualquiera de esas pantallas.  
   Por qué importa: El jefe puede tener un respaldo válido y quedarse sin forma de usarlo desde OKZO.  
   Sugerencia: Abrir el flujo autenticado de recuperación antes de la inicialización normal cuando la base sea ilegible. Conservar el archivo dañado aparte antes de instalar la copia verificada.

7. [MEDIA] `contexto/05-modulos.md:344`, `contexto/05-modulos.md:350`, `contexto/05-modulos.md:366`, `V1__inicial.sql:20`, `LibroExcel.java:240` — El respaldo manual admite destinos externos, pero el plan deja sin definir cómo proteger el temporal desde su creación y qué hacer si el destino no admite permisos privados o publicación segura. El flujo de Excel ya distingue carpetas que no permiten publicar de un solo paso sin sobrescribir.  
   Por qué importa: El temporal también contiene los hashes de las credenciales. Un destino compartido puede exponerlos antes de que aparezca el archivo final, y un destino incompatible puede dejar al jefe sin su copia externa.  
   Sugerencia: Definir las garantías exigidas al destino antes de escribir. Ante una carpeta incompatible, explicar la causa y ofrecer el guardado en la carpeta privada.

## Choques con el resto del proyecto

- `contexto/05-modulos.md:137` exige confirmar los valores cuando cambia la unidad a la que corresponden. La delegación de unidad en `contexto/05-modulos.md:406` debe conservar esa confirmación y respetar el permiso que protege el precio vigente.

## Lo que está bien

- El plan conserva el precio congelado, da salida a la venta pausada cuyo único producto fue desactivado y vincula Enter a la consulta vigente por nombre o código. `contexto/05-modulos.md:385`, `contexto/05-modulos.md:389`
- La autorización pendiente queda ligada a la versión del jefe y la actualización bloquea la venta de alcohol hasta confirmar el horario. `contexto/05-modulos.md:369`, `contexto/05-modulos.md:393`
- El plan separa el cierre del turno del resultado del respaldo y permite reintentar únicamente la copia. `contexto/05-modulos.md:347`