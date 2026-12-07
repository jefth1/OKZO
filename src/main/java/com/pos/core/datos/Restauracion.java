package com.pos.core.datos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Restauración pendiente (1.0.1 · G1c): la copia ya preparada espera junto a la base hasta el siguiente arranque, y se
 * instala con el candado de OKZO tomado y antes de conectar.
 *
 * <p>Archivos junto a la base: {@code restauracion-pendiente.db} (la copia, en un solo archivo) y
 * {@code restauracion-pendiente} (la marca, con el detalle para el registro). La marca se escribe al final: sin ella,
 * la copia es de una preparación que se cortó y se borra.
 *
 * <p>Instalar = apartar la base actual (copiar a {@code okzo-reemplazada-<fecha>/} con su WAL, sincronizar y después
 * borrar: {@link Traslado#apartar}), mover la copia a su lugar (atómico) y sincronizar la carpeta. Si se interrumpe,
 * el siguiente arranque sigue donde quedó: la base anterior queda en su carpeta apartada, nunca se pierde.
 */
public final class Restauracion {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Lo que se instaló: el detalle anotado y dónde quedó la base anterior (null si no había). */
    public record Instalada(String detalle, Path baseAnterior) {
    }

    private Restauracion() {
    }

    static Path pendiente(Path base) {
        return base.resolveSibling("restauracion-pendiente.db");
    }

    static Path marca(Path base) {
        return base.resolveSibling("restauracion-pendiente");
    }

    /**
     * Deja la copia preparada como restauración pendiente.
     *
     * @param temporal copia preparada (en la misma carpeta que la base, en un solo archivo)
     * @param detalle  qué se restaura (va al registro de restauraciones al instalar)
     */
    public static void fijarPendiente(Path temporal, Path base, String detalle) throws IOException {
        Path carpeta = base.toAbsolutePath().getParent();
        Files.move(temporal, pendiente(base), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        CarpetaDatos.sincronizarCarpeta(carpeta);
        // La marca se escribe completa y sincronizada en un temporal y después se publica de un paso
        Path temporalMarca = carpeta.resolve(".restauracion-pendiente.tmp");
        Files.writeString(temporalMarca, detalle.replace('\n', ' '), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        Files.move(temporalMarca, marca(base), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        CarpetaDatos.sincronizarCarpeta(carpeta);
    }

    /**
     * Si hay una restauración pendiente, la instala. Llamar con el candado tomado, después de
     * {@link Traslado#completarApartado} y antes de abrir la base.
     *
     * @param registro       registro de restauraciones (fuera de la base)
     * @param versionConocida versión de esquema que conoce esta versión de OKZO
     * @return lo instalado, o vacío si no había nada pendiente
     * @throws IOException si la copia pendiente no pasa la verificación (no se toca nada) o falla un paso (se
     *                     reintenta al abrir otra vez)
     */
    public static Optional<Instalada> instalarSiHay(Path base, Traslado traslado, Path registro, int versionConocida)
            throws IOException {
        Path marca = marca(base);
        Path pendiente = pendiente(base);
        Path carpeta = base.toAbsolutePath().getParent();
        if (!Files.exists(marca)) {
            if (Files.deleteIfExists(pendiente)) { // preparación cortada antes de confirmar: no es una restauración
                CarpetaDatos.sincronizarCarpeta(carpeta);
            }
            return Optional.empty();
        }
        String detalle = Files.readString(marca, StandardCharsets.UTF_8).strip();
        Path anterior = null;
        if (Files.exists(pendiente)) {
            InspectorBase.Info info = InspectorBase.inspeccionarCompleta(pendiente);
            if (!info.legible() || !info.completa() || info.version() > versionConocida) {
                throw new IOException("La restauración pendiente no pasó la verificación: no se instaló.");
            }
            if (Files.exists(base)) {
                anterior = traslado.apartar(base, "okzo-reemplazada");
            } else {
                apartarSueltos(base);
            }
            Files.move(pendiente, base, StandardCopyOption.ATOMIC_MOVE);
            CarpetaDatos.sincronizarCarpeta(carpeta);
        }
        // Ya instalada (ahora o en un arranque que se cortó después de mover): se anota y se quita la marca
        anotar(registro, detalle + (anterior == null ? "" : " · base anterior en " + anterior.getFileName()));
        Files.delete(marca);
        CarpetaDatos.sincronizarCarpeta(carpeta);
        return Optional.of(new Instalada(detalle, anterior));
    }

    /**
     * Sin base, un {@code -wal} o {@code -shm} que hubiera quedado suelto se le pegaría a la copia nueva: se renombran
     * (no se borran) para que SQLite no los use.
     */
    private static void apartarSueltos(Path base) throws IOException {
        String sufijo = ".suelto-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        boolean alguno = false;
        for (String extra : new String[] {"-wal", "-shm"}) {
            Path suelto = Path.of(base + extra);
            if (Files.exists(suelto)) {
                Files.move(suelto, Path.of(suelto + sufijo));
                alguno = true;
            }
        }
        if (alguno) {
            CarpetaDatos.sincronizarCarpeta(base.toAbsolutePath().getParent());
        }
    }

    /** Una línea en el registro de restauraciones (fuera de la base), sincronizada. */
    private static void anotar(Path registro, String texto) throws IOException {
        Files.createDirectories(registro.toAbsolutePath().getParent());
        Files.writeString(registro, LocalDateTime.now().format(FECHA) + " · Restauración instalada: " + texto
                        + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.APPEND, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        CarpetaDatos.privado(registro);
    }
}
