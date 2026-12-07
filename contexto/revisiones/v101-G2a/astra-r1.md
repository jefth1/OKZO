VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `barra-superior.fxml:18` — Con el nuevo botón, la barra del jefe supera el ancho mínimo admitido. Para «OKZO» y «Don Beto · Jefe», con letra de 20 px y densidad táctil, los textos completos, botones y espacios requieren aproximadamente 1028 px en Caja y 1042 px en el panel, incluso con el separador flexible reducido a cero (`base.css:52`, `base.css:69`, `base.css:375`).
   Por qué importa: A 1000 × 640, la identidad del usuario y las acciones de navegación ya no caben completas en la misma fila.
   Sugerencia: Permitir que el grupo de acciones pase a una segunda fila cuando falte ancho. Verificar ambos sentidos de navegación con la misma cuenta de `14a-jefe-caja`.

2. [MEDIA] `AperturaDialogo.java:30` — Al añadir «Panel del jefe», los tres botones de «Abrir caja» dejan de caber completos en densidad táctil. Con letra de 20 px, la fila requiere aproximadamente 624 px y la tarjeta deja unos 614 px interiores. Los botones están en un `HBox` de una sola fila (`Dialogo.java:49`, `base.css:375`, `base.css:550`, `base.css:569`).
   Por qué importa: El jefe encuentra el recorte antes de abrir turno, incluso en una ventana grande, porque la tarjeta tiene un ancho máximo de 34 em.
   Sugerencia: Aplicar a esta apertura la clase existente `dialogo-ancho` y verificar que «Panel del jefe», «Cerrar sesión» y «Abrir caja  Enter» se lean completos a 1000 × 640.

## Choques con el resto del proyecto

Ambos hallazgos afectan el requisito de conservar las etiquetas completas en el tamaño mínimo de ventana y con la apariencia elegida por el usuario (`contexto/03-ui.md`, regla 8).

## Lo que está bien

En `14a-jefe-caja`, «Panel del jefe» se distingue como navegación secundaria y «Cobrar» conserva la prioridad visual. En `14b-jefe-confirma-cancelar`, el importe coincide con el ticket, la ayuda explica a nombre de quién quedará la operación y «Volver  Esc» permite distinguir la salida de la confirmación. Las capturas muestran Invierno claro a 1200 × 760. Las medidas de los hallazgos se calcularon a partir de la tipografía y el CSS.