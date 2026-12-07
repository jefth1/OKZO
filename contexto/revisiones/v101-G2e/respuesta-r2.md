# Respuesta a la ronda 1 de Astra y Sol · G2e

Las correcciones están en el último commit de la rama («G2c/G2d/G2e: correcciones de la revisión r3»), en
`ConfiguracionSeccion.java`, `ConfiguracionInicialController.java`, `configuracion-inicial.fxml` y `VistasTest`.
La suite completa pasa: 360 pruebas.

## Astra 1 y Sol 3 · Mensajes contradictorios después de confirmar

Corregido.
- Arriba queda un solo estado: «Ahora se permite de 10:00 a 22:00, salvo los días de ley seca.».
- Al guardar, el mensaje solo dice «Horario confirmado.» (o «Horario guardado.»), sin repetir el horario.
- El aviso de revisar el reglamento es una etiqueta aparte que solo se ve mientras falta confirmar. La captura nueva
  `16g2-configuracion-alcohol-ya-confirmado` comprueba que ya no aparece.
- La ayuda del cruce de medianoche se queda siempre.

## Astra 2 · «a»/«de» y «hasta»/«desde»

Corregido: las dos pantallas usan ahora las etiquetas visibles «Inicio» y «Fin».
- Los textos de ayuda de los campos son «Inicio, p. ej. 10:00» y «Fin, p. ej. 22:00».
- Las validaciones dicen «Revisa la hora de inicio…» o «…de fin…».
- El conflicto con otro jefe habla de «la hora de inicio» y «la de fin».
- La ayuda dice «Si la hora de fin es anterior a la de inicio, la venta termina al día siguiente (p. ej. 18:00 a
  02:00).».

## Sol 1 · [MEDIA] Enter en un campo confirmaba un horario a medio editar

Corregido. En Configuración, Enter en «Inicio» pasa a «Fin», y Enter en «Fin» enfoca «Guardar horario». Solo el
botón guarda y confirma. En la configuración inicial, Enter en «Inicio» pasa a «Fin».

`VistasTest` (`10d`) comprueba que Enter en el inicio no guarda nada, y desde ahí guarda con el botón.

## Sol 2 · [BAJA] Horas iguales en la configuración inicial

Corregido. El mensaje del asistente es propio: «La hora de inicio y la de fin deben ser distintas. Los días sin venta
de alcohol (ley seca) se agregan después, en Configuración.».
