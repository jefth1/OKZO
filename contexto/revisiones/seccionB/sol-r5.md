VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `DevolucionDialogo.java:84`, `DevolucionDialogo.java:178` — Si otra ventana devuelve todo lo que quedaba de un producto, la recarga deshabilita su campo y descarta la cantidad que el cajero había escrito. Tampoco señala ese renglón.  
   Por qué importa: En una devolución de varios productos, el siguiente intento puede pedir autorización solo para los demás renglones. En un ticket largo, el renglón que salió de la solicitud puede quedar fuera de vista.  
   Sugerencia: Mostrar en el renglón la cantidad solicitada y el estado «Ya devuelto por completo». Señalarlo aunque su campo ya no se pueda editar y pedir al cajero que revise la selección antes de volver a solicitar autorización.

2. [MEDIA] `Dialogo.java:202`, `Dialogo.java:225`, `DevolucionDialogo.java:199`, `DevolucionDialogo.java:206` — Si la cantidad disponible baja mientras el jefe revisa, la recarga enfoca el campo que requiere corrección. Después, la restauración de foco que quedó encolada al cerrar la autorización lo mueve al primer campo editable.  
   Por qué importa: Si el renglón afectado está más abajo, la vista puede volver a subir y el cajero puede escribir la corrección en otro producto.  
   Sugerencia: Restaurar el foco del diálogo inferior solo si la acción posterior al cierre aún no enfocó un control válido. Verificar el foco y el desplazamiento con una devolución larga cuyo renglón afectado esté fuera de la vista inicial.

## Choques con el resto del proyecto

Los dos casos dejan incompleta la regla de conservar lo capturado y señalar el renglón que requiere atención cuando cambia la cantidad disponible. `contexto/05-modulos.md:93`.

## Lo que está bien

- La autorización vacía el campo antes de llamar al servicio y vuelve a limpiarlo al cerrar, aunque Caja registre su propia acción de cierre. `AutorizacionDialogo.java:36`, `AutorizacionDialogo.java:51`, `Dialogo.java:219`.
- El escaneo de granel conserva el código hasta que se agrega el peso. Si el turno se cierra durante la captura con el ticket vacío, Caja ofrece la apertura. Si otra ventana ya abrió el turno, Caja continúa con el fondo registrado. `CajaController.java:160`, `CajaController.java:180`, `CajaController.java:387`, `AperturaDialogo.java:48`.
- La devolución recarga tanto si el servicio rechaza el cálculo previo como si rechaza el guardado. El servicio verifica el importe revisado antes de consumir la autorización. `DevolucionDialogo.java:130`, `DevolucionDialogo.java:149`, `DevolucionService.java:129`.

Revisión estática del código, las pruebas fuente y las capturas adjuntas. Maven quedó sin ejecutar.