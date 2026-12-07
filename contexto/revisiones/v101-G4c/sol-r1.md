VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `src/main/java/com/pos/app/MainApp.java:39`, `:49`, `:73` — La prueba de arranque puede sobrescribir archivos de la tienda incluso cuando la guarda rechaza el arranque. `Files.writeString` trunca el archivo existente que se indique como salida.  
   Por qué importa: Si se selecciona por error una base o un respaldo como archivo de resultado, el mensaje `FALLA` reemplaza su contenido.  
   Sugerencia: Limitar la salida a un directorio temporal privado y crear el archivo con `CREATE_NEW`. Si la salida no es segura o no se puede escribir, informar por consola y terminar con error.

2. [ALTA] `README.md:51` — La guía recomienda borrar `.okzo` para empezar de cero y afirma que una versión anterior protege las bases más nuevas.  
   Por qué importa: Borrar esa carpeta elimina la base activa y los respaldos locales. Además, la 1.0.0 abre la ruta antigua y su migrador carece de la comprobación de versión superior (`v1.0.0:src/main/java/com/pos/app/MainApp.java:35`, `v1.0.0:src/main/java/com/pos/core/db/Migraciones.java:46`).  
   Sugerencia: Retirar la instrucción de borrar, indicar cómo conservar la carpeta completa y advertir expresamente que la 1.0.0 debe recibir una copia compatible anterior a la migración.

3. [ALTA] `README.md:46` — Volver a la 1.0.0 y reanudar las ventas puede repetir folios ya entregados.  
   Por qué importa: La copia es anterior a las ventas de la 1.0.1 y la 1.0.0 calcula el siguiente folio con `MAX(folio) + 1` sobre esa copia (`v1.0.0:src/main/java/com/pos/core/dao/VentaDAOSQLite.java:161`). Dos ventas distintas pueden quedar asociadas al mismo folio.  
   Sugerencia: Documentar el regreso como opción antes de registrar ventas con la 1.0.1. Si ya hubo ventas, indicar que se conserve la base vigente y se solicite una recuperación que preserve el historial y la numeración antes de reabrir Caja.

4. [MEDIA] `.github/workflows/lanzamiento.yml:26`, `:35`, `:74`, `:119` — Cada trabajo resuelve por separado el nombre de la versión.  
   Por qué importa: Una rama con el mismo nombre tiene prioridad sobre la etiqueta. Si la referencia cambia entre trabajos, Maven puede probar un commit y el flujo empaquetar otro. Comparar el nombre con el POM solo comprueba la versión declarada. [Resolución de referencias en `actions/checkout@v4`](https://raw.githubusercontent.com/actions/checkout/v4/src/ref-helper.ts)  
   Sugerencia: Resolver una etiqueta existente una sola vez, pasar su SHA a pruebas, empaquetado y publicación, y verificar que la etiqueta siga apuntando a ese commit al publicar.

5. [MEDIA] `.github/workflows/lanzamiento.yml:58`, `:103` — La prueba acepta el marcador de éxito sin exigir que el proceso termine con código 0.  
   Por qué importa: Linux descarta incluso el estado de `timeout`, y Windows comprueba que el proceso terminó pero omite `ExitCode`. Si el proceso escribe `OK` y después falla al salir, la publicación puede continuar. Además, `MainApp.java:44` ejecuta el arranque antes de programar la pausa de dos segundos. Si el arranque se bloquea, esa pausa no puede cerrarlo. En Linux, `timeout 120` envía `TERM` sin una segunda señal forzosa. [Manual de `timeout`](https://man7.org/linux/man-pages/man1/timeout.1.html)  
   Sugerencia: Exigir código 0 y un marcador recién creado en ambos sistemas. Añadir un plazo de terminación forzosa en Linux y documentar un límite externo para la prueba manual.

6. [BAJA] `.github/workflows/lanzamiento.yml:101` — Las comillas protegen el argumento de `Start-Process`, pero `JAVA_TOOL_OPTIONS` deja sin proteger los espacios de `user.home`.  
   Por qué importa: Con un `RUNNER_TEMP` que contenga espacios, la JVM divide la opción y aborta antes de iniciar OKZO. Confirmé el comportamiento del analizador con Temurin 25 en Linux usando una ruta de forma Windows. [Reglas de comillas de `JAVA_TOOL_OPTIONS`](https://cr.openjdk.org/~mchung/valhalla/webrevs/hidden-classes/webrev.06-svc-spec-changes/src/hotspot/share/prims/jvmti.xml.html)  
   Sugerencia: Incluir comillas literales alrededor de toda la opción `-Duser.home=…` dentro de la variable.

7. [MEDIA] `empaquetado/NOTAS.md:36` — Las instrucciones de actualización omiten confirmar el horario de alcohol.  
   Por qué importa: La migración deja el horario sin confirmar y Caja rechaza las ventas de alcohol hasta que el jefe lo guarde (`src/main/resources/db/migraciones/V10__busqueda_y_alcohol.sql:15`, `src/main/java/com/pos/core/service/ReglaAlcoholService.java:44`).  
   Sugerencia: Indicar en las notas que el jefe debe revisar y guardar el horario en **Configuración → Venta de alcohol** antes de volver a vender esos productos.

8. [BAJA] `README.md:35`, `empaquetado/NOTAS.md:44` — La guía manda pulsar «Respaldar ahora» para elegir una memoria USB.  
   Por qué importa: Ese botón guarda de inmediato en la carpeta de OKZO. El selector se abre con «Respaldar en otra carpeta…», visible en la captura y conectado en `src/main/java/com/pos/modulos/administrador/secciones/ConfiguracionSeccion.java:134`.  
   Sugerencia: Usar el nombre exacto del botón en ambas instrucciones.

## Choques con el resto del proyecto

- La reutilización de folios al volver a la 1.0.0 contradice la regla de G1 de que un folio entregado no se repite (`contexto/05-modulos.md:421`). La indicación de borrar `.okzo` también contradice la recuperación de G1, que exige confirmación y aparta la base (`contexto/05-modulos.md:841`).

## Lo que está bien

- La cadena `needs` bloquea la publicación si falla el trabajo de pruebas o cualquiera de los trabajos de empaquetado. Ambos prueban el portable de su plataforma (`.github/workflows/lanzamiento.yml:29`, `:53`, `:68`, `:94`, `:113`).
- Con una copia válida anterior a la migración, renombrar `.okzo` y copiar el respaldo como `okzo.db` sí coloca la base donde la 1.0.0 la busca. El traslado deja la base antigua con sus tablas renombradas, y la rotación solo elimina copias de corte (`README.md:44`, `src/main/java/com/pos/core/datos/Traslado.java:409`, `src/main/java/com/pos/core/service/RespaldoService.java:807`). El texto de la captura refleja esa retención.
- Revisión de solo lectura de los tres commits y del código de la etiqueta local `v1.0.0`. La ejecución se limitó a comprobar el análisis de `JAVA_TOOL_OPTIONS` con Temurin 25.