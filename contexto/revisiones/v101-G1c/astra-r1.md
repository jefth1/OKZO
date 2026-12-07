VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `restaurar-respaldo.fxml:23` — El paisaje queda fijo en Invierno claro incluso cuando el jefe entra desde Configuración con otra apariencia. La marca y el subtítulo sí toman el color de texto de la sesión (`base.css:22` y `base.css:42`).
   Por qué importa: En modo oscuro ambos rótulos quedan claros sobre el cielo pastel. El texto y su fondo usan paletas distintas.
   Sugerencia: Aplicar al paisaje la misma estación y modo que usa el formulario. Desde recuperación y configuración inicial corresponde la apariencia de la tienda.

2. [MEDIA] `RestaurarRespaldoController.java:126` — En `10g-restaurar-eleccion` hay cuatro respaldos con el mismo rótulo «6 de diciembre de 2026, 22:57 · después de un corte». La lista omite los segundos y el identificador que distingue archivos del mismo segundo.
   Por qué importa: Para identificar una copia concreta, el jefe tiene que abrir su resumen y volver a la lista si eligió otra.
   Sugerencia: Mostrar los segundos y, cuando coincidan fecha, hora y tipo, el sufijo del archivo que distingue cada copia.

3. [MEDIA] `RestaurarRespaldoController.java:130` — Con la carpeta vacía, «Usar el elegido» sigue habilitado como acción primaria. Al pulsarlo aparece un error que pide elegir un respaldo, aunque la lista carece de opciones (`RestaurarRespaldoController.java:156`).
   Por qué importa: En una computadora nueva, quien trae su copia en una memoria USB ve destacado un botón que no puede hacer avanzar la restauración.
   Sugerencia: En el estado vacío, ocultar «Usar el elegido» y dar el estilo primario a «Buscar otro archivo…». Mantener el mensaje que explica por qué la lista está vacía.

4. [MEDIA] `LoginController.java:72` — El aviso «Se restauró el respaldo» sustituye `.mensaje-error` por `.texto-suave`. Si después falla el PIN o la contraseña, el controlador cambia el texto de esa misma etiqueta sin recuperar el estilo de error (`LoginController.java:204`).
   Por qué importa: En el primer acceso tras restaurar, una credencial rechazada aparece como texto informativo, justo cuando vuelven a regir las credenciales del respaldo.
   Sugerencia: Usar una etiqueta propia para el aviso de restauración o restablecer `.mensaje-error` al mostrar un fallo de acceso.

5. [MEDIA] `restaurar-respaldo.fxml:82` y `LoginController.java:73` — Ambas pantallas afirman que la base anterior quedará o quedó guardada aparte. En la recuperación por archivo faltante que muestra `0-recuperacion`, solo se aparta una base si existe (`Restauracion.java:90`).
   Por qué importa: El mensaje de éxito le asegura al dueño que conserva una copia anterior que puede no existir.
   Sugerencia: Antes del cierre, decir «Si hay datos anteriores en esta computadora, OKZO los guardará aparte». En el login, confirmar que se instaló el respaldo y mencionar la carpeta anterior solo cuando se conozca.

6. [BAJA] `restaurar-respaldo.fxml:42` — La lista fija su altura preferida en 220 píxeles. Al aumentar la letra, cada fila crece dentro del mismo espacio y se ven menos respaldos a la vez.
   Por qué importa: La lista rompe la regla de dimensionar los controles en `em`, aunque el resto de la tarjeta sí escala.
   Sugerencia: Mover la altura preferida a una clase CSS en `em`.

## Choques con el resto del proyecto

El paisaje fijo rompe la continuidad con la apariencia del panel del jefe. El cambio de estilo en el login rompe el patrón de errores con `.mensaje-error`. Ambos choques se detallan en los hallazgos 1 y 4.

## Lo que está bien

En `10h-restaurar-confirmacion-1000x640` se leen la tienda, el último folio y la advertencia antes de la contraseña. El error aparece junto al campo y las dos acciones caben completas. En `1-configuracion-inicial` y `0-recuperacion`, la opción de restaurar aparece antes de los controles para crear una tienda vacía.