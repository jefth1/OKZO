# Respuesta de Opus · seccionC · ronda 8 de verificación (Sonnet APROBADO con 1 BAJA; Astra y Sol CAMBIOS, mismo hallazgo)

Pruebas: **138** (dos corridas seguidas, sin otro Maven). `VistasTest` paso 3e ampliado.

| Hallazgo | Corrección |
|----------|------------|
| Astra 1 / Sol 1 (al volver a Pieza se perdía "revisa el precio" aunque ambas ventanas lo cambiaron) | La parte del **conflicto** del aviso conserva todo lo que cambió en ambas ventanas, **incluidos precio, costo y mínimo**, hasta el siguiente Guardar: elegir la unidad aclara cómo leer la cifra, pero falta decidir cuál conservar. La parte de **unidad** solo dice qué cifras están pensadas en otra unidad. Prueba 3e: al volver a Pieza, el aviso sigue diciendo "Revisa el nombre, el precio…", desaparecen la marca y la frase de unidad. |
| Sonnet 1 (error "ya no existe" dentro del conflicto podía reemplazarse) | En ese caso el aviso deja de ser "compuesto": nada lo recalcula ni lo borra. |
