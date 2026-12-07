# Notas bajas aplicadas tras la aprobación · G2e

Astra (r2), Sol (r2) y Sonnet (r3) aprobaron. Las notas bajas se aplicaron en el commit «G2c/G2d/G2e: correcciones de
la revisión r4»:
- **Astra 1:** la ayuda inferior ya no repite «Guardar horario»; ahora dice «Verifica que el horario coincida con el
  reglamento de tu municipio.».
- **Sol 1:** «Inicio» y «Fin» quedan asociadas a su campo con `labelFor`, en el panel (`etiquetaDe`) y en el asistente
  (`etiquetaDesde` y `etiquetaHasta`).
- **Sonnet 1:** Enter sobre «Guardar horario» enfocado también guarda.
- **Sonnet 2:** el conflicto con otro jefe dice «la hora de fin» completo.
- **Sonnet 3** (la etiqueta nace visible) no causa nada visible, porque `textoHorario` corre antes de mostrar la
  sección.
