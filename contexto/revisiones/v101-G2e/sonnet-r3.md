# G2e · Revisión de código · Sonnet · ronda 3 (verificación)

Alcance: `respuesta-r2.md` (G2e), commit `7b19657`. Solo lectura.

## Verificación

- **Enter ya no guarda a medias**: en Configuración, Enter en «Inicio» pasa a «Fin» y Enter en «Fin» enfoca «Guardar
  horario»; solo el botón llama a `guardarHorario()`, que confirma. En el asistente, Enter en «Inicio» pasa a «Fin»
  (el campo «Fin» no tiene acción, así que no termina la configuración). La prueba 10d comprueba que Enter en el
  inicio no guarda y que el botón sí.
- **Inicio / Fin**: etiquetas visibles, indicaciones de los campos, validaciones («Revisa la hora de inicio…» / «…de
  fin…»), conflicto con otro jefe («la hora de inicio y la de fin») y ayuda del cruce de medianoche, consistentes en
  las dos pantallas. La prueba del asistente asserta «hora de inicio». Con una sola hora tocada, el mensaje sale como
  «Tú también cambiaste la de fin»; ver hallazgo 2.
- **Estado y `ayudaReglamento`**: arriba queda un solo estado («Ahora se permite …, salvo los días de ley seca.» o el
  aviso rojo); al guardar, el mensaje es solo «Horario confirmado.» / «Horario guardado.»; el aviso del reglamento es
  una etiqueta propia que `textoHorario` muestra u oculta (visible y gestionada) según `confirmado`. La captura
  16g2 comprueba que ya no aparece una vez confirmado.
- **Horas iguales en el asistente**: `horarioEscrito` lanza un mensaje propio («deben ser distintas… ley seca se agrega
  después, en Configuración») antes de `validarHorario`, así que ya no menciona un panel que aún no existe; el foco va
  al campo de fin. En Configuración se conserva el mensaje del servicio con la sugerencia de ley seca.

## Hallazgos

1. **[BAJA] Enter sobre «Guardar horario» enfocado no hace nada.** El flujo ahora es Inicio → Fin → botón, pero un
   `Button` de JavaFX solo se activa con Espacio (Enter no lo dispara salvo que sea el botón predeterminado), y la
   sección no le agrega manejador de Enter (a diferencia de los diálogos del proyecto). Quien teclee el horario y
   presione Enter otra vez en el botón espera guardar y no pasa nada. Corrección: un `setOnKeyPressed` con Enter →
   `fire()` en ese botón, o decirlo en la ayuda («presiona Espacio o haz clic en Guardar horario»).
2. **[INFO]** El texto del conflicto con otro jefe, cuando solo cambió el fin, dice «Tú también cambiaste la de fin»:
   «la de fin» sin su antecedente suena cortado. Basta usar «la hora de inicio» y «la hora de fin» completas.
3. **[INFO]** `ayudaReglamento` nace visible y se oculta en la primera llamada a `textoHorario`; si la carga inicial
   falla antes de `mostrarHorario`, quedaría visible con `confirmado = true`. Solo presentación en un caso de error.

Ninguno bloquea.

Veredicto: APROBADO
