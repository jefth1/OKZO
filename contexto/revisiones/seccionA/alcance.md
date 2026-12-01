## Alcance de la sección "seccionA" (Caja: datos y servicios, sin pantallas)
Revisa la capa de datos y servicios del Módulo 2 contra `contexto/05-modulos.md` (Módulo 2, incluida la parte
"Decisiones técnicas") y `contexto/04-ux-seguridad.md`. Todavía **no hay pantallas** (llegan en la sección B):
revisa que los servicios permitan construir la UX descrita sin callejones sin salida.

Archivos nuevos o cambiados:
- `src/main/resources/db/migraciones/V3__caja.sql` y `Migraciones.java`
- Modelo: `core/model/Unidad.java`, `Producto.java`, `Caja.java`, `Evento.java`
- DAO: `ProductoDAO*`, `TurnoDAO*`, `VentaDAO*`, `DevolucionDAO*`, `ReglaAlcoholDAO*`
- Servicios: `Ticket`, `VentaService`, `TurnoService`, `DevolucionService`, `CatalogoService`,
  `ReglaAlcoholService`, `Autorizacion`, cambios en `AuthService.autorizarJefe` y `Permisos`
- `app/Contenedor.java`, `core/util/Fechas.java`
- Pruebas: `src/test/java/com/pos/CajaPrueba.java`, `RelojManual.java`, `VentaServiceTest`, `TurnoYDevolucionTest`

Puntos a vigilar en especial: integridad del dinero (centavos, cambio, pagos combinados, reembolsos a granel),
existencias y movimientos, folio consecutivo, transacciones, regla de alcohol (al agregar y al cobrar),
autorización del jefe de un solo uso, roles en el servicio, corte de caja (esperado contra contado).
