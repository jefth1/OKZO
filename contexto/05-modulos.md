# 05 · Módulos: alcance y reglas de negocio

## Módulo 1 · Login ✅
- **Configuración inicial** (solo si no hay jefe): nombre de tienda, jefe + contraseña, cajeros opcionales. Transaccional.
- **Login:** tarjetas de usuarios → PIN (cajero, envío automático a los 4 dígitos) o contraseña (jefe).
- **Asistente de apariencia** la primera vez de cada usuario; después, en el menú con su nombre.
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
- **Granel (kg):** peso con 3 decimales (`0.350`), que desde la 1.2.3 se teclea en su renglón; importe = precio por kg × peso, redondeado al centavo.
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
- Efectivo puede exceder → **cambio**. Enter sin tocar «Pagó Con» = exacto. Con un pago ya puesto, el resto se escribe o se
  elige cómo se paga: un Enter de más no lo da por recibido (1.2.5).
- Al finalizar (transacción): venta COBRADA con folio consecutivo, detalle, pagos, descuento de stock,
  movimiento de inventario. Se valida otra vez la regla de alcohol.
- El ticket sale después de guardar la venta; si la impresora falla, la venta queda igual (1.2.0).

### Devolución (F9)
- Buscar venta por folio. Elegir líneas y cantidades (≤ vendido − ya devuelto).
- Requiere contraseña del jefe. Reintegra stock, reembolso en efectivo del turno actual, bitácora.

### Ventas del día
- Lista de ventas del turno (F4): folio, hora, artículos, total, métodos. "Ver detalle" (Enter): productos, lo
  devuelto, cada pago y el cambio.

### Comportamiento de la pantalla (sección B)
- Un error corregible en la cantidad o el peso se dice y se sigue pidiendo (desde la 1.2.3, en su renglón y sin diálogo).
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
- **Categorías:** alta/edición. (Desde la 1.2.4, Categorías e Inventario están dentro de Productos.)
- **Inventario:** entradas (compra a proveedor con costo), ajustes (merma/conteo) con motivo; historial de movimientos.
- **Clientes:** directorio (nombre, teléfono, notas), a quién se le fía, su límite y lo que debe (1.2.0). **Proveedores:** además, días de visita y compras (1.1.0).
- **Usuarios:** alta de cajeros y jefes, desactivar, cambiar PIN/contraseña. No se puede desactivar al último jefe
  (validarlo dentro de la transacción). Pendientes heredados del Módulo 1: probar que un usuario desactivado entre
  la lectura y el login recibe "no está disponible" (`AuthService` → `NO_DISPONIBLE`).
- **Reportes:** por día, semana, mes y rango; por trabajador; por método de pago; más vendidos; ganancia antes de gastos.
- **Cortes de caja:** historial con diferencias.
- **Configuración:** nombre de la tienda, horario permitido de alcohol, fechas de ley seca, (impresora: futuro).
- **Exportar a Excel:** productos, inventario, ventas y reportes.

### Decisiones técnicas (Sección C: productos, categorías e inventario)
- **Servicios del jefe:** `CategoriaService`, `ProductoService`, `InventarioService`. Todos exigen al jefe
  (`Permisos.exigirJefe`) dentro de la transacción de cada escritura; las lecturas también lo exigen.
- **La existencia nunca se edita en el producto.** La inicial entra como movimiento ENTRADA ("Alta del producto",
  con el costo si lo hay); después solo cambia con entradas, ajustes, ventas y devoluciones.
- **Código de barras** opcional, único en todo el catálogo (también contra desactivados: el mensaje sugiere
  reactivar). Letras, números, guion y punto; hasta 32. En el formulario, el Enter del lector en "Código" pasa
  al nombre (no guarda a medias). En un número de seis cifras o más, los ceros de la izquierda no cuentan (1.2.4).
- **Unidad** (pieza/kilo) fija después del primer movimiento de inventario **o si está en una venta pausada o
  reanudada**: las cantidades guardadas se leerían en otra unidad. El formulario lo avisa. Además Caja comprueba
  la unidad vigente al agregar, al subir una cantidad y al cobrar (si cambió: "quítalo y vuelve a agregarlo").
- **Edición concurrente:** `editar(id, original, datos)` compara los datos con los que se abrió el formulario contra
  lo guardado; si otra ventana cambió algo, no se guarda (`ProductoDesactualizadoException` dice qué cambió y trae
  la versión que comparó). El formulario recarga categorías y proveedores, se pone al día con ESA versión en los
  campos que el jefe no tocó (comparando por valor), conserva los que sí capturó y pide revisar los que cambiaron en
  ambas ventanas.
- **Unidad de cada valor:** el formulario recuerda en qué unidad está pensado el precio, el costo y el mínimo (la del
  producto al abrir, la elegida cuando el jefe lo escribe, la de la otra ventana si se adopta, la confirmada). Regla
  única: al guardar, **todo valor pensado en otra unidad que la que se va a guardar se marca y se confirma
  explícitamente** en esa unidad (primer Guardar lo muestra; el segundo confirma). Cambiar Pieza/Kilo invalida la
  confirmación y actualiza el aviso al momento. Vale también sin conflictos (cambiar a kilo sin reescribir el precio)
  y en el alta (existencia inicial). En un conflicto, un valor es "del jefe" si cambió su cifra **o** la unidad en que
  está pensado, y la otra ventana lo cambió si cambió su cifra o la unidad del producto. El aviso tiene dos partes:
  el conflicto (se queda hasta el siguiente Guardar) y los valores por unidad (se recalcula con cada cambio).
  Los rótulos dicen la unidad ("Precio de venta por kilo").
- **Precio** mayor a $0.00 y hasta $100,000.00; costo de $0.00 a $100,000.00; cantidades hasta 999,999 unidades;
  piezas completas. El formulario muestra la ganancia por unidad y avisa si se vende bajo el costo.
- **Bitácora:** ALTA_PRODUCTO, CAMBIO_PRECIO y CAMBIO_COSTO (anterior → nuevo; también el costo que cambia una
  entrada), PRODUCTO_DESACTIVADO/REACTIVADO, AJUSTE_INVENTARIO (cantidad, motivo y existencia antes → después).
- **Búsqueda** del jefe y de Caja (F2) sin distinguir mayúsculas **ni acentos** ("cafe" encuentra "Café"): se
  filtra en Java (`core/util/Textos`), porque el LIKE de SQLite solo cubre ASCII.
- **Por resurtir** = existencia negativa **o** en su mínimo o por debajo (`Producto.requiereResurtir`, misma regla
  en el SQL). Lo negativo va primero en Inicio y se marca "Negativo"; lo demás, "Bajo".
- **Desactivar** un producto lo quita de Caja (código y búsqueda) y conserva su historial. Una **categoría**
  desactivada ya no se ofrece al dar de alta; los productos que la tienen la conservan. Sus nombres no se repiten
  sin distinguir mayúsculas, **también con acentos** (se compara en Java: el NOCASE de SQLite solo cubre ASCII;
  los usuarios y proveedores tienen el mismo caso pendiente para la sección D).
- **Entrada:** cantidad > 0, costo por unidad opcional (**0 o vacío = no se sabe**; si viene, pasa a ser el costo
  del producto: último costo), proveedor activo opcional y nota (≤ 120). Costo y proveedor empiezan vacíos (son de
  ESA compra); los del catálogo se adoptan con un botón. No se registra mercancía de un producto desactivado. La
  pantalla manda la unidad con que se capturó: si cambió, no se guarda (`InventarioDesactualizadoException`).
- **Ajuste:** MERMA (cuánto se perdió; si deja la existencia en negativo, el diálogo pide un segundo Enter) o
  CONTEO físico (cuánto hay). El diálogo lee al abrir una `Referencia` (existencia y último movimiento). El conteo
  la manda: si hubo **cualquier** movimiento desde entonces (aunque el saldo sea igual), no se guarda y se avisa;
  guardar otra vez confirma con la referencia nueva. Una merma que dejaría negativo se revisa también si la
  existencia cambió desde que se confirmó. Si el conteo coincide, no hay nada que ajustar. Si cambia la unidad
  mientras el diálogo está abierto, se vacía lo capturado (cantidad y costo) para recapturarlo.
- **Historial** por páginas de 200 con cursor (fecha, id): "Cargar anteriores" sigue donde terminó.
- **Migración V4:** `movimientos_inventario` guarda `costo_unitario_centavos` y `proveedor_id` (entradas).
- **Proveedores:** en esta sección solo se leen (para elegirlos); su directorio llega en la sección D.

### Pantalla del jefe (Sección C)
- Navegación según su apariencia: **menú lateral**, **pestañas** o **tarjetas** en Inicio (con "← Inicio" en
  cada sección). Las secciones aún no construidas dicen qué harán y en qué etapa llegan.
- Inicio: saludo y **stock por acabarse** (lo más urgente primero, hasta 8; el resto en Productos).
- Productos: búsqueda (Enter/↓ pasan a la lista), filtro por categoría, stock bajo y desactivados;
  **Ctrl+N** nuevo, **Enter/doble clic** editar, desactivar con confirmación.
- Categorías (desde la 1.2.4, «Editar categorías…» en Productos): Ctrl+N nueva, Enter renombrar, desactivar con
  confirmación (dice cuántos productos la conservan).
- Inventario (desde la 1.2.4, en Productos): **Ctrl+E** entrada, **Ctrl+J** ajuste, **Ctrl+M** historial del producto
  elegido o de todos (fecha, tipo, cantidad con signo, detalle, costo, quién).
- Tablas con anchos mínimos en em: si no caben (letra grande, monitor chico) la tabla se desplaza a lo ancho
  en vez de cortar cifras; alto mínimo de 11em y la sección se desplaza si no cabe (nunca una lista de un renglón).
- Tras guardar, el aviso se muestra **después** de recargar la lista; el renglón queda elegido y a la vista, y al
  cerrar un diálogo el foco vuelve a la lista (para seguir con el teclado).

### Decisiones técnicas (Sección D: usuarios, proveedores, clientes y configuración)
- **Usuarios** (`UsuarioService`): el jefe da de alta cajeros (PIN de 4) y jefes (contraseña ≥ 8), cambia el PIN de
  un cajero o la contraseña de un jefe (limpia intentos fallidos y bloqueo) y desactiva o reactiva. **No se puede
  desactivar uno mismo ni al último jefe activo** (se cuenta dentro de la transacción). Un desactivado no aparece en
  el login ("Este usuario no está disponible") y, si tenía sesión, su siguiente operación se rechaza (los permisos
  se releen). Nombres únicos sin distinguir mayúsculas ni acentos en mayúscula (comparación en Java). Bitácora:
  CAMBIO_SECRETO, USUARIO_DESACTIVADO/REACTIVADO. Los campos de PIN y contraseña se borran al cerrar el diálogo.
- **Directorio** (`DirectorioService`, un solo DAO para `proveedores` y `clientes`): nombre único (≤ 60), teléfono
  con números, espacios, guion, + y paréntesis (≤ 20), notas (≤ 200); activar/desactivar. Un proveedor desactivado
  ya no se ofrece en productos ni entradas. Migración **V5**: tabla `clientes` (base para el fiado si se decide).
- **Tienda** (`TiendaService`): nombre (≤ 40); horario de alcohol (inicio ≠ fin; si el fin es antes, cruza la
  medianoche); días de ley seca (hoy o futuros, motivo ≤ 80; agregar y quitar). Todo a la bitácora como
  CAMBIO_CONFIGURACION; Caja lo aplica al instante (lee la misma regla).
- **Versión de sesión** (V5 agrega `usuarios.version_sesion`): desactivar, reactivar o cambiar el PIN o la contraseña
  (1.0.1) sube la versión; el login la
  guarda en `Sesion` (leída en la **misma transacción** que verifica la credencial: `AuthService.entrar` → `Acceso`)
  y `Permisos` la compara en cada operación. El login relee al usuario dentro de esa transacción (hash, bloqueo y
  estado), así un PIN recién cambiado no deja entrar con el anterior. Pedir la autorización del jefe (cancelar, devolver…)
  también exige que la sesión de quien la pide siga activa y vigente, antes de contar intentos: una sesión revocada
  no puede bloquear a los jefes. Una sesión abierta antes de una baja **no revive**
  al reactivar: hay que volver a entrar ("Tu sesión ya no es válida… Vuelve a iniciar sesión").
- **Baja con venta en pantalla**: «Cerrar sesión» en Caja pausa la venta aunque la cuenta ya esté desactivada
  (`Permisos.usuarioParaSalir`, solo para pausar al salir). La venta queda en pausa para el siguiente cajero y Caja
  nunca se queda sin salida. Cobrar, cancelar o pausar a mano siguen exigiendo usuario activo.
- **Ediciones concurrentes** (mismo criterio que la sección C): editar un proveedor o cliente compara el registro
  como se abrió con el vigente (`ContactoDesactualizadoException`); guardar el horario de alcohol compara el horario
  que había en pantalla (`HorarioDesactualizadoException`). Si otro jefe cambió algo, no se pisa: se avisa qué cambió,
  lo no tocado toma el valor nuevo y lo capturado se conserva para revisarlo (en el horario, límite por límite:
  «desde» y «hasta»). Quitar un día de ley seca compara el día confirmado (fecha y motivo) con el vigente: si otro
  jefe lo cambió o lo volvió a registrar (V7: `dias_ley_seca.revision`, nueva en cada alta o edición), no se quita;
  la lista se recarga y el aviso solo dice que está al día si la recarga salió bien. La revisión la renuevan
  disparadores de la base (V8) en cada alta o edición (también si escribe una copia vieja de la app) y además se compara
  el motivo. `Migraciones` junta los pedazos de un `CREATE TRIGGER … END;` al separar por ';' (cada disparador termina
  en "END;" y sin CASE en el cuerpo; uno sin cerrar es error). **Regla:** una migración ya publicada no se edita;
  todo cambio de esquema va en una nueva (V8 usa `CREATE TRIGGER IF NOT EXISTS` porque una V7 intermedia ya los
  creaba).
