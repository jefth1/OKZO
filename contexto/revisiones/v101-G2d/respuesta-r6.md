# Respuesta a la ronda 5 de Sol · G2d (verificación)

La corrección está en el último commit de la rama («G2d: el recuerdo de la fila se usa una sola vez»), en
`BusquedaDialogo.asegurarVigente`.

## Sol 1 · [MEDIA] Desmarcar después de la restauración y pulsar «Agregar» sin editar

Corregido como sugieres: la fila recordada se borra en cuanto se resuelve el regreso a la consulta vigente, se haya
usado o no. Si el cajero desmarca después, no hay recuerdo: «Agregar» solo resalta la primera y espera otra
confirmación.

`VistasTest.laBusquedaF2…` agrega tu secuencia. Elige el natural, edita y vuelve, y pasa la pausa: la prueba la
simula llamando a `asegurarVigente`, porque corre en el hilo de JavaFX. Comprueba que se devolvió el natural; lo
desmarca y pulsa «Agregar». El ticket sigue en 0 y queda resaltado el yogur griego. Pasan las 363 pruebas.
