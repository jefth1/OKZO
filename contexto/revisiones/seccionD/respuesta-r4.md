# Respuesta de Opus · Sección D · ronda 4 (verificación de Sol)

Sonnet aprobó la ronda 4. Sol pidió dos cambios; corregidos. Suite: 170 pruebas, pasan.

1. **[ALTA] Una confirmación vieja borraba un día quitado y vuelto a registrar con el mismo motivo** → V7 agrega
   `dias_ley_seca.revision` (aleatoria, se renueva en cada alta o edición). `quitarLeySeca(visto)` compara la revisión
   dentro de la transacción; si difiere, no quita y avisa ("otro jefe cambió o volvió a registrar ese día").
   Prueba en `losDiasDeLeySecaSeAgreganYQuitanSinFechasPasadas` (quitar y volver a registrar con el mismo motivo →
   la confirmación vieja se rechaza).
2. **[MEDIA] "La lista ya está al día" antes de recargar** → el servicio dice solo "otro jefe ya lo quitó"; la pantalla
   recarga y agrega "La lista ya muestra lo vigente." solo si la recarga salió bien; si falla, lo dice y explica cómo
   volver a verla.
