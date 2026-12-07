VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductosSeccion.java:268` — «Revisar productos» conserva la categoría que el jefe eligió antes. El panel reutiliza la vista (`PanelAdministradorController.java:126`) y la consulta aplica esa categoría (`ProductosSeccion.java:215`), aunque el aviso de Inicio cuenta los pendientes de toda la tienda (`ProductoService.java:112`).  
   Por qué importa: el jefe puede abrir el aviso y encontrar una lista vacía aunque haya productos esperando aprobación en otra categoría.  
   Sugerencia: seleccionar «Todas las categorías» dentro del bloque `llenando`, antes de la única recarga en `alMostrar()`.

2. [MEDIA] `docs/DISENO.md:71` — La configuración inicial aún se describe como un asistente de apariencia que crea al jefe con PIN. La pantalla real pide una contraseña de al menos ocho caracteres y deja la elección de apariencia para el primer inicio de sesión de cada usuario (`configuracion-inicial.fxml:36`, `configuracion-inicial.fxml:56`). La descripción del login también dice que todos entran con PIN (`docs/DISENO.md:91`).  
   Por qué importa: la guía prepara al jefe para pasos y credenciales distintos de los que encontrará al instalar y abrir OKZO.  
   Sugerencia: actualizar ambos apartados con el flujo actual y distinguir la contraseña del jefe del PIN de los cajeros.

3. [MEDIA] `docs/DISENO.md:103` — Falta explicar el bloqueo de alcohol tras actualizar desde la 1.0.0 o restaurar una base de esa versión. La migración deja el horario sin confirmar (`V10__busqueda_y_alcohol.sql:12`) y Caja rechaza el alcohol hasta que el jefe lo confirme (`ReglaAlcoholService.java:40`). El documento solo describe el bloqueo al agregar, aunque el servicio también valida al cobrar (`VentaService.java:383`).  
   Por qué importa: el jefe puede tener un horario ya capturado y seguir sin poder vender alcohol tras actualizar.  
   Sugerencia: indicar que el jefe debe revisar y guardar el horario en Configuración, aunque conserve las mismas horas. Mencionar que Caja valida al agregar y al cobrar.

4. [MEDIA] `mvnw:178` — En una primera ejecución sin `unzip`, el wrapper cambia la descarga a `.tar.gz` y después verifica ese archivo con el SHA-256 configurado para el `.zip` (`maven-wrapper.properties:3`, `mvnw:225`).  
   Por qué importa: en un entorno sin `unzip` y con la caché vacía, una descarga legítima se rechaza con un aviso de posible alteración.  
   Sugerencia: exigir `unzip` con un mensaje claro antes de descargar, o fijar y comprobar la suma correspondiente a cada formato.

5. [BAJA] `VistasTest.java:59` — La limpieza borra el reloj para la próxima inicialización, pero `Contenedor.reloj()` y los servicios ya creados conservan el reloj desplazado (`Contenedor.java:85`, `Contenedor.java:107`).  
   Por qué importa: otra clase del mismo proceso que consulte el contenedor antes de reinicializarlo recibe la fecha de prueba. En el commit revisado, `VistasTest` es la única clase que instala ese reloj.  
   Sugerencia: pasar el `Clock` explícitamente al inicializar el contenedor de pruebas y restaurar el estado del contenedor al terminar la clase.

6. [BAJA] `ImportarDialogo.java:163` — El nombre largo del Excel se abrevia y el nombre completo solo se muestra al pasar el ratón.  
   Por qué importa: con teclado o pantalla táctil, el jefe puede tener dos archivos con nombres abreviados iguales y carecer de una forma de confirmar cuál está en la vista previa.  
   Sugerencia: permitir consultar el nombre completo desde un control enfocable que también responda al tacto.

## Choques con el resto del proyecto

La guía de instalación contradice el flujo de credenciales del Módulo 1 y omite la confirmación del horario prevista en G2e (`contexto/05-modulos.md:3`, `contexto/05-modulos.md:559`).

## Lo que está bien

El arranque normal usa el reloj del sistema. La única llamada que instala el reloj de prueba está en `VistasTest`, y tanto el saludo del login como el nombre sugerido del Excel usan el reloj del contenedor (`PuestaEnMarcha.java:197`, `Contenedor.java:107`, `VistasTest.java:84`, `LoginController.java:66`, `ImportarDialogo.java:260`). La navegación sigue verificando las secciones permitidas antes de abrirlas, y la vista previa bloquea la importación ante errores y explica cómo corregirlos, como muestran las dos capturas del diálogo (`PanelAdministradorController.java:122`, `ImportarDialogo.java:188`). El resumen de la 1.0.1 recoge el traslado de datos, los respaldos y la aprobación de altas. Revisión estática de `8fc6c15` y de las capturas adjuntas. La suite quedó sin ejecutar.