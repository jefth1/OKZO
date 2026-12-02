VEREDICTO: APROBADO

Verificación de 2a2f022: 174 pruebas, sin fallos. Notas BAJA: (1) cierre del disparador con `endsWith("END;")` → ahora
regex `\bEND\s*;$` y error si queda uno sin cerrar; (2) si la selección de Cortes no cambia tras recargar, el detalle
no se recargaba → ahora se llama explícitamente; (3) `printStackTrace` en Inicio → se deja (mismo criterio que
`intentar`). Choques: ninguno.
