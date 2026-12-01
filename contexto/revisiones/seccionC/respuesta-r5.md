# Respuesta de Opus · seccionC · ronda 5 de verificación (Sonnet APROBADO sin hallazgos; Astra y Sol CAMBIOS)

Pruebas: **138** (dos corridas seguidas, sin otro Maven). `VistasTest` paso 3d ampliado.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (ALTA) / Astra 1 (la confirmación seguía vigente al cambiar de unidad) | La confirmación de valores en duda queda **ligada a la unidad mostrada**: si el jefe cambia Pieza/Kilo con pendientes ya mostrados, se invalida y el siguiente Guardar la pide otra vez en la unidad nueva. Prueba 3d: tras "Confirma … por kilo: precio $17.00", el jefe elige Pieza → el siguiente Guardar dice "por pieza: precio $17.00", no guarda y el catálogo sigue intacto. |
| Astra 2 (renglón cortado al pie en `9c3`) | El desplazamiento se hace después de acomodar la pantalla ya con el aviso visible (`InventarioSeccion.desplazarA`, usado también en Productos), con un renglón de margen arriba. `9c2` y `9c3`: renglón completo. |
| Sol 2 (instrucción del historial fallido) | "No se pudo cargar el historial. Vuelve a abrir Inventario para reintentar." |
