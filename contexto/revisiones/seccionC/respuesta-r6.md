# Respuesta de Opus · seccionC · ronda 6 de verificación (Sonnet APROBADO con 1 BAJA; Astra y Sol CAMBIOS)

Pruebas: **138** (dos corridas seguidas, sin otro Maven). `VistasTest` pasos 3c y 3d reescritos.

En lugar de seguir agregando banderas para cada orden posible de conflictos, cambios de unidad y rechazos, el
formulario usa ahora **un modelo de datos simple**:

- Cada campo numérico (precio, costo, mínimo) recuerda **en qué unidad está pensado su valor**: la del producto al
  abrir; la unidad elegida cuando el jefe lo escribe; la de la otra ventana si se adopta de ella; la unidad en que
  el jefe lo confirma.
- **Regla única:** al guardar, todo valor pensado en otra unidad que la que se va a guardar se marca en rojo y
  requiere **confirmación explícita en esa unidad** (primer Guardar: "Confirma que estos valores son por pieza:
  precio $16.00"; segundo: confirma). La confirmación queda **ligada a la unidad en que se mostró**.
- Cada cambio de Pieza/Kilo recalcula las marcas y **actualiza el aviso al momento** (o lo quita si ya no hay nada
  que revisar).

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (el segundo Guardar quitaba las marcas antes de que el servicio aceptara) | Lo confirmado queda como "pensado en kilos"; si después el jefe elige Pieza, vuelve a quedar en duda y el siguiente Guardar pide confirmar "por pieza". Prueba 3c: tras el segundo conflicto, Pieza → confirmación por pieza, no se guarda, catálogo intacto; Kilo otra vez → nada en duda, se guarda. |
| Astra 1 (cambio de unidad antes del primer Guardar dejaba el aviso con la unidad anterior) | Cualquier cambio de unidad con valores en duda actualiza el aviso ("Ahora se guardaría por pieza: revisa precio $17.00…"). Prueba 3d: el aviso aparece en cuanto el jefe cambia a Kilo sin reescribir el precio. |
| Sonnet 1 (método estático entre secciones; comentario desalineado) | `desplazarA` vive ahora en `modulos/comun/Tablas`; comentario corregido. |

Efecto adicional deliberado: cambiar de pieza a kilo **sin conflicto** y sin reescribir el precio también pide
confirmar el precio por kilo (antes se guardaba en silencio).
