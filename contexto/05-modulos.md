# 05 · Módulos: alcance y reglas de negocio

## Módulo 1 · Login ✅
- **Configuración inicial** (solo si no hay jefe): nombre de tienda, jefe + contraseña, cajeros opcionales. Transaccional.
- **Login:** tarjetas de usuarios → PIN (cajero, envío automático a los 4 dígitos) o contraseña (jefe).
- **Asistente de apariencia** la primera vez de cada usuario; después, botón "Apariencia".
- Paneles por rol con barra superior (tienda, sección, usuario, Apariencia, Cerrar sesión).

## Módulo 2 · Caja (trabajador)

### Decisiones técnicas (Sección A, datos y servicios)
- El ticket en curso vive en memoria (`Ticket`) y queda ligado a su turno; se guarda al **pausar** (PAUSADA)
  o al **cobrar** (COBRADA). El **folio consecutivo** se asigna únicamente al cobrar.
- **Reanudar** no borra la venta: pasa a REANUDADA con una **toma** (aleatoria) y se resuelve (cobrar, pausar o
  cancelar) en la misma transacción, comprobando la toma; F3 y Supr también la comprueban antes de auditar.
  Al entrar a Caja, `recuperarReanudadas(ticketEnPantalla)` regresa a pausadas todas las REANUDADA del turno salvo
  la del ticket en pantalla. Al salir de Caja (cerrar sesión), `pausarAlSalir(ticket)` pausa la venta en curso.
  Si a un ticket le quitaron su toma, se descarta con aviso y la venta sigue guardada.
  El último renglón de una venta reanudada no se quita: se cancela (con jefe).
- Al agregar y al cobrar se **relee el catálogo** (activo, clasificación de alcohol, precio vigente al agregar).
- Pagos en **orden**: tarjeta y transferencia no pueden pasar del saldo restante en ese momento.
  El cobro usa **una sola lectura del reloj** para validar el alcohol de toda la venta y fecharla.
  La pantalla de cobro usa `VentaService.calcularCobro` (sin escritura, acepta pagos parciales) para mostrar
  restante y cambio con las mismas reglas. Tarjeta: referencia vacía o **solo los últimos 4 dígitos**;
  transferencia: folio de hasta 30 caracteres; efectivo: sin referencia.
  Un ticket de $0.00 se cierra sin pagos. Total máximo de un ticket: $1,000,000.00.
- **Corte:** el cierre recibe el turno y el efectivo esperado que vio el cajero; si cambió, se pide confirmar
  de nuevo (`CorteDesactualizadoException`).
- Devoluciones a granel: reembolso por importe **acumulado**; un resto de $0.00 se registra igual.
- Cancelar una venta en curso no crea registro de venta: queda en la **bitácora** con el **id** del jefe
  (`bitacora.autorizo_id`).
- La autorización del jefe (`AuthService.Autorizacion`) es **de un solo uso, para una operación y un inicio de
  sesión (`Sesion.id()`, nuevo en cada login), exige sesión al emitirse y vence a los 2 minutos**; solo `AuthService` puede crearla y los servicios la consumen como último paso
  antes de escribir.
- El alta de productos guarda existencia 0; la existencia inicial entra como movimiento ENTRADA.
- Todo cambio de existencias deja un `movimientos_inventario` (VENTA, DEVOLUCION, ENTRADA, AJUSTE).
- Horario inicial de alcohol **10:00 a 22:00: provisional**, el dueño debe confirmarlo contra el reglamento.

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
- Lista de ventas del turno (F4): folio, hora, artículos, total, métodos. "Ver detalle" (Enter): productos, lo
  devuelto, cada pago y el cambio.

### Comportamiento de la pantalla (sección B)
- Cantidad y peso se aplican con el diálogo abierto: un error corregible lo deja abierto con lo capturado.
- Cobro: métodos alcanzables con Tab. El botón "Agregar pago" **solo agrega** (se deshabilita con el total
  cubierto); finaliza "Finalizar venta" o el Enter del campo de monto. Efectivo exacto con **un solo Enter**
  (monto vacío, sin pagos previos), indicado junto al campo.
- Devolución: las cantidades se validan contra lo disponible **antes** de pedir la contraseña del jefe, y el jefe ve
  productos, cantidades e importe (`DevolucionService.calcularReembolso`, sin escribir) antes de autorizar. El aviso
  al cajero nombra el folio y se borra al empezar la siguiente venta.
- La devolución guarda solo si el importe recalculado en la transacción es **el mismo que vio el jefe**
  (`devolver(folio, cantidades, importeRevisado, autorizacion)`); si cambió, no se guarda, la autorización no se
  gasta y la pantalla recarga la venta (`ReembolsoDesactualizadoException`).
- Apertura de caja: trae su propio "Cerrar sesión" (si la sesión no se puede cerrar, la apertura sigue abierta);
  con cualquier diálogo abierto la barra superior se bloquea. Si otra ventana hizo el corte, el siguiente intento
  de vender (`SinTurnoException`) ofrece la apertura ahí mismo y conserva el código escaneado.
- Escaneo: el campo se vacía solo cuando el producto quedó en el ticket (en granel, al aplicar el peso); ante un
  rechazo o si se cancela el peso, el código queda para reintentar. Si el turno se cierra durante la captura del
  peso, el diálogo se cierra y se ofrece la apertura. Si otra ventana abre el turno durante la apertura, se continúa
  en ese turno (`TurnoYaAbiertoException`).
- Devolución: ante cualquier cambio de lo disponible (al calcular o al guardar), se recarga la venta conservando lo
  capturado y se señala la línea a corregir (el foco vuelve a ella al cerrar un diálogo encima). Si un producto pedido
  (con cantidad positiva) ya se devolvió por completo en otra ventana, queda marcado y **se pide confirmar** que se
  continúa sin él antes de volver a pedir la autorización; nunca se excluye en silencio. Lo confirmado no se vuelve a
  preguntar mientras siga el mismo folio. Si de lo pedido no queda nada, se ofrece cerrar la devolución o corregir.
- Diálogos: `alCerrarPropio()` es la limpieza del propio diálogo (siempre corre); `alCerrar(...)` es de la pantalla
  que lo abre. La contraseña del jefe se borra antes de validarla y en toda salida.
- Cobro: el texto junto al monto dice qué hará Enter en ese momento (efectivo exacto, agregar a un método o finalizar).
- Todo diálogo mide lo que su contenido (máximo 92 % de la pantalla) y desplaza la vista hasta el campo enfocado.
- Al cerrar sesión, la venta en curso se pausa; si no se puede, la sesión no se cierra y se explica qué hacer.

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
