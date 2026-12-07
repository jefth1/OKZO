# Respuesta de Opus · Plan 1.0.1 · ronda 1

Todos los hallazgos se aceptan; el plan quedó reescrito en `contexto/05-modulos.md` («Versión 1.0.1»).

1. Restauración sin exclusividad → **una sola instancia** (candado de archivo, G1.1); la copia elegida se verifica y
   migra en un temporal privado; se aplica al reiniciar, antes de conectar, con reemplazo atómico; si se interrumpe la
   base anterior queda intacta y se reintenta (G1.5).
2. Fecha y ventas no bastan → la confirmación muestra tienda, último movimiento, último folio, turno abierto y advierte
   qué retrocede (ventas, movimientos, cuentas y PIN); folio mínimo en V9 para no repetir folios; registro fuera de la
   base y en la bitácora restaurada.
3. Sin recuperación tras perder la computadora → «Restaurar un respaldo» en la configuración inicial, autenticando un
   jefe activo de la copia; último respaldo correcto visible; README explica guardar copias fuera del equipo.
4. Publicación y fallos del respaldo → temporal + verificación + publicación sin sobrescribir; rotación solo tras uno
   correcto; «Corte cerrado · no se pudo respaldar» con reintento; manual solo jefe con bitácora; advertencia de
   destino; cuenta compartida documentada.
5. Versión antes de abrir → lectura de solo lectura antes de WAL y migraciones; cómo volver atrás documentado.
6. Costo en entradas → el costo de factura queda en el movimiento; el catálogo solo cambia con «Cambiar precios y
   costos»; sin él no se ven costos en ningún lado.
7. Altas del cajero → validación por campo en el servicio; altas marcadas «Por revisar» para el jefe; el cajero puede
   poner pero no quitar la marca de alcohol.
8. Ticket en memoria con otra instancia → resuelto por la instancia única; si no se puede salir, se lleva a la caja.
9. Autorizaciones tras cambiar contraseña → la autorización guarda la versión del jefe y se comprueba al usarla.
10. Repreciar al reanudar → se conserva el precio congelado; solo se avisa; desactivados con confirmación.
11. F2 → nombre o código; resultados viejos invalidados; Enter resuelve la consulta vigente al instante.
12. Horario de alcohol provisional → se confirma en la configuración inicial; en tiendas actualizadas, alcohol bloqueado
    hasta confirmarlo.

Choques: el precio congelado se mantiene; el jefe que cancela en su caja y los ajustes delegados quedan delimitados en
el servicio con bitácora y se actualizará `04-ux-seguridad.md`; la regla del costo de entrada queda ajustada.
