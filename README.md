<p align="center"><img src="empaquetado/iconos/okzo.png" width="96" alt="OKZO"></p>

# OKZO · Punto de venta

Punto de venta para tienda de abarrotes, hecho en Java + JavaFX, con base de datos local (SQLite).
Funciona en **Windows y Linux**, sin internet.

## Descargar e instalar

Ve a **[Releases](../../releases/latest)** y descarga el archivo de tu sistema. Cada uno trae todo lo necesario
(incluye su propio Java): no hay que instalar nada más.

| Sistema | Archivo | Cómo usarlo |
|---|---|---|
| **Windows** (recomendado) | `OKZO-…-windows-instalador.exe` | Doble clic e instalar. Queda en el menú Inicio y en el escritorio. No pide administrador. |
| Windows (sin instalar) | `OKZO-…-windows-portable.zip` | Descomprimir y abrir `OKZO\OKZO.exe`. |
| **Ubuntu / Debian / Mint** | `okzo_…_amd64.deb` | Doble clic, o `sudo apt install ./okzo_…_amd64.deb`. |
| Cualquier Linux | `OKZO-…-linux.tar.gz` | `tar -xzf OKZO-…-linux.tar.gz` y abrir `OKZO/bin/OKZO`. |

> Windows puede mostrar «Windows protegió su PC» porque el instalador no está firmado:
> **Más información → Ejecutar de todas formas**.

### Primer arranque

OKZO empieza **vacío: sin jefe ni trabajadores**. La primera vez pide la configuración inicial (nombre de la
tienda, la cuenta del jefe y, si quieres, los cajeros). Después el jefe da de alta productos, inventario,
trabajadores, proveedores y clientes.

Los datos quedan en el equipo, en la carpeta `.okzo` del usuario: `C:\Users\<usuario>\.okzo\datos\okzo.db`
(Windows) o `~/.okzo/datos/okzo.db` (Linux). Al instalar una versión nueva, los datos se conservan.

### Respaldos

- OKZO respalda solo: en cada corte de caja y antes de actualizar a una versión nueva (en `.okzo/respaldos`).
- **Guarda una copia fuera de la computadora.** El jefe entra a **Configuración → Respaldos → «Respaldar ahora»** y
  elige una memoria USB. Hazlo seguido y guarda la USB en un lugar seguro: la copia trae los datos de la tienda.
- Para recuperar una copia: **Configuración → Respaldos → «Restaurar un respaldo»**. En una computadora nueva, desde la
  configuración inicial: «¿Ya usabas OKZO? Restaurar un respaldo».

### Volver a la versión anterior (1.0.0)

La 1.0.1 mueve la base a `.okzo/datos` y deja en la ruta vieja una base vacía que la 1.0.0 no puede usar. Para volver:

1. Cierra OKZO y desinstala la 1.0.1.
2. Cambia el nombre de la carpeta `.okzo` (por ejemplo, a `.okzo-1.0.1`): ahí quedan todos tus datos.
3. Crea una carpeta `.okzo` nueva y copia dentro el archivo `respaldos/okzo-respaldo-…-antes-de-actualizar.db` de la
   carpeta renombrada, con el nombre `okzo.db`. Si hay varios, usa el más antiguo: es el de cuando se pasó de la 1.0.0
   a la 1.0.1. OKZO nunca borra esos archivos.
4. Instala la 1.0.0.

Se pierde lo que se hizo con la 1.0.1 (ventas, entradas, cambios). Una versión anterior nunca abre una base de una
versión más nueva: OKZO lo avisa y no la toca. Para empezar de cero, borra la carpeta `.okzo`.

## Qué hace

- **Inicio de sesión:** jefe con contraseña, cajeros con PIN; apariencia por trabajador (colores, modo claro/oscuro, tamaño de letra).
- **Caja:** venta por código o búsqueda, cobro en efectivo/tarjeta/transferencia, ventas en pausa, devoluciones,
  cancelaciones, apertura y corte de caja, horario y días de ley seca para alcohol.
- **Panel del jefe:** productos, categorías e inventario; usuarios, proveedores, clientes y configuración;
  inicio con indicadores, reportes por periodo y cortes; exportar a Excel e importar inventario desde Excel; el jefe
  también vende en su propia caja.
- **El cajero cuida los productos cuando el jefe no está:** el jefe elige, por cajero, qué puede hacer (ver
  inventario sin costos, registrar entradas, agregar proveedores, dar de alta y editar productos, ajustar existencias,
  cambiar precios). En Caja, «Productos  F5». Lo que da de alta un cajero no se vende hasta que el jefe lo aprueba.
- **Respaldos** automáticos y manuales, y restauración.
- **No imprime tickets** (ni en la 1.0.1): la venta se cobra y se registra igual. El folio de cada venta se ve en
  Caja, en «Ventas del turno».

## Para desarrolladores

Requisitos: JDK 21 o más nuevo (probado con 25). Maven viene incluido (`./mvnw`, Maven 3.9.9).

```bash
./mvnw javafx:run       # abrir la app
./mvnw test             # pruebas (capturas de pantalla en target/capturas/)
empaquetado/empaquetar.sh        # paquete para Linux en target/paquete/
```

En Windows: `.\empaquetado\empaquetar.ps1` (para el instalador `.exe` hace falta WiX Toolset 3.14).

Cada push corre las pruebas en GitHub Actions (`.github/workflows/pruebas.yml`).

**Publicar una versión:** sube una etiqueta. GitHub Actions corre todas las pruebas, construye los instaladores de
Windows y Linux, prueba que cada paquete arranque y, solo si todo pasa, crea el Release:

```bash
git tag v1.0.1 && git push origin v1.0.1
```

La arquitectura, las reglas de negocio y las decisiones de diseño están en [`contexto/`](contexto/).
