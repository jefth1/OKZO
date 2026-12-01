package com.pos.app;

/**
 * Arranque para VS Code (botón "Run").
 *
 * <p>JavaFX se niega a iniciar si la clase con {@code main} extiende {@code Application}
 * y JavaFX está en el classpath. Esta clase intermedia evita ese error.
 * Con Maven ({@code mvn javafx:run}) no hace falta.
 */
public final class Lanzador {

    private Lanzador() {
    }

    public static void main(String[] args) {
        MainApp.main(args);
    }
}
