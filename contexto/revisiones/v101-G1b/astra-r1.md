VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `panel-trabajador.fxml:71` — El aviso de fallo y «Reintentar respaldo» quedan al final del panel desplazable, debajo de los ocho botones de Caja. En `7d-caja-respaldo-fallido.png`, el botón de reintento termina cerca de la coordenada vertical 648. A la altura mínima de 640 px, la barra inferior reduce aún más el espacio visible.  
   Por qué importa: El corte puede quedar sin respaldo y el cajero tendría que desplazarse para ver la acción que resuelve el fallo.  
   Sugerencia: Mostrar el aviso y su botón en una zona persistente cuando falle el respaldo, por ejemplo encima del campo de escaneo. Verificar ese estado a 1000 × 640 con letra de 20 px y densidad táctil.

2. [MEDIA] `panel-trabajador.fxml:74` — «Reintentar respaldo» tiene `focusTraversable="false"` y carece de atajo. La prueba lo activa directamente con `fire()`.  
   Por qué importa: El cajero que usa el teclado puede leer la instrucción, pero no llegar al botón con Tab para ejecutarla.  
   Sugerencia: Permitir que el botón reciba el foco con Tab mientras esté visible y comprobar que se activa con Espacio y que, al terminar, el foco vuelve al escaneo.

3. [BAJA] `CajaController.java:376` — Durante el reintento, «Guardando respaldo…» conserva la clase `mensaje-error` del fallo anterior.  
   Por qué importa: El rojo sigue indicando un error mientras la copia está en curso.  
   Sugerencia: Usar `texto-suave` durante el guardado y recuperar `mensaje-error` si el reintento falla.

## Choques con el resto del proyecto

En `7d-caja-respaldo-fallido.png`, los ocho botones de la cuadrícula muestran su tecla. «Reintentar respaldo» rompe ese patrón justo cuando Caja pide al cajero que actúe.

## Lo que está bien

En `10f-jefe-respaldos.png`, la tarjeta identifica la fecha, la hora, el tipo y el destino del último respaldo. Los botones pasan a otra línea si falta ancho y los mensajes conservan espacio para el texto completo (`ConfiguracionSeccion.java:129` y `ConfiguracionSeccion.java:158`). En `7e-caja-respaldo-reintentado.png`, el éxito retira el aviso y el botón, confirma «Respaldo guardado» y deja «Cobrar» como única acción primaria de Caja.