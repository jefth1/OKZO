# Revisión de código · 1.0.1 · G1c · ronda 6 (Claude Sonnet, verificación)

Revisé `privadaSegura`, `destinoDe`, su uso en `nuevoTemporal`/`fijarPendiente`/`instalarSiHay`, y `nuevaCarpeta`/`guardarAparte`.
Solo lectura.

## Sol r5 resuelto
1. **Carpeta privada como enlace.** `privadaSegura` usa `NOFOLLOW_LINKS` y exige directorio, no «otro», no enlace simbólico y ruta
   real igual a `<carpeta real de la base>/<nombre>`, el mismo patrón que `Traslado.esCarpetaPropia`. Un enlace colgante también
   cuenta como existente (`exists` con NOFOLLOW) y se rechaza. `crearPrivada` solo corre si no existe nada con ese nombre. Se
   aplica antes de preparar (`nuevoTemporal`), de publicar (`fijarPendiente`) y de limpiar/instalar (`instalarSiHay`, que ante
   una carpeta insegura no limpia ni instala y deja abrir la base normal).
2. **Destino con ruta real.** `destinoDe` = `toRealPath` de la carpeta padre + nombre; se escribe en `fijarPendiente` y se compara
   en `instalarSiHay` (si no coincide, `huella = null` y la copia se aparta como fallida sin tocar la base). Existe aunque la
   base aún no exista porque solo resuelve el padre.
3. **Durabilidad de `okzo-reemplazada-*`.** `nuevaCarpeta` sincroniza la carpeta de la base tras crearla y `guardarAparte`
   vuelve a sincronizarla (junto con la apartada) antes de publicar `instalando`; un fallo lanza `IOException` antes del
   reemplazo, así que la base vigente queda intacta y la restauración sigue pendiente. Esas sincronizaciones abren otros
   inodos, no el de la base, sin efecto sobre los bloqueos POSIX.

## Riesgos nuevos
Ninguno que bloquee. Observación baja, sin cambio requerido: si entre confirmar y reabrir se mueve o renombra la carpeta de datos
(o se llega a ella por otra ruta real), `destino` ya no coincide y la restauración termina `FALLIDA`; la copia queda apartada
como `<base>.restauracion-fallida-…` y la base no se toca, así que es seguro y recuperable.

Veredicto: APROBADO
