VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `TiendaService.java:158`, `V7__ley_seca_revision.sql:7`, `f7dcadf^:ReglaAlcoholDAOSQLite.java:79` — Si quedan abiertas dos instancias, una anterior a V7 y otra actualizada, la anterior puede cambiar el motivo de un día sin cambiar su revisión. La instancia nueva compara solo la revisión y acepta una confirmación abierta antes de ese cambio. Comprobé en SQLite en memoria que la escritura anterior cambia el motivo y conserva la revisión.  
   Por qué importa: La confirmación anterior borra una regla que otro jefe acaba de editar y Caja puede volver a vender alcohol ese día.  
   Sugerencia: Comparar también el motivo dentro de la transacción y hacer que la base renueve la revisión en cada alta o edición, incluidas las escrituras de una instancia anterior.

## Choques con el resto del proyecto

El borrado desde la instancia actualizada puede eliminar un cambio de otra ventana, en contra de `contexto/05-modulos.md:213`.

## Lo que está bien

En `f7dcadf`, las altas y ediciones hechas con V7 renuevan la revisión. El servicio rechaza dentro de la transacción una confirmación anterior cuando el día se quita y se vuelve a registrar con el mismo motivo. La prueba escrita cubre ese caso. `ReglaAlcoholDAOSQLite.java:79`, `TiendaService.java:152`, `JefeAdministracionTest.java:271`.

Cuando el día ya fue quitado, la tarjeta solo afirma que la lista muestra lo vigente después de recargarla. Si falla la lectura, el aviso indica que hay que salir de Configuración y volver a entrar. `TiendaService.java:157`, `ConfiguracionSeccion.java:299`, `ConfiguracionSeccion.java:303`.

Revisión estática del commit y comprobación puntual en SQLite en memoria. No ejecuté Maven.