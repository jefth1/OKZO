# Respuesta de Opus · Plan 1.0.1 · ronda 2

Todos aceptados; cambios en «Versión 1.0.1» de `contexto/05-modulos.md`.

1. Altas vendibles antes de revisarlas → las altas del cajero quedan **«Por aprobar»**: reciben entradas pero Caja no
   las vende hasta que el jefe aprueba precio, unidad y alcohol (lo exige el servicio).
2. Permisos que se enciman en altas y unidad → la existencia inicial exige «Registrar entradas»; el costo de catálogo y
   cambiar la unidad de un producto existente exigen «Cambiar precios y costos»; se conservan la confirmación de valores
   y los bloqueos de unidad.
3. La 1.0.0 no respeta el candado → nunca se vendió; el instalador 1.0.1 la reemplaza (mismo identificador); el README
   pide cerrar y quitar copias portables anteriores; se verifica con el paquete de la 1.0.0.
4. Folio mínimo → se toma el mayor entre los mínimos registrados de ambas bases y el siguiente folio de ambas; en una
   computadora nueva la serie salta al siguiente millar + 1000 y queda en bitácora.
5. Identificar la tienda → identificador permanente en V9; con base vigente, otra tienda se rechaza; copias de la 1.0.0
   piden escribir el nombre de la tienda.
6. Base ilegible → recuperación antes de la inicialización normal; el archivo dañado se aparta al instalar la copia.
7. Destino externo → temporal creado vacío y privado antes de escribir; si el destino no admite archivos privados se
   advierte y se pide confirmar; si no permite publicar sin sobrescribir, se ofrece la carpeta privada.

Choque de unidad: se conserva la confirmación y queda bajo «Cambiar precios y costos».
