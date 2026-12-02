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

Los datos quedan en el equipo, en `C:\Users\<usuario>\.okzo\okzo.db` (Windows) o `~/.okzo/okzo.db` (Linux).
**Respalda esa carpeta.** Al instalar una versión nueva los datos se conservan; para empezar de cero, borra la
carpeta `.okzo`.

## Qué hace

- **Inicio de sesión:** jefe con contraseña, cajeros con PIN; apariencia por trabajador (colores, modo claro/oscuro, tamaño de letra).
- **Caja:** venta por código o búsqueda, cobro en efectivo/tarjeta/transferencia, ventas en pausa, devoluciones,
  cancelaciones, apertura y corte de caja, horario y días de ley seca para alcohol.
- **Panel del jefe:** productos, categorías e inventario; usuarios, proveedores, clientes y configuración;
  inicio con indicadores, reportes por periodo y cortes; exportar a Excel e importar inventario desde Excel.
- Pendiente: impresión de tickets.

## Para desarrolladores

Requisitos: JDK 21 o más nuevo (probado con 25) y Maven.

```bash
mvn javafx:run          # abrir la app
mvn test                # pruebas (capturas de pantalla en target/capturas/)
empaquetado/empaquetar.sh        # paquete para Linux en target/paquete/
```

En Windows: `.\empaquetado\empaquetar.ps1` (para el instalador `.exe` hace falta WiX Toolset 3.14).

**Publicar una versión:** sube una etiqueta y GitHub Actions construye los instaladores de Windows y Linux y
crea el Release:

```bash
git tag v1.0.1 && git push origin v1.0.1
```

La arquitectura, las reglas de negocio y las decisiones de diseño están en [`contexto/`](contexto/).