- **Configuración en pantalla**: cada tarjeta (Tienda, Venta de alcohol, Días de ley seca) muestra sus errores y
  confirmaciones junto a sus controles. Las fechas se leen estrictas (`dd/MM/uuuu`, `ResolverStyle.STRICT`): "30/02"
  se rechaza y la captura se conserva aunque el DatePicker la haya vaciado al perder el foco. Renombrar la tienda
  actualiza la barra superior al instante. Al crear un usuario queda elegido en la lista. Las horas se escriben
  H, HH, H:mm o HH:mm (sin segundos) y el servicio compara inicio y fin en minutos. Al volver a la sección se
  limpian los avisos anteriores; un fallo técnico al guardar el horario se explica en su tarjeta.
- Cambiar el PIN o la contraseña de un usuario desactivado está permitido a propósito (también en pantalla): el
  jefe puede dejarlo listo antes de reactivarlo y la credencial anterior no vuelve a servir.


### Decisiones técnicas (Sección E1: inicio, reportes y cortes)
- La sección E se revisa en dos partes: **E1** (Inicio con ventas, Reportes, Cortes de caja) y **E2** (exportar a
  Excel con Apache POI), para que cada revisión sea más chica.
- **Fechas de los reportes:** una venta cuenta el día que se **cobró**; una devolución, el día que se **hizo**. El neto
  de un día es lo que realmente entró y salió. Rangos por texto `yyyy-MM-dd HH:mm:ss` (hora local), del primer día a
  la medianoche siguiente al último (excluida). Semana = lunes a hoy; mes = día 1 a hoy; rango de hasta tres años.
- **Ganancia antes de gastos** («estimada» hasta la 1.2.3; la que ya descuenta los gastos está en Dinero): V6 agrega `venta_lineas.costo_unitario_centavos`, congelado **al cobrar** (si el costo sube
  después, las ventas viejas no cambian). Ventas anteriores a V6 usan el costo actual. El costo de una línea se
  redondea igual que su importe (`Unidad.importe`); el de una devolución, sobre lo **acumulado** de su línea (como el
  reembolso de Caja): devolver todo revierte exactamente el costo. La ganancia total suma todos los productos, también
  los que quedaron en cero de cantidad e importe pero no de costo (y esos se muestran). Un producto vendido con costo 0
  se marca "Sin costo" (ningún movimiento del periodo, venta o devolución, tenía costo) o "$X (parcial)" (a alguno le
  faltaba); registrar el costo aplica a cobros siguientes.
  Promedios con enteros (`Reportes.promedio`, mitad hacia arriba). El servicio valida todo `Periodo` que recibe.
- **Por forma de pago:** efectivo = entregado − cambio; tarjeta y transferencia siempre visibles; las devoluciones
  (en efectivo) en su propio renglón negativo. La suma da el neto.
- **Más vendidos:** por producto **y unidad** (si cambió de pieza a kg no se suman piezas con kilos), vendido menos
  devuelto en el periodo, del mayor importe al menor; nombre actual del producto.
- `ReporteService` solo lee, exige jefe y lee cada reporte en una **transacción de lectura**
  (`ConexionBD.enLectura`, DEFERRED): una foto coherente sin tomar el candado de escritura. La base usa el diario
  **WAL**, así un reporte no frena un cobro de Caja (y viceversa). `TurnoService.detalle` también lee así.
  Con WAL junto a la base viven `-wal` y `-shm`: un respaldo futuro debe usar `VACUUM INTO` (o un checkpoint), no
  copiar solo el `.db`.
  `TurnoService.detalle(turnoId)` da el desglose de cualquier corte al jefe.
- **Pantallas:** `SelectorPeriodo` (Hoy / Esta semana / Este mes / Rango con `CampoFecha` estricto; errores junto a
  las fechas; una línea dice qué días se ven). Reportes: seis cifras clave, una nota de cómo se calculan, aviso de
  productos sin costo, y cuatro listas (por día, trabajador, forma de pago, más vendidos) con botones del mismo
  estilo que el periodo (una lista a la vista, a todo lo ancho). Cortes: historial (turno, cajero, ventas, vendido,
  esperado, contado y diferencia **en palabras**: "Faltante $5.00"; el color solo refuerza) con el total de
  faltantes y sobrantes, y el desglose del corte elegido. Inicio: vendido hoy, la semana y la semana día por día.
  Un turno cuenta el día que **se abrió** (la descripción dice "Viendo turnos abiertos…"). El detalle trae el turno
  vigente junto con sus cifras (`TurnoService.detalle` → `DetalleCorte`): si Caja lo cerró, la lista se recarga.
  Si una carga falla, no quedan cifras del periodo anterior: Reportes y Cortes se vacían, e Inicio pone "—" y
  avisa junto a sus indicadores; el stock avisa en su propia tarjeta. Una lista vacía por error dice que falló y
  cómo reintentar (nunca "no hubo ventas"). El detalle de un corte cambia de título al elegir la fila, avisa dentro
  de la tarjeta si falla, alinea los importes a la derecha y recarga la lista si el turno cambió de estado o de
  ventas. Enter en el último día del rango lo aplica. Los indicadores toman el ancho de su cifra.
- `CampoFecha` (comun) reúne la lectura estricta de fechas y la conservación de una captura inválida; la usan
  Configuración y Reportes/Cortes.

### Decisiones técnicas (Sección E2: Excel — exportar e importar inventario)
- **Apache POI 5.3.0** (`poi-ooxml`), solo `.xlsx`. `LibroExcel` (util) escribe hojas con encabezado fijo y filtro;
  dinero como número con formato de pesos, cantidades con sus decimales (pieza 0, kg 3) y fechas como fechas de
  Excel. **Los textos siempre se escriben como texto**: un nombre que empiece con "=" nunca se vuelve fórmula.
  Se escribe a un temporal privado en la misma carpeta (se borra si falla) y se publica de un paso (permisos 644
  después, si el disco los admite). **OKZO nunca sobrescribe un archivo**: si el nombre existe, queda
  «nombre (2).xlsx» y el aviso dice cuál (decisión de Opus, a confirmar con el dueño). La publicación es un enlace
  duro al temporal: completa y de un solo paso, falla si el nombre ya existe. Si la carpeta no admite enlaces
  (memoria USB FAT, algunas de red), no se guarda ahí: el aviso pide guardarlo en Documentos y copiarlo después. La
  plantilla de importación se publica igual (mismo aviso).
- **Exportar** (`ExcelService`, solo jefe, lectura con `enLectura`): Productos (todos, con activo), Inventario
  (existencias con estado y valor al costo + los 20,000 movimientos más recientes), Ventas de un periodo (tickets y
  renglones), el Reporte que se ve (una hoja por lista) y Cortes. Cada exportación queda en la bitácora
  (`EXPORTACION_EXCEL`), porque los datos salen de la computadora: primero se **confirma «Iniciada»** (con el jefe y su
  sesión vigentes; si no se anota, el archivo no aparece), luego se publica y se anota «Lista» o «Fallida»; si solo
  falla anotar el final, se le dice al jefe. Exportar e importar corren fuera del hilo de la pantalla (`SegundoPlano`;
  las pruebas lo vuelven síncrono) y **ligados al inicio de sesión que los pidió** (`Permisos.enSesion`): si se cerró
  o entró otra persona, no se guarda nada. Cada intento de publicar ocurre en `Sesion.siSigueVigente` (sincronizado con
  entrar y salir; un solo intento dentro del candado, reintentos y permisos fuera): si se cerró sesión entre «Iniciada»
  y publicar, se anota «Cancelada» y no aparece el archivo. Dentro del candado solo queda crear el enlace (un
  instante). **Decisión del dueño (2026-12-02):** si «Cerrar sesión» coincide con ese instante, la ventana espera esa
  sola operación de disco; no se agrega un estado «Cerrando sesión…» (desacuerdo de Sol resuelto por el dueño). La pantalla pasa al trabajo el reporte/periodo que se veía al pulsar; todo resultado pasa por una sola
  cola: si la sección no se ve (otra sección o Apariencia) o ya hay algo pendiente, se muestra el lote completo al
  volver. Botones en Productos,
  Inventario, Reportes (reporte y tickets) y Cortes; `Archivos` elige dónde guardar (Documentos por omisión) y la
  sección dice dónde quedó.
