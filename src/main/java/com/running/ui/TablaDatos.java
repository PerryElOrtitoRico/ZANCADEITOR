package com.running.ui;

import java.util.List;

/** Tabla de solo lectura sobre una lista de filas; se actualiza cambiando la lista y llamando a {@code refrescar()}. */
final class TablaDatos {

    private TablaDatos() {}

    static TablaEditable crear(String[] columnas, List<Object[]> filas) {
        return new TablaEditable(columnas, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return filas.size();
            }

            @Override
            public Object leer(int f, int c) {
                return filas.get(f)[c];
            }

            @Override
            public boolean editable(int f, int c) {
                return false;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                return null;
            }
        }, () -> { });
    }
}
