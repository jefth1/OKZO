# 05 · Módulos: alcance y reglas de negocio

## Módulo 1 · Login ✅
- **Configuración inicial** (solo si no hay jefe): nombre de tienda, jefe + contraseña, cajeros opcionales. Transaccional.
- **Login:** tarjetas de usuarios → PIN (cajero, envío automático a los 4 dígitos) o contraseña (jefe).
- **Asistente de apariencia** la primera vez de cada usuario; después, botón "Apariencia".
- Paneles por rol con barra superior (tienda, sección, usuario, Apariencia, Cerrar sesión).

## Módulo 2 · Caja (trabajador)

### Turno de caja
- No se vende sin turno abierto. Al entrar a Caja sin turno: diálogo de **apertura** con fondo inicial en efectivo.
- Un solo turno abierto a la vez en la caja. Se registra quién lo abrió y a qué hora.
- **Corte de caja:** muestra ventas por método, devoluciones en efectivo y el **efectivo esperado**
  (fondo + efectivo cobrado − cambio entregado − devoluciones en efectivo). El cajero captura el **efectivo contado**;
  se guarda la diferencia (sobrante/faltante) y se cierra el turno. Diferencias van a la bitácora.

### Venta
- Campo de escaneo siempre listo. Código existente → agrega 1 pieza (o pide peso si es granel).
  Mismo producto por pieza otra vez → suma 1 a esa línea.
- **Granel (kg):** diálogo de peso con 3 decimales (`0.350`); importe = precio por kg × peso, redondeado al centavo.
- Precio unitario se **congela** al agregar la línea.
- F3 cambia cantidad (pieza, entero ≥ 1) o peso (kg) de la línea seleccionada. Supr quita la línea (va a bitácora).
- **Alcohol:** si el producto es alcohol y estamos fuera del horario o en ley seca → no se agrega y se explica por qué.
- Stock insuficiente **no bloquea** la venta (inventarios de tienda no son exactos); el stock puede quedar negativo y aparece en alertas.
- **Pausar (F6):** guarda la venta en curso con una nota opcional ("Señora del 5"). Varias pausadas a la vez.
  **Reanudar (F7):** lista de pausadas; si hay una venta en curso con líneas, se pausa primero.
  Las ventas pausadas se guardan en la BD (sobreviven a cerrar la app) y pertenecen al turno.
- **Cancelar (F8)** la venta en curso con líneas: confirmación + contraseña del jefe; queda en bitácora.

### Cobro (F12)
- Total a cobrar, pagos agregados y restante. Métodos: **Efectivo, Tarjeta, Transferencia**, combinables.
- Tarjeta y transferencia no pueden exceder el restante; referencia opcional (últimos 4 dígitos / folio).
- Efectivo puede exceder → **cambio**. Enter con el campo vacío = efectivo exacto.
- Al finalizar (transacción): venta COBRADA con folio consecutivo, detalle, pagos, descuento de stock,
  movimiento de inventario. Se valida otra vez la regla de alcohol.
- "Imprimir ticket" visible pero deshabilitado hasta conectar impresora (`ServicioImpresion`).

### Devolución (F9)
- Buscar venta por folio. Elegir líneas y cantidades (≤ vendido − ya devuelto).
- Requiere contraseña del jefe. Reintegra stock, reembolso en efectivo del turno actual, bitácora.

### Ventas del día
- Lista de ventas del turno: folio, hora, artículos, total, métodos. Ver detalle.

## Módulo 3 · Jefe (administrador)
Navegación configurable (menú lateral / pestañas / tarjetas). Secciones:
- **Inicio:** ventas de hoy (total, tickets, promedio), ventas de la semana, stock por acabarse.
- **Productos:** alta/edición/desactivación. Campos: código de barras (único, opcional), nombre, categoría,
  unidad (pieza/kg), precio de venta, costo, stock, stock mínimo, es alcohol, proveedor, activo.
  Cambios de precio a bitácora.
- **Categorías:** alta/edición.
- **Inventario:** entradas (compra a proveedor con costo), ajustes (merma/conteo) con motivo; historial de movimientos.
- **Proveedores** y **Clientes:** directorio (nombre, teléfono, notas).
- **Usuarios:** alta de cajeros y jefes, desactivar, cambiar PIN/contraseña. No se puede desactivar al último jefe
  (validarlo dentro de la transacción). Pendientes heredados del Módulo 1: probar que un usuario desactivado entre
  la lectura y el login recibe "no está disponible" (`AuthService` → `NO_DISPONIBLE`).
- **Reportes:** por día, semana, mes y rango; por trabajador; por método de pago; más vendidos; ganancia estimada.
- **Cortes de caja:** historial con diferencias.
- **Configuración:** nombre de la tienda, horario permitido de alcohol, fechas de ley seca, (impresora: futuro).
- **Exportar a Excel:** productos, inventario, ventas y reportes.
