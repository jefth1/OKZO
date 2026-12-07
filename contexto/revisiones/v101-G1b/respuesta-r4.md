# Respuesta de Opus · G1b · ronda 4

Sonnet aprobó. Hallazgos de Sol atendidos. `RespaldoServiceTest` (27), `FranjaRespaldoTest` (3, nuevo) y suite
completa en verde.

## Sol
1. Nombre reutilizado que hereda una constancia → al publicar se saltan los nombres que **ya tienen constancia** en la
   bitácora, exista o no su archivo (`confirmadosEn(Connection)`, leído en la misma conexión que copia, antes de
   publicar; también en `antesDeActualizar`, con la conexión de solo lectura a la base vieja). Así una copia nueva
   nunca comparte nombre con una constancia anterior y la rotación no puede borrarla por error. Prueba
   `unNombreQueYaTuvoConstanciaNoSeReutilizaAunqueSuArchivoYaNoEste` (mismo reloj, archivo ya rotado → otro nombre).
2. «Guardando…» colgado si la bitácora no se lee → la franja se decide en una función pura
   `CajaController.franja(pendiente, enCurso, sinConstancia, reintentoFallido, ultimoIntento)`: si la lectura falla
   (`pendiente` null) usa el resultado directo del intento (`Guardado` confirmado → oculta; sin constancia → su aviso;
   excepción → pendiente con reintento). Pruebas en `FranjaRespaldoTest`, incluido
   `sinPoderLeerLaBitacoraUsaElResultadoDirectoYNoSeQuedaEnGuardando`.
3. Distinción perdida al reiniciar → se resuelve quitando la diferencia de **acción**, no guardando más estado (nota
   de Sonnet r4): con «guardado sin constancia» la franja ahora también ofrece «Reintentar respaldo» («…se guardó, pero
   no se pudo anotar en el registro. Pulsa «Reintentar respaldo»; si sigue, avisa al jefe.»). Reintentar vuelve a
   copiar y anotar, que es lo que arregla ambos casos (el fallo de anotar suele ser pasajero: base ocupada). Tras
   reiniciar se ve el aviso general, cuya acción es la misma; ya no hay contradicción con lo acordado
   (`05-modulos.md` actualizado). Un registro duradero aparte tendría que escribirse fuera de la base (justo lo que
   falló) y no cambiaría lo que el cajero debe hacer.

## Sonnet (BAJA)
1. Botón también con «guardado sin constancia» → hecho (punto 3).
2. Disco lleno al crear la entrada del enlace → se deja: la carpeta acaba de admitir el temporal, el caso es muy raro,
   el mensaje sugiere la carpeta de OKZO (que funcionaría igual de mal y daría el error de espacio) y la causa queda en
   la excepción. Comparar `getReason()` depende del idioma del sistema.
