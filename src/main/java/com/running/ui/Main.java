package com.running.ui;

import javax.swing.SwingUtilities;

/** Arranque del programa: aplica el estilo y abre la ventana principal. */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Estilo.instalar();
            VentanaPrincipal.iniciar();
        });
    }
}
