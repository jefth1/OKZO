package com.pos.core.datos;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Una sola ventana de OKZO por computadora. La tienda tiene una sola caja: así el traslado, la restauración, el corte
 * y una venta en memoria no chocan con otra ventana.
 *
 * <p>Es un candado del sistema operativo sobre un archivo: si OKZO se cierra de golpe, el sistema lo suelta solo.
 */
public final class CandadoInstancia implements AutoCloseable {

    private final FileChannel canal;
    private final FileLock candado;

    private CandadoInstancia(FileChannel canal, FileLock candado) {
        this.canal = canal;
        this.candado = candado;
    }

    /**
     * Intenta tomar el candado.
     *
     * @return el candado, o {@code null} si otra ventana de OKZO ya lo tiene
     * @throws IOException si no se puede crear el archivo del candado
     */
    public static CandadoInstancia tomar(Path archivo) throws IOException {
        Path carpeta = archivo.toAbsolutePath().getParent();
        if (carpeta != null) {
            CarpetaDatos.crearPrivada(carpeta);
        }
        FileChannel canal = FileChannel.open(archivo, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            FileLock candado = canal.tryLock();
            if (candado == null) {
                canal.close();
                return null;
            }
            CarpetaDatos.privado(archivo);
            return new CandadoInstancia(canal, candado);
        } catch (OverlappingFileLockException e) {
            canal.close(); // este mismo proceso ya lo tiene (solo pasa en pruebas)
            return null;
        } catch (IOException | RuntimeException e) {
            canal.close();
            throw e;
        }
    }

    @Override
    public void close() throws IOException {
        try {
            candado.release();
        } finally {
            canal.close();
        }
    }
}
