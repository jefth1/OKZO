VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `core/service/RestauracionService.java:267` y `:309` — Recuperar dos veces el mismo respaldo en la misma caja puede volver a emitir folios. Cuando falta la base vigente, la serie se calcula solo con los datos del respaldo. Si una primera recuperación arrancó en `1000001`, hubo ventas y después se pierde esa base, recuperar la misma copia vuelve a arrancar en `1000001`.
   
   Por qué importa: dos tickets de la misma caja pueden compartir folio, incluso operando siempre con una sola computadora. Una devolución por folio podría encontrar otra venta.
   
   Sugerencia: reservar de forma durable la serie usada por cada tienda fuera de la base reemplazable y consultar esa reserva al recuperar. Agregar una prueba de dos recuperaciones consecutivas en la misma instalación.

2. [ALTA] `core/datos/Arranque.java:106` y `core/datos/Restauracion.java:85` — Al arrancar con una restauración pendiente, OKZO verifica la copia y aparta la base vigente antes de aplicar las protecciones de versión, acceso y bloqueo a esa base.
   
   Por qué importa: si entre la confirmación y el siguiente arranque la base vigente quedó en una versión más nueva, OKZO la sustituye antes de poder mostrar el aviso previsto. El apartado también copia la base y su WAL sin comprobar que otro programa haya dejado de usarlos.
   
   Sugerencia: verificar primero la base destino y asegurar que esté libre durante el apartado. Conservar la restauración pendiente cuando el destino esté ocupado, inaccesible o sea de una versión superior.

3. [ALTA] `core/datos/Restauracion.java:95` y `core/datos/Arranque.java:318` — La marca pendiente se borra antes de terminar de resolver el traslado anterior. Si se interrumpe el arranque después de borrar la marca y antes de apartar `traslado-en-curso`, la copia ya quedó instalada y el siguiente arranque vuelve a decidir con la marca vieja.
   
   Por qué importa: una restauración iniciada precisamente por un traslado inconsistente puede regresar a Recuperación aunque su copia ya esté instalada. En otra interrupción, entre el apartado de la base y la instalación, el reinicio también pierde la ubicación que debía anotar en el registro.
   
   Sugerencia: conservar un estado persistente con la fase y la ubicación de la base apartada. Dar por terminada la restauración después de resolver el traslado y guardar la constancia. Probar el reinicio entre esos pasos.

4. [ALTA] `core/datos/Restauracion.java:50` y `core/service/RestauracionService.java:346` — Un fallo al sincronizar la carpeta después de publicar la marca se presenta como un intento fallido, aunque la copia y la marca ya pueden existir. El botón «Volver» descarta el temporal original, que ya fue movido. [RestaurarRespaldoController.java](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/modulos/login/RestaurarRespaldoController.java:264)
   
   Por qué importa: el jefe puede volver al panel creyendo que la restauración falló y encontrar la base sustituida al reiniciar.
   
   Sugerencia: diferenciar un fallo anterior a la publicación de un resultado que requiere comprobar el estado pendiente. Restaurar la navegación normal solo cuando quede confirmado que el siguiente arranque no instalará la copia.

5. [ALTA] `core/service/RestauracionService.java:267` — La autenticación con un jefe de la copia compara BCrypt directamente y carece del bloqueo de 30 segundos tras cinco intentos fallidos. El acceso desde Configuración sí aplica el bloqueo mediante `AuthService`.
   
   Por qué importa: la regla de intentos queda sin aplicar en Recuperación y en la configuración inicial, dos pantallas que permiten autorizar qué base abrirá la tienda.
   
   Sugerencia: aplicar el bloqueo en el servicio por cuenta y copia, con un estado que sobreviva a «Elegir otro respaldo» y a volver a abrir la pantalla durante el plazo.

