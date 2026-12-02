package com.running.app.ui;

import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Pantalla de borde a borde: lo que va abajo deja lugar a la barra de gestos y al teclado. */
final class Bordes {

    private Bordes() {}

    /**
     * Agrega abajo de {@code vista} el alto de la barra de gestos o del teclado (el mayor), menos lo que ya ocupa
     * {@code debajo} (la barra de navegación de la app, que se acomoda sola); {@code debajo} puede ser null.
     */
    static void abajo(View vista, View debajo) {
        int base = vista.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(vista, (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            int ocupado = debajo == null ? 0 : debajo.getHeight();
            v.setPadding(i.left, v.getPaddingTop(), i.right, base + Math.max(0, i.bottom - ocupado));
            return insets;
        });
    }
}
