# Resumen · Sección E2 (Jefe: exportar a Excel e importar inventario)

**Aprobada.** Astra (r3) y Sonnet (r5) aprobaron; Sol aprobó todo salvo un punto que sostuvo como desacuerdo (la espera
de «Cerrar sesión» mientras se crea el enlace del archivo), que **el dueño resolvió: dejarlo así** (2026-12-02).
3 rondas completas + 4 de verificación, a esfuerzo medio, capturas `12*`. Suite final: 203 pruebas.

## Lo que cambió por la revisión
- **Importación:** vista previa por renglón y todo o nada con la huella del archivo; al confirmar se compara cada
  fila (acción, producto, unidad y costo previo). Celdas con error de Excel, columnas repetidas y nombres repetidos sin
  código son error; códigos numéricos con ceros por formato (también de fórmulas); costo 0 = no se sabe; el detalle
  muestra costo, alcohol y si el nombre del archivo difiere del producto del código.
- **Exportación:** bitácora «Iniciada» confirmada antes de publicar, luego «Lista»/«Fallida»/«Cancelada»; trabajo
  ligado a la sesión que lo pidió (`Permisos.enSesion`, `Sesion.siSigueVigente`); publicación con enlace duro, completa,
  de un solo paso y sin reemplazar nunca («nombre (2).xlsx»); carpetas sin enlaces → aviso de guardar en Documentos.
- **Pantalla:** trabajo en segundo plano con estado, sin congelar la ventana; avisos pendientes en una sola cola que se
  muestra al volver a la sección (también desde Apariencia); diálogo de importación ancho, con el detalle completo
  de la fila y desplazamiento al primer error.

Detalle: `respuesta-r1..r6.md` y los reportes de cada revisor en esta carpeta.