- **Importar inventario** (`ImportacionService`, pedido por el dueño; decisiones de Opus, a confirmar con él):
  - Plantilla de OKZO ("Descargar plantilla") con columnas Código de barras, Nombre, Categoría, Unidad, Precio,
    Costo, Stock mínimo, Cantidad que entra, Alcohol, y una hoja de instrucciones. Columnas por encabezado (sin
    importar acentos ni orden); "Nombre" es obligatoria.
  - Cada renglón: si el producto existe (por código; sin código, por nombre sin acentos) se le **suma la cantidad
    como entrada** (con su costo, que pasa a ser el costo del producto); su **precio no se cambia** (se avisa si el
    archivo trae otro). Si no existe, se **da de alta** con esa existencia; la categoría se crea si no existe.
    Desactivado o con otra unidad → error. Sin cantidad → "Sin cambios". Sin código y con **varios productos del
    mismo nombre** → error (no se adivina: pide el código). Una celda con **error de Excel** (#N/A…) es error de su
    renglón, nunca un vacío (en «Alcohol» un vacío sería «No»). El detalle dice el cambio de costo y, en altas,
    costo y si es alcohol.
  - **Vista previa obligatoria** y **todo o nada**: `analizar` y `importar` corren lo mismo (los servicios de
    siempre, mismas validaciones, permisos y bitácora) con un SAVEPOINT por renglón; la vista previa revierte todo.
    Con un solo error no se importa. `importar` exige la huella SHA-256 del archivo de la vista previa y vuelve a
    revisar todo dentro de la transacción: si aparece un error **o alguna fila cambia de acción, de producto o de
    unidad o de costo previo** respecto de la vista aprobada, no guarda nada y el diálogo muestra la vista nueva. Un
    código numérico (también el resultado de una fórmula) respeta los ceros que Excel muestra por formato ("00123",
    "00000"); si el nombre del archivo no es el del producto de ese código, el detalle lo dice. El costo previo se
    compara solo en entradas. Una columna repetida
    en el archivo es error (no se adivina cuál vale). Un costo de 0 es "no se sabe": conserva el del producto.
  - Limitación conocida: la vista previa toma el candado de escritura mientras simula (segundos con 5,000
    renglones); Caja espera hasta 5 s antes de avisar.
  - Límites: 5 MB, 5,000 renglones, solo la primera hoja; números leídos sin notación científica (un código no se
    vuelve 7.5E+12). Bitácora `IMPORTACION_INVENTARIO` con cuántos nuevos y entradas.
  - Pantalla: `ImportarDialogo` (ancho) con resumen, tabla Fila/Producto/Acción/Qué pasará y el detalle completo del
    renglón elegido (el primer error queda elegido).

## Versión 1.2.5 · seis ventas con teclas de verdad

El dueño pidió vender en Caja y cambiar cantidades. Se hicieron seis ventas en la 1.2.4 publicada, tecleando y «escaneando» como
quien atiende. Las cuentas y la existencia salieron bien; esto estorbaba o podía costar dinero:

- **Un monto que no alcanza** (`CobroDialogo`): se proponía enseguida lo que faltaba, y un segundo Enter por costumbre lo daba
  por recibido. Ahora «Pagó Con» queda en blanco y, en el lugar del cambio, dice «Falta: $80.00». Se termina escribiendo
  cuánto más dio, o eligiendo cómo paga el resto (F5 a F8), que sí lo propone. Cobrar exacto sigue siendo F12 y Enter.
- **Lo que no entró a la venta** (`olvidarSinAgregar`): su aviso rojo se quedaba en la venta siguiente. Se quita al cobrar, al
  dejarla pendiente o al cancelarla. Y F12 pregunta una vez aunque después se haya escaneado otra cosa; antes solo si el código
  seguía escrito en el campo.
- **Bloq Num apagado** (`BloqNum`): los números de la derecha no escriben y nada lo decía. «5 Enter» dejaba una pieza, «200
  Enter» cobraba como si dieran exacto y el punto (que apagado es Supr) borraba el producto. Ahora se avisa en Caja, en las
  ventanas y en el PIN, y ese Enter no acepta nada.
  - JavaFX no dice de qué lado del teclado vino una tecla. Cuentan como número las que en ese lugar no sirven de nada; una
    flecha, en Caja y en el PIN, solo si enseguida se da Enter. En una laptop sin esos números, flechas y Supr siguen igual.
  - No se prende solo: en algunas laptops cambia las letras por números.
- Después de + o −, ya no se ofrece «¿Querías agregar…?»: su `*` habría regresado la cantidad de antes.
- **La primera entrada de cada cajero:** el PIN entra solo con el cuarto dígito, y el Enter de costumbre caía en «Volver al
  inicio de sesión». El asistente de apariencia empieza en «Guardar y entrar».
- El anillo del control elegido se ve completo en las ventanas y en Inicio (`Controles.lugarParaElAnillo`; `Anillos` lo revisa
  en todas las capturas).
- En las pruebas, varias clases se buscan con `Nodos.todos`: `lookupAll(".a, .b")` no encuentra nada ni avisa, y dos revisiones
  pasaban sin mirar.

## Versión 1.2.4 · sin ratón, y Productos en una sola pantalla

Pedido del dueño: en Caja, escribir la cantidad y dar Enter agregaba un producto sin querer; que se vean todos los botones y
casi no haga falta el ratón («como si fuera un Oxxo», pero sin pantalla táctil); juntar Productos, Inventario y Categorías; y
corregir los errores que una persona puede cometer. Las reglas generales del teclado están en `03-ui.md`.

**Caja**
- **Todos los botones a la vista**, cada uno con su tecla dibujada. El campo del código queda en pantalla también en un monitor
  chico.
- **Con algo en la lista, un número y Enter es SIEMPRE la cantidad del renglón elegido** (`NumeroTecleado`), aunque haya un
  producto con ese código. Cualquier otra acción (escanear, F12, una flecha, un clic) deja puesto el número antes de hacer lo
  suyo; Esc y Supr lo borran.
  - Es un código desde el cuarto dígito, con una letra o con asterisco: `*5` agrega el código 5 y `3*5`, tres.
  - Quien quería el código y ya dio Enter lo lee abajo («¿Querías agregar «X», código 5?»): `*` y Enter regresa la cantidad
    que había y agrega ese producto.
  - Con la lista vacía no hay a qué ponerle cantidad: el número es un código, como en Abarrotes Punto de Venta.
  - Desde 100 piezas o 10 kilos queda puesta y se dice cómo corregirla («Si eran gramos, teclea 0.350 y Enter»).
- **Lo que se escaneó y no entró** suena (`Sonido`: el lector pita aunque el código no exista) y se queda en rojo hasta que se
  busca (F10), se cobra como artículo común o Esc lo descarta. F12 pregunta una vez antes de cobrar sin él.
- El lector se distingue de una mano por el ritmo de las teclas (`RitmoTeclas`). Un número tecleado y enseguida el lector
  llegan pegados: se separan solo si el catálogo lo confirma, para que una computadora lenta no parta un código en dos.

**Productos** es una sola sección (`ProductosSeccion`): catálogo, existencias y categorías. La abren F3, F4 y los dos botones de
Caja. Permisos y datos no cambiaron.
- A la vista: búsqueda, lista con precio y existencia, «Nuevo producto», «Editar» y «Registrar entrada». En «Ver más»: costo,
  mínimo, categoría, filtros, ajustar, movimientos (`MovimientosDialogo`), desactivar, importar, «Editar categorías…»
  (`CategoriasDialogo`) y **una sola** exportación (productos, paquetes y movimientos).
- Al editar: mayoreo (un dato más de `Producto`, se guarda con los otros), paquetes y «Nueva…» para la categoría.
- Escanear deja elegido el producto, también con el código de su six. Lo que no está se da de alta con ese código; si existe
  pero está desactivado o lo tapa un filtro, se dice en vez de ofrecer el alta.

**Códigos** (`core/util/Codigos`): en un número de seis cifras o más, los ceros de la izquierda no cuentan (así los define GS1).
Abarrotes Punto de Venta guarda sin su cero los códigos que empiezan con cero y el lector sí lo manda: sin esta regla, esos
productos importados no se encontrarían al escanearlos. Vale al vender, buscar, dar de alta e importar. Uno corto («05») se
toma tal cual, para que una cantidad nunca sea un código.

**Errores de una persona** (`Dialogo`)
- El lector escribe donde esté el cursor y da su propio Enter. En una ventana, lo que manda nunca queda como dinero, cantidad o
  nombre: los campos donde sí va un código se marcan con `recibeCodigos` y `alEscanear` decide qué hacer.
- `confirmado(...)` pregunta una vez y otro Enter lo acepta: precio que sube o baja al triple, costo mayor que el precio,
  paquete más caro que suelto, mil piezas de entrada, un código mal tecleado (su último número comprueba a los demás), un
  producto que ya se llama así, abrir la caja sin cambio, importar otra vez el mismo archivo.
- Una tecla sostenida vale una sola vez (`TeclaSostenida`): un Enter largo no acepta también la ventana que se abre.
- En una compra, el código de un six recuerda que se cuenta en piezas, y el total dice a cuántos productos les falta el costo.

**También:** una compra «Con otro dinero» la registra solo el jefe; los respaldos de corte se rotan por el orden de la bitácora
y no por la fecha del nombre (con el reloj atrasado se borraba el recién hecho); quien importa un Excel ve qué columnas no se
usaron.

## Versión 1.2.3 · menos a la vista

Pedido del dueño: la aplicación mostraba demasiado; que se vea solo lo útil y el resto en un desglose, y que vender varios
sea poner un número. Las reglas generales están en `03-ui.md`.

**Caja** (los botones que aquí se recogían vuelven a verse siempre desde la 1.2.4)
- **Cantidad en su renglón** (decisión del dueño: ni ventana emergente ni números en la pantalla). El producto recién
  escaneado queda elegido y su cantidad se ve en un recuadro; lo que se teclea aparece ahí y esa es la cantidad. Ins, + a
  granel o doble clic capturan la de cualquier renglón hasta Enter o Esc.
- **Por kilo:** queda en la lista esperando su peso (`Pesando`: todavía no está en el ticket) y se teclea ahí. Sin peso no se
  puede cobrar ni hacer otra cosa; Esc o Supr lo quitan. Si se cierra el turno mientras tanto, el código se conserva.
- Recién cobrado, la lista vacía muestra el cambio en grande.

**Panel:** en el menú, Usuarios, Cortes y Configuración van bajo «Más». Configuración son apartados que se abren
(`Apartado`) y dicen cómo están sin abrirlos. Si falta confirmar el horario de alcohol, ese se abre solo.

**Diálogos:** el producto pide código, nombre, unidad, precio, costo, alcohol y existencia; categoría, proveedor y mínimo van
en «Más datos». El corte pregunta cuánto dinero hay y «Ver cómo salió» da las cuentas.

## Versión 1.2.2 · Caja como Abarrotes Punto de Venta

Pedido del dueño: el cliente lleva años con **Abarrotes Punto de Venta 2.12** (antecesor de eleventa). Las teclas que se
mencionan en las secciones anteriores a esta son las de antes; valen las de aquí.

**Acomodo** (`panel-trabajador.fxml`, `CajaController`)
- De arriba abajo: módulos (F1 Ventas, F2 Clientes, F3 Productos, F4 Inventario, Configuración, Corte, Salir), título con el
  ticket, código, INS Varios · CTRL+P Art. Común · F10 Buscar · F11 Mayoreo · F7 Entradas · F8 Salidas · DEL Borrar Art.,
  pestañas de tickets, tabla (código, descripción, precio, cantidad, importe, existencia), cuántos productos, F5 Cambiar ·
  F6 Pendiente · Eliminar, F12 Cobrar con el total, y la última venta (total, pagó con, cambio).
- F1 a F4 hacen lo mismo en el panel. Los botones que el cajero no tiene permitidos no se ven; Proveedores se agrega para
  quien lo tiene.
- **Cantidad:** + y − en el renglón elegido, `5*código` al escanear, o teclearla (ver «Versión 1.2.3»).
- **Tickets:** un pendiente es la venta en pausa de siempre. Su nombre es su nota; sin nota queda como «Ticket n», con el
  primer número libre, para que no cambie al cobrar otro.
- **Eliminar** sigue pidiendo la contraseña del jefe (allá no la pide): es una decisión de control de OKZO.
- Con poca altura para la letra elegida (`acomodarAlto`), los botones se aprietan y se quitan las pistas de abajo.

**Cobro** (`CobroDialogo`): «Pagó Con» trae el total y el cambio se ve al escribir. Enter cobra en un paso; si no alcanza,
queda como un pago más y se dice cuánto falta (ver «Versión 1.2.5»). Con impresora: F1 con ticket, F2 sin ticket, Enter según
Configuración, F4 nota (`ventas.nota`, sale al final del ticket).

**Artículo común** (`VentaService.agregarComun`): el renglón apunta a un producto oculto único (`productos.comun`, V16) que
se crea al usarlo por primera vez. No sale en listas ni búsquedas y `moverExistencia` lo ignora. En reportes se junta como
«Artículo común», sin costo.

**Mayoreo** (`productos.precio_mayoreo_centavos`, V16): se pone al editar el producto, siempre menor que el normal. F11
lo pone o lo quita en el renglón elegido y queda en la bitácora; lo que se escanea después sigue a ese precio.

Los dos piden el permiso «Artículo común y mayoreo» (`PRECIO_LIBRE`), que los cajeros reciben al actualizar.

**Importar de Abarrotes Punto de Venta** (`CatalogoAbarrotes`, `core/firebird/LectorFirebird`)
- `pdvdata.fdb` es una base de **Firebird 2 (ODS 11)**. Se lee directo del archivo, en Java puro y sin escribirle: no hay
  que instalar Firebird. Otra versión del formato se rechaza con su explicación.
- Usa la misma vista previa que Excel. Solo da de alta lo que falta; lo que ya existe no se toca, así que se puede repetir.
- Pasan código, nombre, departamento (categoría), pieza o kilo, costo, precio, mayoreo, mínimo y existencia. No pasan
  clientes, ventas ni usuarios; si trae clientes, se avisa.
- **Existencia en -1:** si el archivo la trae borrada, se calcula con el último movimiento de `HISTORIAL_INVENTARIO`.
- Ese programa no marca el alcohol: se reconoce por el nombre (lista de marcas en `CatalogoAbarrotes`) y se avisa cuántos.
- Quien importa no puede corregir ese archivo: lo que OKZO no acepta se acomoda y se dice, o ese producto se omite sin
  detener a los demás.
- Las pruebas usan una base inventada (`BaseFirebirdPrueba`). **Nunca subir al repositorio la base de un cliente.**

**Lo que ese programa tiene y OKZO no** (por si el dueño lo pide): vales como forma de pago, descuento por renglón o por
venta, precio por cantidad, catálogo precargado, verificador de precios, báscula conectada, factura e impuestos, recargas,
varias cajas.

## Versión 1.2.0 · ticket, fiado y venta por caja

Pedido del dueño después de comparar OKZO con otros puntos de venta: lo que le falta a una tienda de la esquina.

**Paquetes** (`Paquete`, `PaqueteService`, tabla `paquetes` en V14)
- Un producto por pieza puede tener paquetes (Six, Caja, Cajetilla): nombre, cuántas piezas trae, su precio y su
  código de barras, distinto de los demás. Se agregan al editar el producto: **«Más datos» → «Paquetes (six, caja…)»**.
- **Una sola existencia, en piezas.** Vender un six descuenta 6 latas; no hay «inventario de six». Por eso el producto se da
  de alta como la pieza más chica que se vende (la lata, el cigarro) y lo demás son paquetes.
- Caja: el código del six agrega el six; F2 muestra la pieza y sus paquetes. La venta guarda cuántas piezas traía
  (`venta_lineas.piezas`): cambiar o quitar el paquete después no altera ventas, devoluciones ni ganancia.
- La mercancía se recibe por caja: en entradas y compras se puede escribir **3x24** (72 piezas).
- Un producto a granel no tiene paquetes, y uno con paquetes no puede pasar a granel.

**Fiado** (`FiadoService`, tabla `fiado` en V14: cada renglón suma o resta; lo que debe es la suma)
- El jefe autoriza por cliente y le pone límite, o lo deja sin límite. El cajero necesita además «Fiar y recibir abonos».
- En el cobro, «Fiado» es una forma de pago más y se combina con las otras; pide a quién. Pasarse del límite pide la
  contraseña del jefe y queda en la bitácora.
- **F2** en Caja (F1 hasta la 1.2.1): a quién se le fía, cuánto debe, su cuenta y «Recibir abono». El abono en efectivo entra al corte del
  turno; con tarjeta o transferencia no. Un abono se anula con la contraseña del jefe, solo antes del corte.
- Una devolución de algo fiado **primero baja la deuda**; solo lo que ya se había pagado se entrega en efectivo.
- La venta fiada cuenta como venta y ganancia el día que se fía; el abono no se suma otra vez.
- Lo que ya debían en la libreta lo anota el jefe en **Clientes → «Ver su cuenta»**, con motivo. No se puede desactivar
  a un cliente que debe.

**Ticket** (`TicketService`, `core/impresion`, tabla `ajustes_ticket` en V14)
- **Configuración → Ticket:** impresora, papel (térmica de 80 o 58 mm, o impresora normal), datos de la tienda, mensaje
  final, si sale en cada cobro, si abre el cajón y si va sin acentos. Muestra cómo queda y tiene «Imprimir prueba».
- **Logo (1.2.1):** una imagen PNG o JPG hasta arriba de todo lo que se imprime (ticket, copia, recibo de abono y
  prueba). `Logo` le pone fondo blanco, le recorta los bordes vacíos y la reduce (máximo 640×400); se guarda en la base
  (`ajustes_ticket.logo`, V15), así va en los respaldos y no depende de un archivo. En térmica sale en puntos negros
  (`GS v 0`), hasta 2/3 del ancho y 2.5 cm de alto; en impresora normal, a color. La muestra enseña el resultado real.
  Como muchos logos ya traen el nombre, `con_nombre` permite quitar el que va en letras; sin logo, siempre va.
- Sin impresora elegida, Caja no cambia. Con ella, «Reimprimir Último Ticket» y «Ventas del día» imprimen el de
  cualquier venta (dice COPIA). También hay recibo de abono.
- Térmica: órdenes ESC/POS directas (`EscPos`), con corte de papel. Impresora normal: dibujado (`HojaTicket`).
- Se imprime **después** de guardar y en segundo plano: una impresora apagada nunca detiene ni deshace una venta.
- El ticket dice «Este ticket no es una factura».
- **Sin probar con una impresora física:** las pruebas revisan los bytes, el dibujo y el acomodo.

## Versión 1.1.0 · administrar la tienda

Pedido del dueño: que Proveedores sirva para algo más que guardar contactos (qué días vienen, cuánto se les compra y qué
productos, tomados del inventario) y que OKZO diga con claridad **cuánto se gana y cuánto se invierte**. Incluye las
«Entradas y salidas» de dinero que el cliente ya usaba en su otro punto de venta.

### Tres cosas que no se confunden (`core/model/Finanzas`)
- **Invertido:** mercancía comprada. **No baja la ganancia**: se resta cuando se vende, como costo de lo vendido.
- **Gasto:** dinero que se fue (luz, renta, bolsas). Sí baja la ganancia.
- **Retiro del jefe y cambio o fondo:** dinero del dueño que cambia de lugar. No es gasto ni ganancia.

Ganancia = ventas netas − costo de lo vendido − gastos + otros ingresos.

### Entradas y salidas (`DineroService`, tabla `movimientos_dinero`)
- Salidas: pago a proveedor, gasto (pide en qué), retiro del jefe. Entradas: cambio o fondo, otro ingreso (pide de qué).
- En **Caja, F11**. Siempre es del cajón: entra al corte (esperado = fondo + efectivo − devoluciones + entradas −
  salidas). No puede salir más de lo que hay según lo registrado.
- Con `turno_id` NULL **no pasó por la caja** (el jefe pagó por transferencia): cuenta como gasto, pero en ningún corte.
  Solo el jefe, desde la sección Dinero, o al registrar una compra.
- Permiso nuevo del cajero **«Entradas y salidas de dinero»** (`MOVER_DINERO`), concedido por omisión; los cajeros que ya
  existían lo reciben al actualizar e Inicio avisa al jefe.
- **Anular** pide al jefe (`ANULAR_DINERO`) y solo se puede mientras no se haya hecho el corte de ese turno: **un corte
  hecho nunca cambia**. Lo anulado se queda en la lista, marcado.

### Compras (`CompraService`, tabla `compras`)
- Una compra tiene total, forma de pago (**de la caja, con otro dinero, queda a deber**) y sus productos, que son las
  entradas de `movimientos_inventario` con su `compra_id`. Todo en una transacción: existencias, costo y dinero.
- La pantalla trae la lista de lo que se le compra a ese proveedor (proveedor habitual o ya hubo entradas de él) con su
  último costo: solo se escribe cuánto llegó. Costo por unidad e importe se calculan entre sí. El total se suma solo,
  y se puede corregir (descuentos). La forma de pago no viene elegida: una equivocada descuadra el corte.
- **Sin contar dos veces:** en Caja se le puede pagar al proveedor sin detallar nada; esa compra queda «Faltan sus
  productos». Se agregan después en Proveedores, o desde Inventario con la casilla «Es de la compra del…» (compras de
  los últimos 7 días).
- Una entrada de Inventario con costo y sin compra **también cuenta como invertido** (`importe_compra_centavos`). El
  «Alta del producto» que hace el jefe no: es lo que ya había. Las entradas con costo de antes de la 1.1.0 se
  reconocieron al migrar (V13).
- **Anular** una compra saca sus productos del inventario y anula su pago (si ese corte sigue abierto). Anular solo el
  pago de algo que se debía la deja otra vez por pagar. El costo del producto no se regresa.
- Un cajero con «Proveedores» ve días, teléfonos y productos, pero **no montos** (sin «Cambiar precios y costos»).

### Pantallas
- **Proveedores:** quién viene hoy, próxima visita, última compra, comprado este mes y lo que se le debe; abajo, del
  elegido, sus productos (con lo que hay y lo que falta) y sus compras. Días de visita: `proveedores.dias_visita`, un
  bit por día (`DiasVisita`).
- **Dinero** (solo el jefe): por periodo, ventas − costo − gastos = ganancia; aparte, lo invertido, lo que vale la
  mercancía que hay hoy y lo que se debe. Listas de entradas y salidas, compras por proveedor y gastos. Excel.
- **Inicio:** «Hoy te visitan…». **Corte** e historial de cortes: renglones de entradas y salidas si las hubo.

### OKZO se actualiza solo (`core/actualizacion`, `app/Actualizaciones`)
Pedido del dueño: que cada versión que publique se les ofrezca a quienes ya tienen OKZO instalado.
- Al abrir y cada seis horas lee `okzo-actualizacion.properties` del último Release de GitHub (dirección fija
  `releases/latest/download/…`, sin servidor propio). **No envía nada de la tienda.** Sin internet no dice nada y OKZO
  trabaja igual.
- Si hay una más nueva: línea en el login, tarjeta en **Inicio** y, a petición, **Configuración → Versión de OKZO**.
  **La instala el jefe cuando quiera**; nunca se instala sola ni a media venta. Queda en la bitácora (`ACTUALIZACION`).
- Se descarga con OKZO abierto y se comprueba su tamaño y su SHA-256. Después OKZO se cierra por el mismo camino que la
  X (la venta en pantalla queda en pausa) y un **ayudante** (script del sistema, `Ayudante`) espera a que termine, instala
  y lo vuelve a abrir. Si algo falla, queda la versión que había y el login lo dice. Registro:
  `~/.okzo/actualizaciones/actualizaciones.log`.
- Cada paquete se actualiza a su manera (`-Dokzo.paquete`, lo ponen los scripts de `empaquetado/`): el instalador de
  Windows corre el nuevo `.exe` (en la carpeta de siempre, sin preguntas); el `.deb`, con `pkexec apt-get` (pide la clave
  de la computadora); los portables cambian su carpeta completa, y solo si dentro no hay archivos del usuario. Lo que no
  se puede actualizar solo ofrece abrir la página de descarga.
- **Al publicar:** escribir `empaquetado/NOVEDADES.txt` (primera línea, la versión; después, un punto por línea para quien
  atiende la tienda) además de `NOTAS.md`. Si la versión no coincide, el lanzamiento se detiene.
- **Un actualizador roto no se puede arreglar a distancia:** por eso `.github/workflows/paquetes.yml` arma los paquetes,
  los instala y los actualiza de verdad a una versión 99.0.0 de mentira en Windows y Linux
  (`empaquetado/probar-actualizacion.*`), en los PR que tocan esto y antes de cada lanzamiento.
- Condiciones: el repositorio sigue siendo público y con el mismo nombre. Quien controle la cuenta de GitHub puede
  mandar una versión a todas las tiendas: la cuenta debe tener verificación en dos pasos.
- La 1.0.0 y la 1.0.1 no tienen esto: la 1.1.0 se instala a mano una vez.

## Versión 1.0.1 · la que se vende a las tiendas

**Decisión del dueño (2026-12-06):** la 1.0.1 es la versión que se venderá a las tiendas: sin errores, con el mismo
flujo de revisión (Astra, Sol, Sonnet) y hecha junto a Codex (revisa el plan, cada sección y una auditoría final con
pruebas). Alcance: los puntos del debate Codex–Opus del 2026-12-05, las opciones del cajero, respaldos y los arreglos
baratos de la revisión de OpenCode. Fuera de alcance: impresión de tickets, fiado, retiros parciales, cifrado de
respaldos. El plan pasó por la revisión de Sol (`contexto/revisiones/v101-plan/`).

### G1 · Datos seguros
1. **Una sola instancia por computadora:** al arrancar, OKZO toma un candado exclusivo (`~/.okzo/okzo.lock`); si otra
   ventana de OKZO ya lo tiene, avisa «OKZO ya está abierto» y no abre la base. La tienda tiene una sola caja: así el
   corte, la restauración y una venta en memoria no chocan con otra ventana.
   **La 1.0.0 no conoce el candado** (y una copia portable puede seguir existiendo). Por eso la 1.0.1 **traslada la base
   a `~/.okzo/datos/okzo.db`**, fuera del alcance de la 1.0.0, con un traslado recuperable que nunca suelta la base vieja:
   1. Con el candado de OKZO tomado, abre la base vieja, vacía su WAL y cambia su diario a DELETE (SQLite lo niega si
      otra conexión la tiene abierta: si está ocupada, avisa que se cierre la otra ventana de OKZO y no sigue).
   2. En esa misma conexión pasa a `locking_mode=EXCLUSIVE` y hace una escritura: desde ahí SQLite retiene el bloqueo
      exclusivo del archivo hasta cerrar, y una 1.0.0 que intente abrirla (aunque estuviera inactiva) recibe «ocupada».
   3. Escribe `datos/traslado-en-curso` con un identificador al azar (y lo sincroniza). Copia la base (`VACUUM INTO`) a
      un temporal en `datos/`, le graba ese identificador (tabla `traslado_origen`), la verifica (`integrity_check`,
      que sea de OKZO), sincroniza el archivo, la publica como `datos/okzo.db` y sincroniza la carpeta `datos/` (en
      Linux el nombre nuevo solo queda guardado al sincronizar la carpeta; si `datos/` se acaba de crear, también se
      sincroniza `~/.okzo`). Esa copia es el respaldo previo a migrar.
   4. En **una sola transacción** de la base vieja, todavía bloqueada: anota el traslado (tabla `traslado` con la ruta
      nueva) y renombra sus tablas de operación con el sufijo `_trasladada`. Una 1.0.0 que la abra después ve su esquema
      al día pero sin tablas: falla con error, sin crear una tienda vacía ni tocar los datos (que quedan en la base
      vieja como copia extra).
   5. Cierra la base vieja, borra `traslado-en-curso` (y sincroniza `datos/`) y abre la nueva por la ruta normal.
   **Al arrancar**, con el candado tomado, se decide **en este orden** (la primera regla que se cumple manda; «vieja»
   es `~/.okzo/okzo.db`, «vigente» es `datos/okzo.db`, «en curso» es `datos/traslado-en-curso`, «marcada» es que la
   vieja tenga la tabla `traslado`; «rastro de la 1.0.1» es cualquiera de: `~/.okzo/instalada` —se escribe y sincroniza
   al terminar el primer traslado o la instalación nueva—, respaldos automáticos o `restauraciones.log`):
   1. **Hay «en curso»** (un traslado empezó):
      - vieja sin marca: la vieja es la verdad; si hay vigente o temporal con el **mismo identificador** se aparta
        (carpeta `okzo-traslado-incompleto-<fecha>/`) y el traslado se repite desde el paso 1;
      - vieja marcada y vigente con el mismo identificador: el traslado terminó; se completa el paso 5;
      - vieja marcada, sin vigente y con tablas `_trasladada` con datos: en una transacción se deshace el renombrado y
        se repite;
      - cualquier otra combinación: recuperación autenticada (abajo), sin tocar archivos.
   2. **Hay vigente** (sin «en curso»): se usa. Si la vieja falta, se crea la marca de instalación nueva. Si la vieja es
      una base sin marca (la creó un portable 1.0.0 después), no se toca su contenido: sin jefe se marca como en el paso
      4; con datos, se anota en `restauraciones.log` y el jefe ve un aviso en Inicio («hay otra base de una versión
      anterior en esta computadora»).
   3. **No hay vigente, no hay rastro de la 1.0.1 y la vieja es una base de OKZO sin marca y legible** (versión ≤ 8):
      **primer traslado** (pasos 1–5). También cuando un traslado se interrumpió antes de escribir «en curso». Con
      rastro de la 1.0.1, esa base sin marca (p. ej. creada por un portable) no se traslada: regla 5.
   4. **No hay vigente ni vieja, ni rastro de la 1.0.1**: **instalación nueva**: se crea la vigente, la marca de la ruta
      vieja (una transacción con `traslado` y `version_esquema` en 8, sin tablas de operación: la 1.0.0 no migra nada y
      falla antes del asistente) y se abre el asistente inicial, sin más preguntas.
   5. **Todo lo demás** (falta la vigente y hay vieja marcada, rastro de la 1.0.1 o una vieja dañada):
      **recuperación autenticada** (G1.3: restaurar un respaldo, con los automáticos listados). OKZO nunca crea una
      tienda vacía ni vuelve sola a la base vieja; conserva todos los archivos; empezar de cero exige escribir
      «EMPEZAR DE CERO».
   Con `-Dokzo.db` (pruebas) no hay traslado: se usa esa ruta tal cual.
   Se prueba con el portable 1.0.0 abierto e inactivo, abierto después de instalar la 1.0.1 (limpia y actualizada: debe
   fallar antes del asistente y sin crear tablas de operación) y con una interrupción entre cada paso (incluida la
   creación de `datos/` y antes de publicar la copia), cubriendo cada regla de arranque.
2. **Cerrar la ventana (X) guarda la venta** por la misma ruta que «Cerrar sesión» (`Navegador.alSalir`): la venta en
   pantalla queda en pausa. Si no se puede pausar, la ventana **no se cierra**, se lleva al usuario a la caja con su
   ticket y se explica qué hacer (no hay salida que descarte la venta: eso es cancelar).
   *Hecho:* `Navegador.iniciar` registra `setOnCloseRequest` → `guardarAntesDeCerrar()`, que corre la acción del
   panel (`alSalir`). Si devuelve false o lanza, el evento se consume y, si había una pantalla encima de la caja
   (Apariencia), se regresa a la caja, donde está el aviso. Sin acción registrada (login, panel del jefe), se cierra.
3. **Base de una versión más nueva:** antes de abrir la base por la ruta normal (que activa WAL y migra), una lectura
   de solo lectura revisa `version_esquema`. Si es mayor que la última migración conocida, OKZO no escribe nada: avisa
   que esa base es de una versión más nueva de OKZO y se cierra. Para volver a una versión anterior se usa el respaldo
   automático previo a la migración (se documenta). La 1.0.0 ya distribuida no tiene esta protección.
   Si la base existe pero no se puede abrir (dañada), en lugar de fallar se abre la **recuperación**: «Restaurar un
   respaldo» (autenticando un jefe de la copia) o salir; el archivo dañado se aparta (`okzo-dañada-<fecha>.db`) solo al
   instalar la copia.
4. **Respaldos** (`RespaldoService`, `VACUUM INTO`):
   - Cada copia se crea en un temporal en la carpeta destino (creado vacío y ya privado, 600, antes de escribir), se
     verifica (`PRAGMA integrity_check` y que sea una base de OKZO) y solo entonces se publica con su nombre final
     (fecha y hora; mover sin reemplazar, nunca sobrescribe). Si falla, se borra el temporal y no entra en la rotación.
   - Si el destino no admite archivos privados (memoria USB FAT), antes de escribir se advierte que cualquiera con esa
     memoria puede copiar el archivo, que contiene los datos de la tienda y los hashes de PIN y contraseñas, y se pide
     confirmar; si no permite
     publicar sin sobrescribir, se explica y se ofrece la carpeta privada.
   - Automáticos en `~/.okzo/respaldos/`: antes de aplicar migraciones pendientes y después de cada corte. Se
     conservan los 30 de corte más recientes (la rotación corre solo tras publicar uno correcto); los de antes de actualizar no rotan. Si el corte se
     cerró pero el respaldo falló, se dice así («Corte cerrado · no se pudo respaldar») con «Reintentar respaldo».
   - Manual (solo jefe, en Configuración → Respaldos): «Respaldar ahora» a la carpeta de respaldos o a la que elija
     (memoria USB). Muestra el último respaldo correcto y su fecha. Queda en bitácora. La pantalla advierte que la copia
     contiene los datos de la tienda y debe guardarse en un lugar seguro, fuera de la computadora.
5. **Restaurar un respaldo** (dos entradas):
   - Desde Configuración (jefe con su contraseña; exige que no haya turno abierto) o desde la configuración inicial
     («¿Ya usabas OKZO? Restaurar un respaldo», para una computadora nueva: se autentica un jefe activo **de la copia**).
   - El archivo elegido se copia a un temporal privado, se verifica y se migra ahí. La confirmación muestra: tienda,
     fecha del último movimiento, último folio, si tenía un turno abierto, y advierte que se pierden las ventas,
     movimientos y cambios de cuentas posteriores a la copia (vuelven las cuentas y PIN de esa fecha).
   - Al confirmar: respaldo verificado de la base actual (si existe) y la copia queda como restauración pendiente;
     OKZO se cierra. Al abrir, con el candado tomado y antes de conectar, se sustituye la base de forma atómica (la
     anterior sin WAL pendiente). Si se interrumpe, la base anterior sigue intacta y la restauración se reintenta.
   - Tienda: V9 da a cada tienda un identificador permanente. Con una base vigente, una copia de **otra** tienda se
     rechaza; una copia anterior al identificador (1.0.0) pide confirmar escribiendo el nombre de la tienda y, si hay
     base vigente, recibe el identificador de esa tienda (sin base vigente, uno nuevo).
   - Folios: nunca se repite uno ya entregado. V9 guarda un mínimo para el siguiente folio; restaurar lo fija en el mayor
     de: el mínimo ya registrado en cualquiera de las dos bases y el siguiente folio según las ventas de ambas. En una
     computadora nueva (sin base reemplazada) no se puede saber qué folios se dieron después de la copia: los folios
     pasan a una **serie nueva**, el siguiente millón (último 4521 → 1000001; desde la serie 2, 2000001…), que la
     computadora perdida no pudo alcanzar; la bitácora anota el cambio de serie. Límite documentado: 999,999 folios por
     serie. **Decisión del dueño (2026-12-06):** el folio sigue siendo un número; restaurar el mismo respaldo en dos
     computadoras que venden a la vez queda como limitación documentada (la tienda tiene una sola caja), y la devolución
     muestra fecha, cajero y total de la venta antes de devolver para que el cajero compare con lo que presenta el
     cliente.
   - La restauración se anota en un registro fuera de la base (`~/.okzo/restauraciones.log`) y en la bitácora de la
     base restaurada.
6. **Permisos de la carpeta de datos** (POSIX): `~/.okzo`, `respaldos` 700; base, `-wal`, `-shm` y respaldos 600. En
   Windows la carpeta del usuario ya es privada. Si la computadora comparte una sola cuenta entre jefe y cajeros, esto
   no los separa: se documenta.
7. **Cambiar PIN o contraseña cierra las sesiones abiertas** de ese usuario (`version_sesion + 1`) y anula las
   autorizaciones pendientes que dio ese jefe (la autorización guarda su versión y se vuelve a comprobar al usarla). Si
   el jefe cambia su propia contraseña, sale al inicio de sesión por la ruta que pausa el ticket.
   *Hecho:* `UsuarioDAO.cambiarSecreto` sube `version_sesion`. `Autorizacion` guarda la versión del jefe al emitirse
   y `Permisos.exigirJefeActivo(autorizacion)` la compara antes de consumirla. El diálogo de la contraseña propia
   avisa «Al guardar se cierra tu sesión…»; al guardar, `Navegador.cerrarSesion(aviso)` lleva al login, que muestra
   «Tu contraseña cambió. Entra con la nueva.» una sola vez.
   Las revocaciones (cambiar el secreto, desactivar o reactivar) se confirman dentro de `Permisos.revocando` (fuera de
   toda transacción; espera la publicación en curso hasta 3 s y, si no termina, avisa sin cambiar nada; desde Usuarios
   corre en segundo plano con «Guardando…» y sin reenvíos, para que la ventana siga respondiendo, y mientras tanto
   `Navegador.trabajoQueNoSeCorta` impide que la X o «Cerrar sesión» lo corten a la mitad; lado de
   escritura de un candado justo). Publicar un archivo fuera de OKZO (Excel, respaldo manual) usa
   `Permisos.siElJefeSigueVigente`, que en el lado de lectura relee al jefe con su versión y publica. Así, o el archivo
   aparece antes de que se confirme la revocación, o la publicación la ve y no publica («Cancelada»). Las consultas
   quedan fuera del candado de `Sesion`, que solo envuelve la escritura del archivo: es lo único que espera «Cerrar
   sesión».

### G2 · Caja
1. **Caja del jefe:** el panel del jefe tiene «Caja» y la caja del jefe tiene «Panel del jefe». El jefe vende con su
   propia cuenta en el turno abierto (la caja es una sola) y su nombre queda en ventas, cancelaciones y devoluciones.
   Al ir al panel, la caja queda **en espera con su ticket** (como Apariencia) y al volver sigue igual. Cerrar sesión o
   la ventana desde el panel también pausa esa venta. Cuando quien cancela ya es un jefe activo, la autorización es
   una confirmación (sin volver a pedir su contraseña) y la bitácora lo anota; el servicio lo verifica.
   *Hecho (G2a, aprobado):*
   - **Navegación:** la barra superior muestra al jefe «Caja» en su panel y «Panel del jefe» en la caja.
     `Navegador.irACaja` e `irAlPanelDelJefe` conservan vivas ambas raíces, y cada una corre su `AL_VOLVER` al
     reaparecer: el panel actualiza la sección visible y la caja refresca y enfoca el escaneo. Se descartan al
     cerrar sesión o al volver a entrar.
   - **Salir con la caja en espera:** la acción de salir de la caja (pausar la venta) sigue registrada mientras el
     jefe está en su panel. Si no se puede pausar, `irADondeEstaElAviso` lo lleva a la caja.
   - **Apertura:** el jefe puede volver a su panel desde «Abrir caja».
   - **Confirmación del jefe:** `AuthService.confirmarComoJefe` relee al jefe en sesión y emite una `Autorizacion`
     *propia*. `Permisos.exigirJefeActivo` exige que quien opera sea ese jefe. La bitácora agrega «· confirmó el
     jefe en sesión». `AutorizacionDialogo` le muestra «Confirmar» / «Volver», sin contraseña. **Solo para
     cancelar** (`Operacion.confirmablePorElJefe`): una devolución saca efectivo y pide la contraseña del jefe
     aunque sea él quien la hace.
   - **Al volver al panel:** la sección visible corre `VistaSeccion.alVolver()`, que por omisión es `alMostrar()`.
     Configuración no recarga sus campos para no pisar lo que el jefe dejó escrito. Si el refresco de una
     pantalla falla, la pantalla se muestra igual y la X sigue rechazando el cierre.
   - **Barra superior:**
     - las acciones van en un `FlowPane` alineado a la derecha y, si no caben (1000 × 640 con letra muy grande),
       se acomodan en más filas;
     - si ni así caben junto a un nombre de tienda largo (hasta 40 letras), `BarraSuperiorController.acomodar` las
       baja a una fila propia, debajo del nombre;
     - sola en su fila, la identidad llega al extremo derecho del cielo, que es claro en modo oscuro. Por eso lleva
       fondo de superficie (pseudoclase `:sola`), como la pastilla;
     - al volver a una pantalla en espera, la barra toma el nombre vigente de la tienda.
   - **Si no se puede salir:** «Cerrar sesión» y la X siguen la misma ruta. Si la pausa falla o lanza un error, la
     sesión sigue abierta y el jefe vuelve a la caja, donde está el aviso, aunque falle el refresco.
   - **Fallos técnicos:** al confirmar o autorizar, el diálogo sigue abierto con «no se cambió nada; vuelve a
     intentarlo». Al volver a la caja, si falla el refresco, la caja avisa y el foco regresa igual.
   - **Devolución desde la caja del jefe:** la ayuda le habla a él: «Escribe tu contraseña para autorizar».
2. **Corte con el resumen completo:** al confirmar se compara todo lo que el cajero vio (fondo, número de ventas,
   importes por método, devoluciones, esperado). Si algo cambió, no cierra y vuelve a mostrar el resumen nuevo.
   *Hecho (G2b, aprobado):* `TurnoService.cerrar(ResumenCorte visto, long contado)` compara el resumen completo (igualdad del
   record). Una venta con tarjeta, que no mueve el efectivo esperado, también detiene el corte.
3. **Impresión:** se quita del cobro el aviso «disponible cuando se conecte una impresora»; la falta de impresión se
   documenta en el README y las notas de la versión.
   *Hecho (G2b, aprobado):* se quitó el aviso del cobro. El README y las notas de la versión van en G4.
4. **Cambio grande:** si el cambio de un cobro pasa de $500, se pide confirmarlo; el foco queda en «Corregir» para que
   un Enter por costumbre no lo acepte.
   *Hecho (G2b, aprobado):* `CobroDialogo.finalizar` pide confirmar si el cambio pasa de `CAMBIO_GRANDE` ($500.00). La
   confirmación usa `ConfirmacionDialogo.conFocoEnCorregir()`: «Corregir  Enter» es el botón principal y tiene el
   foco (Enter o Esc vuelven al cobro), y aceptar («Dar el cambio») hay que elegirlo a propósito.
   - **Corregir:** `ConfirmacionDialogo.alCorregir` quita el último pago, el que causó el cambio, y deja su monto
     escrito y seleccionado para reescribirlo. Los demás pagos se conservan.
   - **Textos:** la confirmación muestra el total y el efectivo recibido. Con un cambio grande, la ayuda dice «Enter
     pide confirmar el cambio de $X».
   - **Fallos técnicos:** un fallo técnico al cobrar o al cerrar el turno se explica en el diálogo («no se registró»
     / «sigue abierto»). Si la recarga del corte falla, se quitan las cifras viejas y se explica cómo reintentar.
   - **Lo confirmado no se reporta como fallido:**
     - `ConexionBD.enTransaccion` abre y confirma a mano (`BEGIN IMMEDIATE` … `COMMIT`) con la conexión en autocommit.
       El `commit()` de JDBC de sqlite-jdbc confirmaba y abría otra transacción IMMEDIATE: si fallaba ese segundo
       paso, una venta guardada se anunciaba como «no se registró».
     - Un fallo al cerrar la conexión después del `COMMIT` tampoco cambia el resultado.
     - `TurnoService.cerrar` lee el turno cerrado dentro de la misma transacción.
     - Los diálogos llaman a `aceptar` fuera del `try`.
5. **Precio al reanudar:** el precio sigue **congelado al agregar** (regla vigente). Al reanudar se avisa qué precios
   del catálogo cambiaron desde la pausa (de $a a $b), por si el cajero quiere quitar y volver a agregar. Un producto
   desactivado mientras tanto se avisa antes de cobrar y se pide confirmar quitarlo; si era el único renglón, la venta
   puede volver a la pausa o cancelarse (con autorización).
   *Hecho (G2c):*
   - **Servicio:** `VentaService.reanudar` devuelve `Reanudacion`, leída en la misma transacción:
     - `preciosCambiados`: productos activos con otro precio de catálogo (`CambioPrecio`: de $a a $b);
     - `noDisponibles`: posiciones de los renglones que el cobro rechazaría (producto borrado, desactivado o con otra
       unidad).
   - **Precios:** la caja agrega al aviso los precios que cambiaron (hasta 3, y «N más») y aclara que el ticket
     conserva el precio con que se agregó.
   - **Productos que ya no se venden:**
     - si son algunos, `ConfirmacionDialogo` ofrece «Quitar del ticket»; «Corregir» deja el aviso de quitarlos antes
       de cobrar;
     - si son todos, `VentaSinProductosDialogo` ofrece «Dejar en pausa» (foco y Enter), «Cancelar la venta» (con
       autorización) o «Volver».
   - **F12 vuelve a revisar el catálogo** (`revisarCatalogo`, en una sola lectura). Si falla, no abre el cobro. Al
     ofrecer quitar, conserva el aviso de precios.
   - **Cobrar el precio nuevo:**
     - por pieza, el escaneo suma al renglón que ya tiene el precio nuevo, así que F3 deja ahí **todas** las piezas;
     - a granel, cada escaneo pide el peso y abre su renglón, así que se captura solo el peso del renglón anterior;
     - después se quita el renglón anterior (`CambioPrecio.granel`).
   - ✅ Aprobado por Astra, Sol y Sonnet (`contexto/revisiones/v101-G2c/`).
6. **Búsqueda F2 rápida:** busca por nombre o código; el filtro corre en SQLite sobre un nombre normalizado (sin
   acentos, minúsculas; columna nueva en V10 mantenida por el DAO) y devuelve 30. La lista se actualiza 150 ms después de
   la última tecla; al cambiar el texto los resultados anteriores dejan de valer, y Enter resuelve la consulta vigente
   en el acto. Meta: 95 % de consultas bajo 100 ms con 20,000 productos y resultados en 250 ms desde la última tecla.
   *Hecho (G2d):*
   - **V10:** `productos.nombre_busqueda`, que se calcula con `Textos.normalizar`:
     - el DAO lo escribe al dar de alta y al editar;
     - `Migraciones.rellenarNombresDeBusqueda` llena los que faltan en cada arranque (todas las filas al llegar a V10,
       y después las dadas de alta por fuera de la app).
   - **Consulta:**
     - `buscarPorTexto` filtra en SQLite con `nombre_busqueda LIKE ?` o `lower(codigo_barras) LIKE ?` (`%` y `_`
       literales), ordena por `nombre_busqueda, id` y usa `LIMIT 30`;
     - una fila sin `nombre_busqueda` se compara en Java, para no dejarla fuera.
   - **Diálogo:** `BusquedaDialogo` usa una `PauseTransition` de 150 ms. Si la lista no es del texto actual, Enter,
     ↓ y «Agregar» primero buscan en el acto (`asegurarVigente`).
   - **Medido:** con 20,000 productos, el p95 de 198 consultas queda muy por debajo de 100 ms
     (`BusquedaProductosTest`).
   - **Nunca agrega lo que el cajero no vio:**
     - Enter en la lista, el doble clic (solo sobre una fila con producto) y «Agregar» pasan por `elegirDeLaLista`;
     - si la lista era de otro texto, solo la renuevan, con la primera fila resaltada, y esperan otra confirmación;
     - si el cajero escribe y borra antes de la pausa, se le devuelve la fila que tenía elegida al empezar a editar;
       ese recuerdo se usa una sola vez;
     - un fallo técnico se explica dentro de F2, y Enter reintenta.
   - ✅ Aprobado por Astra, Sol y Sonnet (`contexto/revisiones/v101-G2d/`).
7. **Horario de alcohol confirmado:** la configuración inicial incluye el horario de alcohol (sugiere 10:00–22:00 y pide
   confirmarlo con el reglamento del municipio). En una tienda que actualiza desde la 1.0.0, Caja vende todo lo demás
   pero no alcohol hasta que el jefe confirme el horario en Configuración.
   *Hecho (G2e):*
   - **V10:** `regla_alcohol.confirmada`, en 0 por omisión. Una tienda que actualiza o restaura un respaldo de la
     1.0.0 queda sin confirmar.
   - **Guardar confirma:** `ReglaAlcoholDAO.guardarHorario` también confirma el horario.
     - En Configuración, guardar el mismo horario basta, y la bitácora dice «Horario de alcohol confirmado».
     - La configuración inicial trae la tarjeta «Venta de alcohol» con 10:00–22:00 sugerido y el aviso de
       confirmarlo con el reglamento. El horario se guarda confirmado en la misma transacción
       (`DatosConfiguracionInicial.horarioAlcohol`).
   - **Sin confirmar:**
     - `ReglaAlcoholService.validar` rechaza solo el alcohol, con «falta que el jefe confirme el horario de alcohol
       en Configuración»; todo lo demás se vende;
     - Configuración muestra en rojo «Sin confirmar…»;
     - Inicio del jefe muestra un aviso con «Revisar horario».
   - **Compartido:** `ReglaAlcoholService.validarHorario` (Configuración y configuración inicial) y
     `util/Horas.leer`.
   - **Captura:** las etiquetas visibles son «Inicio» y «Fin», asociadas al campo con `labelFor`. Enter avanza:
     inicio → fin → «Guardar horario». Solo el botón guarda y confirma, así nunca se confirma un horario a medio
     editar. El estado dice «…, salvo los días de ley seca».
   - ✅ Aprobado por Astra, Sol y Sonnet (`contexto/revisiones/v101-G2e/`).

### G3 · El cajero cuida los productos cuando el jefe no está
**Decisión del dueño:** el jefe elige con casillas, por cajero, qué puede hacer. Permisos (`Permiso`, tabla
`permisos_usuario` en V11; el jefe los tiene todos):

| Permiso | Por omisión | Qué permite |
| --- | --- | --- |
| Ver productos e inventario | Sí | Productos, existencias y movimientos, **sin costos** |
| Registrar entradas | Sí | Entrada de mercancía con proveedor y costo de la factura |
| Proveedores | Sí | Ver y agregar proveedores (editar y desactivar: jefe) |
| Entradas y salidas de dinero | Sí | Pagar a proveedores y gastos con dinero de la caja; todo queda en el corte (1.1.0) |
| Fiar y recibir abonos | Sí | Fiar a los clientes que el jefe autorizó, hasta su límite, y recibir abonos (1.2.0) |
| Alta y edición de productos | No | Proponer productos nuevos (el jefe los aprueba) y cambiar nombre, código, categoría, proveedor habitual y mínimo; marcar un producto como bebida alcohólica (quitar la marca: jefe), lo que lo bloquea de inmediato en Caja fuera del horario |
| Ajustar existencias | No | Merma, conteo y correcciones, con motivo |
| Cambiar precios y costos | No | Precio, costo y unidad de productos existentes; ver costos |

- **Costo:** la entrada guarda el costo de la factura en su movimiento. Solo actualiza el costo del catálogo si quien
  la registra puede cambiar precios y costos (regla de «Entrada» ajustada). Sin ese permiso, el cajero no ve costos en
  listas, historial, sugerencias ni mensajes.
- **Altas del cajero:** el producto queda **«Por aprobar»**: aparece en Productos e Inventario, pero Caja no lo vende
  hasta que el jefe revise y apruebe su precio, unidad y clasificación de alcohol (el servicio lo exige; Caja explica
  «pendiente de aprobación del jefe»). Inicio dice cuántos hay por aprobar. La cantidad que llegó con el alta (exige
  «Registrar entradas») queda **pendiente, sin movimiento**: se registra como entrada al aprobar, cuando el jefe ya
  confirmó la unidad (si la cambia, revisa cantidad y costo antes). Mientras está por aprobar no admite otras
  entradas ni ajustes. Su costo de catálogo exige «Cambiar precios y costos». El cajero
  puede marcar un producto como alcohol pero nunca quitar esa marca (solo el jefe). Cambiar la unidad de un producto
  existente conserva la confirmación de valores y los bloqueos por movimientos y ventas.
- El servicio valida **cada campo** según el permiso (un cajero no puede cambiar precio o alcohol por la ruta de editar
  aunque la pantalla lo oculte). Desactivar productos, importar, exportar, categorías, clientes, reportes, cortes,
  usuarios, respaldos y configuración siguen siendo del jefe.
- Un ajuste delegado (permiso dado por el jefe) no pide su contraseña: el permiso es la autorización; queda en bitácora
  con el cajero y el motivo. Se actualiza la regla de `04-ux-seguridad.md`.
- Caja tiene «Productos» (atajo en la barra), que abre el panel del cajero con solo sus secciones permitidas
  (Productos, Inventario, Proveedores) y «Volver a Caja»; la caja queda en espera con su ticket, igual que con el jefe.
- Cada servicio exige el permiso dentro de su transacción (`Permisos.exigir(Permiso)`, leído de la base en cada
  operación: quitar un permiso vale al instante). Los cajeros existentes reciben los permisos por omisión.

*Hecho (G3a · permisos y casillas):*
- **V11 `permisos_usuario`:**
  - una fila por permiso concedido a un cajero; el jefe no tiene filas porque lo puede todo;
  - sin CHECK sobre el nombre, así una versión futura agrega permisos y esta ignora los que no conoce;
  - los cajeros existentes reciben los permisos por omisión, igual que un cajero nuevo (`registrarCajero`).
- **`Permiso`:**
  - cada uno tiene etiqueta, descripción, acción para el aviso y valor por omisión;
  - entradas, alta y edición, ajustes y precios **necesitan «Ver productos e inventario»**; el servicio lo
    valida y la pantalla desmarca y deshabilita esas casillas sin «Ver»;
  - proveedores no depende de ver el inventario.
- **`Permisos.exigir(Permiso)`:**
  - el jefe siempre pasa; un cajero, si tiene el permiso, leído de la base en cada operación;
  - aviso: «No tienes permiso para … Pídeselo al jefe.»;
  - `deLaSesion()` dice a la pantalla qué mostrar.
- **`UsuarioService.cambiarPermisos(id, vistos, nuevos)`:**
  - solo el jefe, y solo sobre cajeros;
  - si otro jefe los cambió mientras tanto, no guarda: `PermisosCambiados` trae los actuales y el diálogo los
    muestra;
  - bitácora `CAMBIO_PERMISOS` con la lista.
- **Usuarios:**
  - columna «Permisos» («Todos» para el jefe, «N de 6» o «Ninguno» para un cajero);
  - botón «Permisos», solo con un cajero elegido, que abre `PermisosDialogo` con una casilla y su explicación por
    permiso; Enter guarda.

*Hecho (G3b · el cajero ve, registra entradas, ajusta y agrega proveedores):*
- **Servicios:**
  - Productos (`listar`, `buscar`), categorías (`listar`), inventario (`historial`, `referencia`, `stockBajo`):
    piden «Ver productos e inventario»;
  - entradas (con los proveedores para elegir) piden «Registrar entradas»; ajustes piden «Ajustar existencias»;
  - proveedores: `DirectorioService` recibe el permiso que deja ver y agregar (`PROVEEDORES`; clientes, `null`,
    solo el jefe). El cajero ve los activos; editar y desactivar siguen siendo del jefe.
- **Costos:**
  - sin «Cambiar precios y costos», el servicio entrega los productos con costo 0 (`Permisos.sinCosto`) y el
    historial sin el costo de las entradas;
  - el aviso de «cambió la unidad» también viaja sin costo;
  - la entrada de ese cajero guarda el costo de la factura en el movimiento, pero no cambia el costo del catálogo ni
    escribe `CAMBIO_COSTO`.
- **Panel del cajero:**
  - es el mismo panel con solo sus secciones (`Seccion.permitidas`): Productos e Inventario con «Ver», Proveedores
    con «Proveedores»;
  - empieza en la primera; con tarjetas usa menú lateral (las tarjetas viven en Inicio, que es del jefe);
  - la barra dice «Productos» y trae «Caja»; en Caja, la barra trae «Productos  F5» y F5 lo abre;
  - la caja queda en espera con su ticket (`Navegador.irAlPanel`). El panel del cajero se vuelve a armar cada vez,
    para reflejar sus permisos del momento;
  - si no tiene ningún permiso de productos, F5 lo dice; si se los quitaron con la caja en espera, el panel lo
    dice en lugar de quedar vacío.
- **Pantallas:**
  - Productos: el cajero no ve la columna «Costo», «Nuevo», «Editar», «Desactivar» ni «Exportar» (alta y edición
    llegan en G3c, ver abajo);
  - Inventario: «Registrar entrada» y «Ajustar existencia» según sus permisos; importar y exportar, solo el jefe;
  - la entrada de un cajero sin costos no muestra el último costo; ofrece «Usar el proveedor de siempre» y explica
    que el costo de la factura queda en la entrada;
  - Proveedores: «Nuevo proveedor», sin editar, desactivar ni «Ver desactivados».
- **Aviso al jefe** (nota de Sonnet en G3a):
  - V11 marca `tienda.revisar_permisos` en una tienda que actualiza con cajeros registrados;
  - Inicio muestra «Tus cajeros ya pueden cuidar los productos cuando no estás», con «Revisar permisos» (lleva a
    Usuarios) y «Entendido»; los dos lo quitan para siempre.
- Seguridad: la regla 3 de `04-ux-seguridad.md` ahora incluye el ajuste delegado.

*Hecho (G3c · altas y edición del cajero, aprobación del jefe):*
- **V12 `altas_por_aprobar`:**
  - `productos.por_aprobar`;
  - tabla `altas_pendientes`: quién lo propuso, cuándo, y lo que llegó con su unidad, costo y proveedor. La fila se
    borra al aprobar.
- **Alta del cajero** (`ProductoService.crear`, con «Alta y edición de productos»):
  - queda por aprobar; la bitácora (`ALTA_PRODUCTO`) dice «por aprobar» y lo que llegó;
  - poner costo exige «Cambiar precios y costos»; capturar lo que llegó exige «Registrar entradas». Eso queda
    pendiente, sin movimiento;
  - puede marcarlo como alcohol.
- **Edición del cajero** (`editar`, con «Alta y edición» o «Cambiar precios y costos»). El servicio exige el
  permiso de cada campo que cambia:
  - nombre, código, categoría, **proveedor habitual** (decisión: es dato del producto) y mínimo piden «Alta y
    edición»;
  - precio y unidad piden «Cambiar precios y costos», salvo en un producto por aprobar: es una propuesta y basta
    «Alta y edición»;
  - el costo siempre pide «Cambiar precios y costos»;
  - la marca de alcohol se puede poner y nunca quitar.
- **Costo oculto:** sin costos, la comparación con la otra ventana y el aviso de cambio van sin costo, y se guarda
  el costo que ya tenía.
- **Bitácora:** `PRODUCTO_EDITADO` registra los cambios del cajero que no son precio ni costo; esos van en
  `CAMBIO_PRECIO` y `CAMBIO_COSTO`, con su nombre.
- **Aprobación** (`aprobar`, jefe), en una transacción:
  - compara con lo que vio, igual que editar;
  - guarda los datos revisados y registra como ENTRADA lo que llegó, con la cantidad que el jefe confirmó en la
    unidad que se guarda. El movimiento lleva al cajero que lo recibió («Alta del producto (la registró Ana
    López)») y su costo (el del catálogo o el de la factura);
  - quita la marca y escribe `PRODUCTO_APROBADO`. Si otra ventana ya lo aprobó, lo dice.
- **Desactivar** una propuesta es rechazarla: el aviso de Inicio no la cuenta.
- **Mientras está por aprobar:**
  - Caja no lo vende: el código dice «pendiente de aprobación del jefe», F2 no lo ofrece y `agregar` y `cobrar` lo
    exigen;
  - no admite entradas, ajustes ni importación desde Excel.
- **Pantalla:**
  - Productos marca «Por aprobar» y tiene el filtro «Solo por aprobar»;
  - el cajero ve «Nuevo producto» y «Editar» según sus permisos;
  - con un producto por aprobar elegido, el botón del jefe dice «Revisar y aprobar» y abre el formulario en ese modo:
    quién lo propuso y cuándo, y «Lo que llegó con el alta», que pide confirmarse si cambia la unidad (la misma regla
    que el precio);
  - en el formulario del cajero, lo que no le toca queda en gris, con «Lo que está en gris lo cambia el jefe»; no ve
    el costo; la marca de alcohol, una vez puesta, queda fija con «Solo el jefe puede quitar esta marca»;
  - Inventario desactiva entrada y ajuste con un producto por aprobar elegido, y el atajo lo explica;
  - Inicio del jefe dice «N productos por aprobar», con «Revisar productos» (abre Productos con el filtro puesto).

### G4 · Pulido, limpieza y lanzamiento
- «Requiere resurtir» incluye los productos activos con existencia 0 o menos aunque no tengan mínimo.
- Diseño: Productos e Importar muestran más filas a 1000 × 640 con letra grande (filtros compactos, tabla con el alto
  disponible); Inicio pone ventas y stock lado a lado cuando hay ancho.
- Limpieza: quitar `ProximamenteSeccion` y el import duplicado de `CajaController`, resolver `botonCobrar` sin campo,
  actualizar `docs/DISENO.md`, fechas fijas en `VistasTest`, agregar `mvnw`.
- Lanzamiento: el flujo de GitHub corre `mvn test` (con pantalla virtual) y una prueba de arranque del paquete antes de
  construir y publicar; si algo falla, no se publica. Versión 1.0.1, README y notas actualizados (impresión pendiente,
  cómo respaldar fuera de la computadora, cómo volver a una versión anterior), auditoría final de Codex con pruebas, y
  la etiqueta `v1.0.1` solo cuando el dueño lo pida.

*Hecho (G4a · resurtir y diseño):*
- **Resurtir:** `Producto.requiereResurtir` y la consulta del DAO incluyen lo agotado (existencia 0 o menos), aunque
  no tenga mínimo; un producto por aprobar no cuenta.
  - Orden de urgencia: negativo, agotado y luego la proporción contra el mínimo.
  - `marcaResurtir()` da «Negativo», «Agotado» o «Bajo» en un solo lugar: tabla, Excel e Inicio («(agotado)»).
- **Productos:** las casillas «Solo por resurtir», «Solo por aprobar» y «Ver desactivados» se juntan en un selector
  «Mostrar» (Activos, Por resurtir, Por aprobar, Todos). Los filtros caben en un renglón junto a la
  categoría y la tabla gana alto a 1000 × 640 con letra grande.
- **Importar:** el nombre del archivo va junto a los botones; con la vista previa se oculta la ayuda inicial; el
  orden es resumen, filas y el detalle de la elegida, así que en pantalla chica se ven filas al abrir.
- **Inicio:** «La semana día por día» y «Stock por acabarse» van lado a lado si caben (FlowPane con tarjetas de 30em,
  alineadas arriba); si no, uno bajo el otro.
- ✅ Aprobado por Sonnet (`contexto/revisiones/v101-G4a/`). Sus notas van en G4b.

*Hecho (G4b · limpieza):*
- Se quitaron `ProximamenteSeccion` y el campo `llegaEn` de `Seccion`: todas las secciones existen y el `switch` de
  `PanelAdministradorController` es exhaustivo.
- Se quitó el import duplicado de `CajaController`. `botonCobrar` conserva su `fx:id` sin campo, a propósito: lo
  usan las pruebas de pantalla, y queda comentado en el FXML.
- **Fechas fijas en `VistasTest`:**
  - `Contenedor.usarRelojDePrueba` y `Contenedor.reloj()`;
  - la prueba usa martes 1 de diciembre de 2026 a las 11:00, con un reloj que avanza, así siguen funcionando los
    bloqueos y los respaldos;
  - el login y el nombre sugerido del Excel de errores usan ese reloj.
- **`mvnw`:** wrapper de Maven 3.9.9 con la suma SHA-256 de la distribución, ya verificada contra el SHA-512 oficial.
- `docs/DISENO.md` queda aprobado y al día con la 1.0.1.
- **Notas de Sonnet en G4a:**
  - «Mostrar» sin la carga doble (bandera `llenando` también en la búsqueda);
  - el texto vacío ya no habla de casillas;
  - Inventario menciona lo agotado;
  - un nombre de archivo largo en Importar se acorta, con el nombre completo al pasar el ratón.
- ✅ Aprobado por Sonnet (`contexto/revisiones/v101-G4b/`).

*Hecho (G4c · lanzamiento):*
- **Versión 1.0.1** en `pom.xml`. Los comentarios de los empaquetadores ya dicen `.okzo/datos`.
- **`.github/workflows/pruebas.yml`:**
  - corre `./mvnw -B test` con pantalla virtual (`xvfb-run`, 1920×1080) y la letra Noto Sans (`fonts-noto-core`),
    para medir los recortes igual que en las tiendas;
  - sube las capturas como artefacto, también si algo falla;
  - corre en cada push (salvo main/master) y en cada pull request.
- **`lanzamiento.yml`:**
  - primero llama a `pruebas.yml` con la etiqueta, y Linux y Windows esperan a que pase (`needs: pruebas`);
  - cada empaquetado prueba que su portable arranque;
  - `publicar` necesita los dos: si algo falla, no se publica nada.
- **Prueba de arranque del paquete (`--comprobar-arranque=<archivo>` en `MainApp`):**
  - abre OKZO con su Java incluido en una carpeta de datos nueva (`JAVA_TOOL_OPTIONS=-Duser.home=<temporal>`; ojo:
    cambiar `HOME` no basta, Java toma la carpeta del usuario del sistema);
  - a los 2 s escribe la pantalla que quedó y cierra: «OK CONFIGURACION_INICIAL» sale con código 0; cualquier otra
    pantalla (aviso de arranque, recuperación) escribe FALLA y sale con 2;
  - **si ya existe `~/.okzo` no arranca** (FALLA, código 3): la prueba nunca traslada ni migra los datos de una
    tienda;
  - `Navegador.mostrada()` dice qué pantalla completa se mostró al último.
- **README y `empaquetado/NOTAS.md`** (las notas del Release):
  - qué hay de nuevo;
  - dónde quedan los datos;
  - respaldo a USB fuera de la computadora;
  - restaurar;
  - cómo volver a la 1.0.0 con el respaldo «antes-de-actualizar» (esquema 8), renombrando `.okzo`;
  - que no imprime tickets (el folio se ve en «Ventas del turno»);
  - el wrapper `./mvnw`.
- **Notas de Sonnet (r1):**
  - los respaldos «antes-de-actualizar» ya no rotan, porque son la única copia que abre la versión anterior; solo rotan
    los de corte (30);
  - la prueba de arranque también se niega con `-Dokzo.db`;
  - `timeout-minutes` en los flujos;
  - la etiqueta debe coincidir con la versión del `pom.xml`.
- ✅ Aprobado por Sonnet en la r2 (`contexto/revisiones/v101-G4c/`).

*Cierre de la 1.0.1 (2026-12-07):*
- **Codex, ronda 1 de G3a–G4c:**
  - Astra aprobó G3a; las demás revisiones pidieron cambios;
  - todo se corrigió en `06bdd55` y `c5be967`; las respuestas, punto por punto, están en cada `respuesta-r1.md`;
  - Sonnet aprobó esas correcciones (`contexto/revisiones/v101-codex-r1-sonnet.md`).
- **Decisión del dueño:** cerrar la versión **sin la ronda 2 de Codex ni la auditoría final** («avancemos sin Codex,
  ya estamos por finalizar»), porque la cuota de Codex se agotó. Queda como excepción al flujo de
  `06-flujo-revision.md`.
- **Respaldo de esa decisión:**
  - 400 pruebas en local y en GitHub, con pantalla virtual;
  - la prueba de arranque del paquete Linux;
  - la revisión de código de Sonnet.


### Decisiones técnicas (G1a · arranque seguro)
- Paquete `core/datos`: `CarpetaDatos` (rutas, permisos 700/600, sincronizar archivo y carpeta), `CandadoInstancia`
  (`FileChannel.tryLock` sobre `okzo.lock`), `InspectorBase` (revisión de solo lectura: `quick_check`, versión,
  marcas), `Traslado` (pasos 1–5, marcas, deshacer, apartar) y `Arranque` (las cinco reglas). `app/PuestaEnMarcha`
  los ordena antes de `Contenedor.inicializar`; `MainApp` solo arma la ventana.
- El bloqueo exclusivo del traslado: `journal_mode=DELETE` (falla si otra conexión WAL está abierta) +
  `locking_mode=EXCLUSIVE` + una escritura real (`PRAGMA user_version` con su mismo valor). Probado: una conexión como
  la de la 1.0.0 recibe error mientras dura.
- Antes de cualquier regla, si una base está bloqueada (OCUPADA), sin permiso de lectura (SIN_ACCESO) o es de una
  versión más nueva, no se mueve, marca ni borra nada. `InspectorBase` distingue esos estados de una base dañada y
  dice si la base tiene las tablas de su versión (`completa`); la versión se compara primero.
- Una base vigente **vacía** solo se acepta con la marca `datos/base-nueva` (instalación nueva o empezar de cero); se
  borra al abrirla por la ruta normal (`Arranque.baseAbierta`). Truncada o sin sus tablas: recuperación (DANADA).
- Nada se borra por duda: un temporal de un intento anterior se aparta (carpeta `okzo-traslado-incompleto-<fecha>/`) **antes** de
  escribir el identificador nuevo; si es una copia completa de **otro** traslado, recuperación sin tocar nada.
- **Apartar = copiar a una carpeta propia, sincronizar y después borrar.** La carpeta `<prefijo>-<fecha>/` se crea en
  exclusiva para el intento (nada dentro es ajeno); base y WAL se copian ahí y se sincronizan; solo entonces se borra
  el original (SHM, WAL, base). El registro `apartado-en-curso` (escrito de forma atómica) guarda fase, origen, carpeta
  y tamaños de base y WAL. Interrumpido *copiando*: el original sigue intacto; se quitan las copias y la carpeta (si
  tiene algo más, se detiene). Interrumpido *borrando*: solo si la copia tiene base y WAL con los tamaños anotados se
  termina de borrar; si no, se detiene sin borrar. Nunca se separa una base de su WAL, así que resolverlo al arrancar
  es seguro antes de revisar versiones. Registro ilegible: aviso, sin tocar nada. Antes de tocar un archivo se valida
  todo el registro: el destino debe tener la forma `okzo-<prefijo>-<fecha>[-n]` y ser una carpeta real (no un enlace
  ni una unión de NTFS: su ruta real debe ser exactamente `datos/<nombre>`; ni la carpeta de datos, ni el original), el tamaño de la base ≥ 0 y el del WAL ≥ −1 (−1 = no había), y las copias
  deben ser archivos regulares.
- El temporal del traslado pasa las mismas revisiones (bloqueo, acceso, versión) antes de apartarlo.
- `completa` = tiene todas las tablas que crean las migraciones hasta su versión (`Migraciones.tablasEsperadas`, leído
  de los propios scripts; una prueba lo compara con una base recién migrada). La marca `traslado` no exime: una base
  vieja ya trasladada colocada como vigente no se abre. Se exige a la vigente, a la vieja sin marca que se traslada y
  a la copia antes de publicarla. Con una
  versión más nueva, el inspector no consulta tablas: solo informa la versión.
- Una vieja bloqueada o sin acceso solo detiene el arranque si hace falta para decidir (sin vigente sana o con
  traslado en curso).
- Sincronizar una carpeta falla de verdad fuera de Windows: si no se confirmó, el paso siguiente (la marca) no se da.
- La copia del traslado se verifica con `integrity_check`; al arrancar basta `quick_check`.
- Marcar una base sin jefe vuelve a comprobar, ya con el bloqueo exclusivo, que siga sin jefe y sea de la 1.0.0; si no
  tiene `version_esquema`, se le pone 8 en la misma transacción.
- Ocupada, sin acceso, versión más nueva, ya abierta o carpeta que falla: **pantalla de aviso** con el tema de la
  tienda (`login/aviso-arranque.fxml`, única acción «Salir de OKZO»), sin rutas en el texto. Base dañada, faltante con
  rastro o traslado inconsistente: pantalla **Recuperación** (`login/recuperacion.fxml`). En G1a ofrece empezar de cero
  (escribiendo «EMPEZAR DE CERO»: la base actual se aparta en la carpeta `okzo-apartada-<fecha>/`) o salir; G1c agrega
  restaurar un respaldo.
- `-Dokzo.db` (pruebas) usa esa ruta sin traslado, con su candado en `<ruta>.lock`.
- Otra base con datos de una versión anterior: aviso en Inicio del jefe (`Contenedor.otraBaseAnterior`) y una sola
  línea en `restauraciones.log`.

### Subsecciones de G1 (orden de trabajo)
G1 se revisa en cuatro partes: **G1a** arranque seguro ✅ · **G1b** respaldos (G1.4) ✅ · **G1c** restauración (G1.5, V9
con id de tienda y folio mínimo, «Restaurar un respaldo» en la recuperación y en la configuración inicial) ✅ · **G1d**
cerrar la ventana pausa la venta (G1.2) y cambiar PIN o contraseña cierra sesiones (G1.7) ✅. **G1 completo.**

### Decisiones técnicas (G1b · respaldos)
- `RespaldoService` (en `Contenedor.respaldos()`); carpeta `~/.okzo/respaldos/` (con `-Dokzo.db`, `respaldos/` junto a
  la base). Nombre `okzo-respaldo-<fecha>[-n]-<tipo>.db`, tipo `antes-de-actualizar`, `corte` o `manual`.
- **Copia:** temporal oculto `.okzo-respaldo-<uuid>.tmp` creado en exclusiva y ya 600 antes de escribir; `VACUUM INTO`;
  verificación con `integrity_check`, tablas completas de su versión y la versión esperada; sincronizar el archivo.
- **Publicar sin sobrescribir nunca**, solo con operaciones que el sistema garantiza: un enlace duro (atómico, falla si
  el nombre existe); en Windows sin enlaces duros (memoria FAT), mover sin reemplazar (`MoveFileEx` sin
  `REPLACE_EXISTING`: un solo paso, falla si el nombre existe). En otro sistema sin enlaces duros (memoria FAT en Linux)
  no hay garantía: **no se guarda ahí** (se prueba con un enlace de un temporal vacío antes de copiar y antes de pedir
  confirmar la privacidad; solo cuenta como «sin enlaces» un fallo genérico del sistema de archivos, no la falta de
  permiso o de carpeta); se explica y se sugiere «Respaldar ahora» en la carpeta de OKZO y copiar el
  archivo a la memoria (como la exportación a Excel). Luego se sincroniza la carpeta; si esa sincronización falla, se
  quita lo publicado y se reporta el fallo. Al crear `respaldos/` se sincroniza su carpeta padre.
- **Confirmación:** un respaldo cuenta como confirmado solo cuando queda anotado en bitácora (`RESPALDO`) al terminar,
  con su archivo y el registro de bitácora más reciente que contiene la copia («<archivo> (incluye hasta el registro
  N)», N leído de la copia ya verificada). El respaldo previo a actualizar se anota en cuanto la base migró. Solo lo
  confirmado vale: «Último respaldo correcto» es el último anotado; la rotación cuenta (y borra) solo automáticos
  confirmados, primero se anota y luego se rota. Un archivo sin confirmar (falló su publicación y también quitarlo, o
  falló su constancia) ni cuenta ni desplaza a uno confirmado, y la rotación no lo borra. Un nombre que ya tuvo
  constancia no se reutiliza aunque su archivo ya se haya rotado (p. ej. si el reloj vuelve atrás): una copia nueva
  nunca hereda la constancia de otra.
- **Limpieza:** la rotación borra los temporales ocultos de más de un día (intentos que se cortaron).
  El orden de la rotación es la fecha del nombre (si el reloj de la computadora retrocede, puede borrar antes uno
  reciente: limitación documentada).
- **Antes de actualizar:** en `PuestaEnMarcha.abrir`, antes de `Contenedor.inicializar` (que migra), si la versión de
  la base es menor que la última se copia con una conexión de **solo lectura** (no cambia la base). Si no se puede, o
  si la base no se puede revisar en ese momento (bloqueada, sin acceso, ilegible), no se migra: aviso de arranque «No
  se pudo respaldar antes de actualizar» (no se cambió nada). Solo se sigue sin copia si la base no existe, está vacía
  (instalación nueva) o ya está al día.
- **Tras el corte:** Caja lo lanza en segundo plano al cerrar el turno (sin pedir jefe; queda en bitácora). El estado
  «corte sin respaldo» sale de la bitácora, no de la pantalla: el último `CORTE_CAJA` está cubierto si **algún**
  respaldo confirmado después de él contiene su registro (se toma el mayor N; una confirmación tardía de una copia más
  vieja no reabre el aviso); un respaldo anterior, uno cuya copia empezó antes del corte o un intento fallido no lo
  cubren. Lo ve también el siguiente cajero o quien abra OKZO después. Mientras corre, una franja fija bajo el escaneo
  dice «Guardando el respaldo del último corte…» (gris); si falla, «El respaldo del último corte quedó pendiente…»
  (rojo) con «Reintentar respaldo», que se alcanza con Tab desde el escaneo y se activa con Enter o Espacio; al salir
  bien, el foco vuelve al escaneo. Si el archivo quedó pero falló anotarlo, la franja lo dice («…se guardó, pero no se
  pudo anotar en el registro. Pulsa «Reintentar respaldo»; si sigue, avisa al jefe.») y deja reintentar: el fallo de
  anotar puede ser pasajero y reintentar vuelve a copiar y anotar. Esa distinción vive en memoria; tras reiniciar se
  ve el aviso general, cuya acción es la misma. El aviso «sin constancia» solo sale si el servicio comprobó que esa
  copia contiene el último corte. Si al terminar no se puede leer la bitácora, la franja no se oculta ni atribuye la
  copia a ningún corte: muestra el aviso general con «Reintentar respaldo» (el servicio recuerda en memoria que terminó
  un intento, así ninguna Caja, tampoco la del siguiente cajero, se queda en «Guardando…»). Copiar, anotar y fijar ese
  resultado van juntos y en orden: una copia vieja nunca termina después de una nueva.
- **Rotación:** solo tras confirmar uno correcto; quedan los 30 respaldos de corte confirmados más recientes. Los manuales y los de antes de actualizar no rotan (G4c).
- **Manual (solo jefe), Configuración → Respaldos:** «Respaldar ahora» (carpeta de OKZO) y «Respaldar en otra
  carpeta…». Muestra el último respaldo correcto (el último confirmado en bitácora, con tipo y carpeta) y la
  advertencia de guardarlo en un lugar seguro y fuera de la computadora. Bitácora: `RESPALDO_INTENTO` «Iniciado»
  **antes** de copiar (si no se puede anotar, no se copia) y `RESPALDO` al terminar; si el final no se puede anotar, el
  jefe lo sabe («Ojo: no se pudo anotar el final…»); fallidos y cancelados quedan como `RESPALDO_INTENTO`.
- **Sesión:** el respaldo manual corre ligado a la sesión que lo pidió y se publica dentro de `Sesion.siSigueVigente`
  revalidando que sea un jefe activo; si la sesión se cerró durante la copia, se borra el temporal y no se guarda nada
  (como la exportación a Excel). Si el jefe cambia de sección mientras se guarda, el resultado se conserva y se ve al
  volver a Configuración.
- **Destino que no protege el archivo:** se comprueban los permisos **reales** del temporal recién creado: en Linux sus
  permisos POSIX (una memoria FAT ignora el 600 aunque Java ofrezca la vista); en Windows su ACL (solo es privado si
  ninguna entrada que permita leer es de alguien distinto al dueño, SYSTEM o Administradores). Si no se puede
  comprobar, no es privado. Si no es privado, se borra el temporal sin escribir datos y se pide confirmar («Guardar de
  todos modos»), explicando que el archivo lleva los datos de la tienda y los hashes de PIN y contraseñas.

### Decisiones técnicas (G1c · restauración)
- **Migraciones de la 1.0.1:** V9 solo trae lo de la restauración (`tienda.identificador` y `tienda.folio_minimo`); el
  nombre normalizado de G2 va en V10 y los permisos de G3 en V11 (una migración por sección).
- **V9:** `identificador` (32 hex al azar) lo recibe la tienda existente al migrar y la nueva al registrarse (disparador
  `tienda_identificador_alta`). `folio_minimo` (≥ 1, por omisión 1): el siguiente folio es el mayor entre el último + 1
  y este mínimo (`VentaDAOSQLite.siguienteFolio`).
- **`RestauracionService.preparar`:** revisa el archivo de solo lectura (no existe, bloqueado o sin acceso, versión más
  nueva, dañado o sin tablas, base vieja ya trasladada o vacía: mensaje claro); lo copia con `VACUUM INTO` (conexión de
  solo lectura, así incluye su WAL sin escribir en él) a `.okzo-restauracion-<uuid>.tmp` junto a la base, creado ya
  600; lo verifica (`integrity_check`, tablas y la misma versión), lo migra ahí y lee el resumen (tienda, último
  movimiento = la fecha más reciente entre ventas, devoluciones, inventario, turnos y bitácora; último folio; turno
  abierto). Exige una tienda configurada y al menos un jefe activo. Si
  la versión original es < 9, la copia es «sin identificador» (el que le pone la migración es provisional). Al
  terminar deja la copia en un solo archivo (diario DELETE). Cualquier fallo borra el temporal.
- **Confirmar:** desde Configuración (`confirmarComoJefe`) el jefe en sesión escribe su contraseña
  (`AuthService.autenticar`: cuenta intentos y bloquea igual que el login), no puede haber turno abierto, y antes de
  seguir se guarda un respaldo `antes-de-restaurar` de la base actual (no rota; si falla, no se sigue). Desde la
  configuración inicial o la recuperación (`confirmarConJefeDeLaCopia`) se autentica un jefe activo **de la copia**
  (nombre sin distinguir mayúsculas ni espacios de más + BCrypt) con el mismo bloqueo que el login (5 fallos → 30 s),
  contado en memoria por tienda de la copia y nombre (sobrevive a volver a abrir la pantalla; la copia no se toca antes
  de confirmar); con base abierta, solo si la tienda no está configurada (si lo está, se restaura desde
  Configuración). Una sola confirmación a la vez por copia. Si falla al dejarla lista, la copia se descarta y hay que
  elegirla otra vez (nunca se ajusta dos veces). La constancia en la bitácora actual va después de dejarla pendiente.
- **Tienda:** con base vigente (Configuración), una copia con otro identificador se rechaza. Una copia sin
  identificador pide escribir el nombre de **esta** tienda (la vigente; sin vigente, el de la copia) y recibe el
  identificador de la vigente (sin vigente conserva el nuevo). Si el nombre de la copia es otro, el texto lo señala
  («su tienda se llama «X», no «Y»») y solo se acepta escribiendo «Y».
- **Folios:** con base reemplazada, mínimo = mayor(último de la copia, mínimo de la copia − 1, último de la vigente,
  mínimo de la vigente − 1) + 1. Sin ella (configuración inicial o recuperación): serie siguiente,
  `(último / 1 000 000 + 1) × 1 000 000 + 1`, donde «último» ya cuenta el mínimo de la copia **y las series ya
  reservadas en esta computadora**: cada restauración anota su mínimo en `folios-reservados` (junto a la base, fuera
  de ella, de un paso y sincronizado, antes de dejarla pendiente; si no se puede, no se restaura). Así, recuperar dos
  veces el mismo respaldo pasa a 2000001. Solo una computadora sin esa carpeta (nueva) depende de la serie. Se anota en la bitácora de
  la copia (`RESTAURACION`, con «serie nueva» cuando aplica) y en la de la base actual («Preparada…»).
- **Pendiente e instalación (`core/datos/Restauracion`):** todo vive en una **carpeta privada de cada base**, junto a
  ella y en el mismo sistema de archivos: `.okzo.db.restauracion/` (con el nombre completo de la base, así `caja` y
  `caja.db` no se confunden). Ahí se preparan los temporales (`preparando-<uuid>.tmp`), la copia se mueve (atómico) a
  `pendiente.db` y después se publica la `marca`, que anota también el **destino** (ruta completa y real de la base, en Base64 para compararla exacta) y
  se comprueba antes de instalar: una carpeta de restauración copiada junto a otra base, aunque se llame igual, no
  instala nada. La carpeta privada solo se usa si es un directorio real (sin seguir enlaces ni uniones de NTFS) cuya
  ruta real es la esperada; si no, no se prepara, no se limpia y no se instala nada. La limpieza solo toca esa carpeta
  y esos nombres: nunca un archivo vecino (temporal sincronizado + movimiento atómico)
  con el detalle y la **huella SHA-256** de la copia. Sin marca, una copia pendiente es de una preparación cortada y se
  borra. Al arrancar (`Arranque.preparar`, tras `completarApartado` y antes de decidir; con `-Dokzo.db`,
  `PuestaEnMarcha` hace lo mismo junto a la base):
  1. Se borran los temporales de preparaciones sin confirmar de esa base (`preparando-*` en su carpeta privada).
  2. Se verifica la copia: misma huella, con datos, completa, esquema entre V9 y el conocido, con tienda y con jefe
     activo, y la marca es de esta base. Si no pasa, se aparta junto a la base como
     `okzo.db.restauracion-fallida-<fecha>.db` (visible, para revisarla), se anota, se quita la marca y se sigue con
     la base vigente (o la recuperación) con un aviso.
  3. Una sola inspección de la base actual decide. Si está ocupada, sin acceso o es de una versión más nueva, o no se
     puede tomar en exclusiva
     (`Traslado.abrirExclusiva`: también la detecta abierta en WAL por otro programa), la restauración se **aplaza**:
     no se toca nada, **la base no se abre** y el arranque muestra el aviso de ocupada / sin acceso / versión nueva,
     diciendo que el respaldo sigue esperando.
  4. Con la base tomada (`BEGIN EXCLUSIVE`, ya sin WAL) se guarda una copia completa en
     `okzo-reemplazada-<fecha>/` (la carpeta se anota en la marca antes de copiar: fase `apartando`, luego
     `instalando`; antes de `instalando` se sincronizan la carpeta apartada y la de la base, y si falla no se reemplaza)
     y la restaurada **reemplaza** a la base de un paso (`ATOMIC_MOVE` + reemplazo): la base nunca se
     borra antes, así que siempre está la anterior o la restaurada. La base se lee por un canal que se cierra
     **después** del reemplazo (en Linux, cerrar cualquier descriptor del archivo suelta los bloqueos POSIX de todo el
     proceso, también los de SQLite). En Linux se reemplaza con la base aún tomada; en Windows (no se puede reemplazar
     un archivo abierto) justo al soltarla; el candado de instancia impide a otra ventana de OKZO usarla en ese
     instante. Una base dañada (ilegible) se guarda tal cual, con su `-wal`, `-shm` y `-journal`. Un diario suelto
     (`-wal`, `-shm` o `-journal`) se renombra `.suelto-<fecha>` antes de reemplazar: nunca se le pega a la
     restaurada. Un error al cerrar después de reemplazar no cambia el resultado.
  5. Se aparta la marca de un traslado en curso y queda el rastro de la 1.0.1 (`alInstalar`); se anota en
     `restauraciones.log` (si no se puede, no detiene el arranque) y al final se quita la marca.
  Interrumpido en cualquier paso, el siguiente arranque sigue desde la fase anotada. Sin copia pendiente, solo se da
  por instalada si la base vigente tiene la huella anotada; si no, se dice que no se instaló. Los nombres de la marca
  se validan (nombre simple con el prefijo esperado). El login (o la recuperación) avisa una vez, en su propia
  etiqueta, cómo terminó: con la carpeta de la base anterior solo si la había. Si la tienda quedó sin configurar (se
  había elegido desde la configuración inicial), el aviso sale ahí, junto a «Restaurar un respaldo…».
- **Pantalla** `login/restaurar-respaldo.fxml` (pantalla completa, como la recuperación; el paisaje con la apariencia
  del jefe en sesión o, sin sesión, la de la tienda): 1) elegir de la lista de respaldos de OKZO (fecha con segundos,
  tipo y «(copia n)» si hubo otro en el mismo segundo; altura en `em`; vacía, solo «Buscar otro archivo…» como acción
  principal) o «Buscar otro archivo…» (`Archivos.abrirRespaldo`, filtro `.db`); 2) revisar el
  resumen y la advertencia de lo que se pierde, escribir el nombre de la tienda si hace falta y confirmar (contraseña
  del jefe en sesión, o nombre y contraseña de un jefe de la copia) con «Restaurar y cerrar OKZO»; 3) «El respaldo quedó
  listo» con «Cerrar OKZO». Mientras trabaja no acepta otra acción (ni Enter) y la contraseña se borra al enviarla.
  «Volver» descarta la copia preparada y regresa a donde se entró: desde Configuración, al mismo panel que quedó en
  espera (`Navegador.abrirSobrePanel` / `volverAlPanel`, como el asistente de apariencia) con el foco en «Restaurar un
  respaldo…»; o a la configuración inicial o la recuperación. Entradas: Configuración → Respaldos («Restaurar un respaldo…»), la tarjeta
  «¿Ya usabas OKZO?» de la configuración inicial y la tarjeta «Restaurar un respaldo» de la recuperación.
