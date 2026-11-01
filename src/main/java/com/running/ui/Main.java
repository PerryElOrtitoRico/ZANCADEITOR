package com.running.ui;

import javax.swing.SwingUtilities;

/** Arranque del programa: aplica el estilo y abre la ventana principal. */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        Estilo.instalar();
        SwingUtilities.invokeLater(VentanaPrincipal::iniciar);
    }
}
