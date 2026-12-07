# Respuesta de Opus · G1c · ronda 7 (verificación)

Sonnet aprobó la ronda 7. Sol aceptó la corrección de producción y objetó solo la prueba. La suite completa pasa;
`RestauracionServiceTest` tiene 30 pruebas, sin ninguna omitida en Linux.

## Sol
1. **La prueba fallaba en Windows y no ejercía el recorte.** Se reemplazó por dos pruebas que usan el auxiliar
   `noSeInstalaEnLaVecina(propio, vecino)`:
   - `unNombreQueTerminaEnEspacioNoSeConfundeConElVecinoSinEspacio`: la base `okzo.db ` y su vecina `okzo.db`, en la
     misma carpeta. La ruta completa termina en espacio, justo lo que `strip()` recortaba.
   - `unNombreConSaltoDeLineaNoSeConfundeConElVecinoCortado`: la base `okzo.db\nx` y su vecina `okzo.db`.
     `readAllLines()` cortaba en el salto y dejaba exactamente la ruta de la vecina.
   - En los dos casos, la restauración confirmada para la propia base se copia a la carpeta privada de la vecina. Ahí
     termina `FALLIDA` y la vecina no cambia; en la propia base sí se instala.
   - Con la marca anterior en texto plano, ambas pruebas fallarían, porque el destino leído sería igual al de la
     vecina.
   - Cada prueba crea su ruta dentro del `try`. Si el sistema no la admite (`InvalidPathException` o `IOException`,
     como pasa en Windows), se omite con `Assumptions.abort`.
