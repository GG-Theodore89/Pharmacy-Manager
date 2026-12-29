package com.pharmacie;

/**
 * Point d'entrée non-JavaFX permettant le lancement fiable de l'application
 * depuis le classpath dans les packages {@code jpackage}.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
