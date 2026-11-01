package com.running.ui;

import java.awt.Component;
import javax.swing.JOptionPane;

/** Diálogos comunes de las pestañas. */
final class Avisos {

    private Avisos() {}

    /** Muestra el motivo de un error; quien llama no cambia nada. */
    static void error(Component padre, String titulo, Throwable e) {
        String mensaje = e.getMessage() == null || e.getMessage().isBlank() ? e.getClass().getSimpleName() : e.getMessage();
        JOptionPane.showMessageDialog(padre, mensaje, titulo, JOptionPane.ERROR_MESSAGE);
    }

    static void info(Component padre, String titulo, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, titulo, JOptionPane.INFORMATION_MESSAGE);
    }

    static boolean confirmar(Component padre, String titulo, String mensaje) {
        return JOptionPane.showConfirmDialog(padre, mensaje, titulo, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
    }
}
