VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `core/datos/Restauracion.java:145`, `:189`, `:307`, `:520` y `:551` — La marca guarda la ruta como texto sin codificar. Al leerla, `strip()` elimina los espacios finales del destino y `readAllLines()` corta los nombres que contienen saltos de línea. La ruta recuperada puede diferir de la que autorizó el jefe.

   Por qué importa: con una ruta personalizada válida en Linux, OKZO puede rechazar un respaldo confirmado para su propia base. Si dos destinos se distinguen por un espacio final, la comparación puede aceptar la marca en la otra base.

   Sugerencia: guardar el destino con una codificación reversible, compararlo sin recortes y agregar pruebas con rutas válidas que contengan espacios finales o saltos de línea.

## Choques con el resto del proyecto

La lectura de la marca no conserva la identidad exacta del destino que exige `contexto/05-modulos.md:649`.

## Lo que está bien

- La comprobación de la carpeta privada se ejecuta antes de preparar, publicar y limpiar. La prueba verifica que se rechaza un enlace simbólico existente y se conservan los archivos ajenos. `core/datos/Restauracion.java:115`, `:127`, `:178`, `:286`; `RestauracionServiceTest.java:596`.
- En Linux se sincronizan la carpeta apartada y su padre antes de publicar la fase `instalando`. Si falla alguna sincronización, la excepción detiene el flujo antes del reemplazo. `core/datos/Restauracion.java:396`, `:481`, `:495`; `core/datos/CarpetaDatos.java:150`.
- La prueba con dos `okzo.db` en directorios distintos cubre el rechazo de una marca copiada entre rutas ordinarias. La revisión fue estática. El informe existente de Surefire registra 28 pruebas sin fallos, errores ni omisiones. `RestauracionServiceTest.java:574`; `target/surefire-reports/com.pos.core.service.RestauracionServiceTest.txt:4`.