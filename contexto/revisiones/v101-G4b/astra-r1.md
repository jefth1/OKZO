VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `12d-jefe-importar-1000x640.png` — Con letra muy grande y densidad táctil, la vista previa anuncia «1 con error», pero el único renglón visible es una entrada válida. El aviso fijo pide corregir el Excel sin indicar qué fila ni qué dato corregir. `ImportarDialogo.java:203` desplaza el cuerpo hasta el inicio del resultado, aunque el detalle del error queda debajo de la tabla.  
   Por qué importa: En el tamaño mínimo admitido, el jefe tiene que buscar el motivo del bloqueo antes de volver a Excel.  
   Sugerencia: Incluir el número de fila y la corrección del primer error en el aviso fijo. En `12-jefe-importar-vista-previa.png` ya se ve el texto que serviría para ello: «Fila 4 · Atún en agua 140 g» y «escribe la unidad (Pieza o Kg)».

2. [MEDIA] `docs/DISENO.md:71` — El apartado de primera ejecución presenta la apariencia como parte del alta de la tienda, indica que el jefe crea un PIN y remite a «Configuración → Apariencia». El flujo vigente del mismo documento sitúa la personalización después del login, y el formulario inicial pide contraseña (`docs/DISENO.md:110`, `docs/DISENO.md:116`, `configuracion-inicial.fxml:61`).  
   Por qué importa: Quien use el diseño para revisar la 1.0.1 encontrará dos secuencias distintas para el primer acceso.  
   Sugerencia: Dejar un solo recorrido vigente: alta de la tienda y contraseña del jefe, login y asistente de apariencia por usuario. Para cambios posteriores, usar el nombre del botón «Apariencia» que se ve en `12c-jefe-exportar-productos.png`.

3. [BAJA] `docs/DISENO.md:82` — La guía técnica indica que hay un archivo CSS por estación y modo. `GestorTema.java:96` genera la hoja de colores a partir de la paleta, tal como ya explica `docs/DISENO.md:123`.  
   Por qué importa: La primera indicación dirige a quien mantiene los temas a buscar ocho archivos.  
   Sugerencia: Conservar la explicación de `Estacion`, `GestorTema` y `base.css` en un solo apartado.

4. [BAJA] `VistasTest.java:62` — Al terminar la clase, `usarRelojDePrueba(null)` limpia el reloj reservado para la próxima inicialización. El reloj activo que devuelve `Contenedor.reloj()` conserva la fecha de prueba hasta la siguiente llamada a `inicializar` (`Contenedor.java:85`, `Contenedor.java:107`).  
   Por qué importa: Otra prueba de la misma JVM que consulte la fecha antes de reinicializar puede heredarla. En el arranque normal de la aplicación se usa el reloj del sistema.  
   Sugerencia: Restablecer también el reloj activo al cerrar `VistasTest`.

## Choques con el resto del proyecto

Las discrepancias entre la guía y la interfaz vigente están en los hallazgos 2 y 3.

## Lo que está bien

En `12b-jefe-importar-listo.png`, la confirmación distingue el producto nuevo de la entrada, y «Agotado» y «Bajo» se leen junto a la existencia sin depender del color. En `12c-jefe-exportar-productos.png`, «Nuevo producto» conserva la jerarquía primaria y la confirmación de exportación muestra la cantidad y el destino. Las cuatro capturas corresponden al modo claro.