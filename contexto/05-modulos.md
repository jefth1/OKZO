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

### Decisiones técnicas (Sección C: productos, categorías e inventario)
- **Servicios del jefe:** `CategoriaService`, `ProductoService`, `InventarioService`. Todos exigen al jefe
  (`Permisos.exigirJefe`) dentro de la transacción de cada escritura; las lecturas también lo exigen.
- **La existencia nunca se edita en el producto.** La inicial entra como movimiento ENTRADA ("Alta del producto",
  con el costo si lo hay); después solo cambia con entradas, ajustes, ventas y devoluciones.
- **Código de barras** opcional, único en todo el catálogo (también contra desactivados: el mensaje sugiere
  reactivar). Letras, números, guion y punto; hasta 32. En el formulario, el Enter del lector en "Código" pasa
  al nombre (no guarda a medias).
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
- Inicio: saludo y **stock por acabarse** (lo más urgente primero, hasta 8; el resto en Inventario).
- Productos: búsqueda (Enter/↓ pasan a la lista), filtro por categoría, stock bajo y desactivados;
  **Ctrl+N** nuevo, **Enter/doble clic** editar, desactivar con confirmación.
- Categorías: Ctrl+N nueva, Enter renombrar, desactivar con confirmación (dice cuántos productos la conservan).
- Inventario: lista de existencias, **Ctrl+E** entrada, **Ctrl+J** ajuste, historial del producto elegido o
  de todos (fecha, tipo, cantidad con signo, detalle, costo, quién).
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
- **Versión de sesión** (V5 agrega `usuarios.version_sesion`): desactivar o reactivar sube la versión; el login la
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
- **Ganancia estimada:** V6 agrega `venta_lineas.costo_unitario_centavos`, congelado **al cobrar** (si el costo sube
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