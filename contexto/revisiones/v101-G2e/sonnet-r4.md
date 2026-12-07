# Sonnet · G2e · ronda 4 (verificación del commit e9ab03b)

Alcance: las notas bajas de la ronda 3.

## Verificado
- [BAJA] Enter sobre «Guardar horario»: `guardarHorario.setOnKeyPressed` consume ENTER y llama `guardarHorario()`.
  Espacio sigue con el disparo normal del botón. Sin doble guardado, porque el evento se consume. Cerrada.
- [INFO] «la de fin»: ahora dice «la hora de fin». Cerrada.
- [INFO] `ayudaReglamento` visible al nacer: `textoHorario` fija visible/managed antes de mostrar la sección, así que
  no se ve nunca incorrecta. Cerrada.
- Sol 1 (`labelFor`): el panel usa `etiquetaDe("Inicio", inicio)` y `etiquetaDe("Fin", fin)`; el asistente tiene los
  `fx:id` `etiquetaDesde` y `etiquetaHasta` en el FXML, con `@FXML` y `setLabelFor` en `initialize`. Coinciden.
- Astra 1: la ayuda ahora dice «Verifica que el horario coincida con el reglamento de tu municipio.» y ya no repite el
  nombre del botón; la prueba de `VistasTest` usa `startsWith("Verifica que el horario")`.

## Hallazgos
Ninguno.

Veredicto: APROBADO
