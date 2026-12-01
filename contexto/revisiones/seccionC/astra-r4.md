VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `9c2-producto-conflicto.png` — Tras guardar, el encabezado de Productos todavía tapa la parte superior del renglón seleccionado. El nombre «Papas con sal 45 g» y la etiqueta «Alcohol» quedan parcialmente ocultos.  
   Por qué importa: El aviso confirma el nombre, pero el jefe tiene que desplazar la tabla para leer completa la clasificación que se conservó.  
   Sugerencia: Al recuperar la selección, dejar el renglón entero dentro del área visible. Verificar en `9c2-producto-conflicto.png` que tanto el nombre como «Alcohol» queden por debajo del encabezado (`ProductosSeccion.java:184`).

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

Quedó corregido el hallazgo de severidad media de la ronda 3. Cuando otra ventana crea y asigna «Semillas y granos», el selector muestra esa categoría. En el mismo formulario se ven «Kilo (granel)», el precio capturado de `16.00` y el aviso completo que pide revisarlo por kilo antes de guardar. Tanto «Cancelar» como «Guardar» permanecen visibles (`ProductoDialogo.java:234`, `9c3-producto-conflicto-unidad.png`).