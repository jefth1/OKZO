## OKZO · Punto de venta

Cada archivo trae **todo lo necesario para funcionar** (incluye su propio Java): no hay que instalar nada más.

### Descargas

| Sistema | Archivo | Cómo usarlo |
|---|---|---|
| **Windows** (recomendado) | `OKZO-…-windows-instalador.exe` | Doble clic e instalar. Queda en el menú Inicio y en el escritorio. No pide permisos de administrador. |
| Windows (sin instalar) | `OKZO-…-windows-portable.zip` | Descomprimir y abrir `OKZO\OKZO.exe`. |
| **Ubuntu / Debian / Mint** | `okzo_…_amd64.deb` | Doble clic (o `sudo apt install ./okzo_…_amd64.deb`). Queda en el menú de aplicaciones. |
| Cualquier Linux | `OKZO-…-linux.tar.gz` | `tar -xzf OKZO-…-linux.tar.gz` y abrir `OKZO/bin/OKZO`. |

### Primer arranque

OKZO empieza **vacío, sin jefe ni trabajadores**. La primera vez pide la configuración inicial: nombre de la
tienda y la cuenta del jefe. Después, el jefe da de alta a los trabajadores, productos e inventario.

Los datos se guardan en el equipo, en la carpeta `.okzo` del usuario
(Windows: `C:\Users\<usuario>\.okzo\okzo.db` · Linux: `~/.okzo/okzo.db`).
Respalda esa carpeta. Al instalar una versión nueva, los datos se conservan.

> Windows puede mostrar «Windows protegió su PC» porque el instalador no está firmado: elige
> **Más información → Ejecutar de todas formas**.

Pendiente en esta versión: impresión de tickets.
