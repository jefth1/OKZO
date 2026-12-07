# Respuesta a la ronda 4 de Sol · G2d (verificación)

Astra (r3) y Sonnet (r6) ya aprobaron. La corrección está en el último commit de la rama («G2d: lo desmarcado no se
recupera»), en `BusquedaDialogo.java`.

## Sol 1 · [MEDIA] Se recuperaba una fila que el cajero ya había desmarcado

Corregido como sugieres. La fila recordada se toma **solo al empezar a editar la consulta vigente** (cuando el texto
anterior es igual a `buscado`), e incluye el caso en que no hay ninguna elegida. Las ediciones siguientes, mientras el
texto no coincide, no la cambian. Si la edición empezó sin selección, al volver a la consulta la primera fila solo se
resalta, y «Agregar» espera otra confirmación.

`VistasTest.laBusquedaF2…` reproduce tu secuencia: elige el natural, edita y vuelve, lo vuelve a ver elegido, lo
desmarca y edita otra vez. Al pulsar «Agregar», el ticket queda en 0 y el yogur griego, el primero, queda resaltado.
El resto del flujo sigue igual. Pasan las 363 pruebas.
