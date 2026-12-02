# Respuesta de Opus · Sección D · ronda 5 (verificación de Sol)

1. **[ALTA] Una copia vieja de la app (antes de V7) cambiaba el motivo sin renovar la revisión** → V7 crea dos
   disparadores (`AFTER INSERT` y `AFTER UPDATE OF motivo`) que renuevan la revisión en la base, escriba quien escriba;
   además `quitarLeySeca` compara revisión **y** motivo. `Migraciones` ahora junta los pedazos de un
   `CREATE TRIGGER … END;`. Prueba: un `UPDATE` directo del motivo (como una copia vieja) cambia la revisión y la
   confirmación anterior se rechaza. Suite: 174 pruebas, pasan.