6. [MEDIA] `core/datos/Restauracion.java:85`, `app/PuestaEnMarcha.java:61` y `vistas/login/aviso-arranque.fxml:32` — Una copia pendiente dañada deja un aviso genérico cuya única acción es salir. El siguiente arranque encuentra la misma copia y repite el fallo.
   
   Por qué importa: el jefe no puede elegir otro respaldo ni volver a la base vigente desde OKZO, aunque esa base siga en condiciones de abrirse.
   
   Sugerencia: explicar que la copia pendiente falló la verificación y permitir apartarla, conservándola para revisión. Después, continuar con la base vigente si es utilizable o abrir Recuperación para elegir otra.

7. [MEDIA] `modulos/login/RestaurarRespaldoController.java:137`, `:211` y `:284` — Enter desde el campo de contraseña puede lanzar otra confirmación mientras la primera sigue en segundo plano. `ocupado()` deshabilita los botones y la lista, pero el campo conserva su acción y `restaurar()` solo comprueba que haya una copia preparada.
   
   Por qué importa: dos trabajos pueden actuar sobre el mismo temporal, generar respaldos previos duplicados o devolver un error de un intento mientras el otro deja la restauración pendiente.
   
   Sugerencia: admitir una sola confirmación en curso desde cualquier control, limpiar la contraseña al enviarla y mostrar «Preparando la restauración…» hasta obtener el resultado.

8. [MEDIA] `modulos/login/RestaurarRespaldoController.java:126` — La lista muestra fecha hasta el minuto y tipo. En `10g-restaurar-eleccion` aparecen cuatro cortes con exactamente el mismo texto.
   
   Por qué importa: para distinguir qué corte quiere restaurar, el jefe tiene que abrir las copias una por una. En esa misma lista, distintas copias pueden devolver la tienda a momentos diferentes.
   
   Sugerencia: mostrar también los segundos y un dato que distinga copias del mismo segundo, como el sufijo del archivo.

9. [MEDIA] `core/service/RestauracionService.java:221` y `modulos/login/RestaurarRespaldoController.java:190` — «Último movimiento» muestra la última fecha de la bitácora. Un cobro normal guarda la venta y los movimientos de inventario sin registrar el cobro en esa bitácora. [VentaService.java](/home/jefth/Proyectos/punto-de-venta/.claude/worktrees/diseno-okzo/src/main/java/com/pos/core/service/VentaService.java:306)
   
   Por qué importa: en una copia tomada con el turno abierto, la hora mostrada puede ser anterior a la última venta incluida. El jefe usa esa fecha para estimar cuánto trabajo retrocedería.
   
   Sugerencia: mostrar por separado la última venta y el último registro de bitácora, o calcular el último movimiento a partir de las operaciones que incluye la copia.

## Choques con el resto del proyecto

- La recuperación repetida en una misma caja incumple la regla de folios de G1.5. La excepción aprobada se refiere a dos computadoras que venden a la vez. `contexto/05-modulos.md:417`
- El orden de instalación pendiente contradice la protección de arranque de G1a para bases ocupadas, inaccesibles o de versión superior. `contexto/05-modulos.md:512`
- La autenticación con un jefe de la copia omite el bloqueo de intentos exigido por las reglas de seguridad. `contexto/04-ux-seguridad.md:25`

## Lo que está bien

Las tres entradas llegan al asistente. La confirmación muestra tienda, archivo, último folio y estado del turno, y advierte qué ventas, movimientos y credenciales retroceden. Desde Configuración, el servicio exige una sesión de jefe, comprueba la contraseña y rechaza la restauración con turno abierto. La copia se prepara en un temporal privado y el ajuste de folios se guarda en la misma transacción que su constancia en bitácora. `modulos/login/RestaurarRespaldoController.java:101`, `vistas/login/restaurar-respaldo.fxml:52`, `core/service/RestauracionService.java:156`, `:244` y `:325`

Revisión estática del código y las capturas. Consulté los resultados existentes de Surefire, que registran 12 pruebas de restauración, 6 de migraciones y 22 de vistas sin fallos. No ejecuté Maven ni modifiqué archivos.