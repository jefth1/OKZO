# Respuesta a la ronda 1 de Astra y Sol · G2d

Las correcciones están en el commit «G2c/G2d: correcciones de la revisión r2» (el último de la rama). Para G2d,
revisa `git show HEAD -- src/main/java/com/pos/modulos/trabajador/dialogos/BusquedaDialogo.java src/test/java/com/pos/app/VistasTest.java`.
La suite completa pasa: 360 pruebas.

## Astra 1 y Sol 1 · [MEDIA] Enter en la lista y doble clic sobre una lista vieja

Corregido.
- Al editar el texto se quita la selección.
- Enter en la lista, el doble clic y «Agregar» pasan por `elegirDeLaLista()`. Si la lista no era del texto actual,
  primero se renueva, con la primera fila elegida a la vista, y **no se agrega nada**: el cajero confirma otra vez.
- `VistasTest.laBusquedaF2…` ahora elige un yogur de la lista vieja y presiona Enter en la lista. La lista se renueva
  con el café elegido y el ticket queda vacío.

## Astra 2 y Sol 2 · [MEDIA] «Agregar» dependía de si ya habían pasado los 150 ms

Corregido de la forma que sugieren los dos:
- al renovar la lista, la primera fila queda elegida a la vista;
- «Agregar» usa siempre la fila elegida;
- si al pulsarlo la lista estaba vieja, solo la renueva y espera otra confirmación;
- Enter en el campo conserva su atajo: el primer resultado de la consulta vigente.

## Sol 3 · [BAJA] Un fallo de SQLite en F2

Corregido. `asegurarVigente` atrapa el fallo técnico:
- la lista queda con «No se pudo buscar»;
- el diálogo dice «No se pudo buscar por un problema técnico. Presiona Enter para reintentar; si sigue, reinicia la
  aplicación.»;
- el texto se conserva y el detalle va a la consola;
- como `buscado` queda en `null`, Enter reintenta.
