VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest='RespaldoServiceTest,FranjaRespaldoTest'`: 27 + 3 pruebas, 0 fallos. Verificó que los nombres
con constancia no se reutilizan (`confirmadosEn` en la misma conexión que copia, también en `antesDeActualizar`), la
rotación, la franja como función pura y el reintento con constancia fallida. Sin desacuerdos de criterio.

1. [BAJA] Otra Caja que mostraba «Guardando…» y recibe `alTerminarTrasCorte` con la bitácora ilegible se queda igual
   (`Intento.NINGUNO`). Caso doblemente raro; sugerencia opcional: mostrar el aviso general.

Choques: ninguno.
