# Respuesta de Opus · seccionC · ronda 7 de Astra y Sol (Sonnet r7 APROBADO; su BAJA ya corregido en `respuesta-r7.md`)

Pruebas: **138** (dos corridas seguidas, sin otro Maven). `VistasTest`: paso 2b ampliado; pasos nuevos 3e y 3f
(capturas `9c5`, `9c6`); paso 3d ajustado a la regla nueva.

| Hallazgo | Corrección |
|----------|------------|
| Astra 1 (al corregir un campo, el aviso seguía mostrando el valor anterior) | El aviso se **recalcula** al escribir en un campo numérico mientras está visible: muestra solo lo que sigue pendiente, con sus cifras actuales, y desaparece al corregir lo último. Prueba 2b: corregir la existencia inicial de 12 a 8 deja solo "precio $12.00". |
| Astra 2 (alternar la unidad borraba la parte del conflicto) | El aviso tiene **dos partes**: la del conflicto con la otra ventana (qué cambió, qué revisar; se queda hasta el siguiente Guardar) y la de valores por unidad (se recalcula). Alternar Pieza/Kilo solo cambia la segunda. Prueba 3e: "Revisa el nombre" se conserva al alternar; el precio aparece o desaparece según la unidad. |
| Sol 1 (la cifra igual con otra unidad no contaba como cambio del jefe) | En un conflicto, precio, costo y mínimo se comparan por **cifra y unidad**: es "del jefe" si cambió la cifra o la unidad en que está pensado (p. ej. confirmó $15 por kilo); la otra ventana lo cambió si cambió la cifra o la unidad del producto. Lo del jefe se conserva y se pide revisar. Prueba 3f: el jefe confirma $15 por kilo, otra ventana guarda $90 por kilo → se conservan sus $15 y el aviso pide revisar el precio. |
