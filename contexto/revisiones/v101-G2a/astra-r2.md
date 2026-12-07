VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `barra-superior.fxml:13` — La barra ya cabe con «OKZO», pero la marca y el título de sección tienen su ancho preferido como mínimo. Un nombre válido como «SUPERMERCADO Y ABARROTES DE LA HUASTECA» tiene 39 de los 40 caracteres permitidos y mide aproximadamente 757 px con Noto Sans Bold a 32 px. A 1000 px de ancho, al sumar «Panel del jefe», los márgenes y las separaciones, falta espacio incluso para un solo botón de «Cerrar sesión». El cálculo usa `TiendaService.java:22`, `base.css:52`, `base.css:63` y las dimensiones visibles en `14c-jefe-barra-panel-1000x640.png`.
   
   Por qué importa: Con un nombre comercial admitido, las acciones pueden quedar fuera de la ventana aunque pasen a otra fila. La prueba de `VistasTest.java:1907` compara el ancho de cada control con su ancho preferido, pero un botón completo también puede quedar fuera del área visible.
   
   Sugerencia: Permitir que el grupo de acciones pase debajo de la marca y la sección cuando falte espacio. Comprobar con un nombre largo que los cuatro bordes de cada control queden dentro de la ventana.

2. [BAJA] `AutorizacionDialogo.java:40` — Al iniciar una devolución desde la caja del jefe, la ayuda dice «Pide al jefe que escriba su contraseña», aunque quien lee el mensaje ya es el jefe.
   
   Por qué importa: La instrucción da a entender que hace falta otra persona para continuar.
   
   Sugerencia: Mostrar «Escribe tu contraseña para autorizar la devolución» cuando la sesión sea del jefe y conservar el texto actual para el cajero.

## Choques con el resto del proyecto

El ancho mínimo de la marca entra en conflicto con dos condiciones admitidas a la vez: un nombre de tienda de hasta 40 caracteres y una ventana de 1000 × 640 con letra de 20 px. `TiendaService.java:22`, `contexto/03-ui.md`.

## Lo que está bien

Para «OKZO» y «Don Beto · Jefe», las capturas confirman las dos correcciones de la ronda 1. «Cerrar sesión» pasa completo a la segunda fila y los tres botones de apertura se leen con letra de 20 px y densidad táctil. «Abrir caja» conserva la prioridad visual. `14c-jefe-barra-panel-1000x640.png`, `14d-jefe-apertura-1000x640.png`.

En Invierno claro, «Cobrar» destaca sobre la navegación y la confirmación muestra los mismos $29.50 del ticket. La separación nueva de la barra usa `em` y hereda la paleta. La verificación visual de esta ronda se limita a las capturas en modo claro. `14a-jefe-caja.png`, `14b-jefe-confirma-cancelar.png`, `base.css:67`.