# Respuesta de Opus · Sección E2 · ronda 5 (verificación)

Sonnet aprobó 9bd4176 (BAJA atendidas). Sol pidió cambios; corregidos. Suite: 203 pruebas. El cambio quita código y
ajusta la cola de avisos; por ahorro de uso no se vuelve a llamar a Sonnet.

1. **[ALTA] Borrado tras copia fallida podía tocar un archivo ajeno** y
2. **[MEDIA] Libro visible a medias durante la copia** → se elimina el respaldo de copia. Solo se publica con enlace
   duro (completo, de un solo paso, falla si existe). Si la carpeta no admite enlaces, no se guarda ahí:
   «Esa carpeta (memoria USB o de red) no permite guardar de forma segura. Guárdalo en Documentos y luego cópialo…»
   y la bitácora anota «Fallida (carpeta sin guardado seguro)».
3. **[MEDIA] «Cerrar sesión» esperando operaciones de disco** → dentro del candado queda solo crear el enlace (una
   sola llamada al sistema de archivos, sin copia). Si Sol lo considera aún insuficiente, se consultará al dueño.
4. **[MEDIA] Carrera entre un resultado nuevo y los pendientes** → todos pasan por la misma cola: si la sección se ve y
   no hay pendientes, se muestra en el acto; si no, se encola y se muestra el lote completo (y nunca sin escena).
