package com.running.ui;

import java.awt.Component;
import javax.swing.DefaultCellEditor;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellEditor;

/**
 * Tabla de Swing cuyas celdas se leen y escriben con funciones. La lógica de validar va en quien la usa
 * ({@link Celdas#escribir}); acá solo se muestra el aviso cuando el valor se rechaza.
 */
final class TablaEditable extends JTable {

    interface Celdas {
        int filas();

        /** El valor a mostrar; null deja la celda vacía. */
        Object leer(int fila, int col);

        boolean editable(int fila, int col);

        /** Guarda el valor escrito; devuelve el mensaje de error, o null si se aceptó. */
        String escribir(int fila, int col, String valor);
    }

    private final Runnable alCambiar;
    private final AbstractTableModel modelo;
    private final java.util.Map<Integer, TableCellEditor> editores = new java.util.HashMap<>();

    TablaEditable(String[] columnas, Celdas celdas, Runnable alCambiar) {
        this(new Modelo(columnas, celdas), alCambiar);
    }

    private TablaEditable(Modelo m, Runnable alCambiar) {
        super(m);
        this.modelo = m;
        this.alCambiar = alCambiar;
        m.tabla = this;
        Estilo.ajustarTabla(this);
        setCellSelectionEnabled(true);
    }

    /** Una columna que se edita eligiendo de una lista. */
    void conOpciones(int col, Object[] opciones) {
        editores.put(col, new DefaultCellEditor(new JComboBox<>(opciones)));
    }

    @Override
    public TableCellEditor getCellEditor(int fila, int col) {
        TableCellEditor e = editores.get(convertColumnIndexToModel(col));
        return e != null ? e : super.getCellEditor(fila, col);
    }

    /** Vuelve a leer todo (después de agregar o quitar filas o de un cambio que afecta otras celdas). */
    void refrescar() {
        modelo.fireTableDataChanged();
    }

    /** Termina la edición en curso, si la hay, para que el valor escrito cuente. */
    void confirmarEdicion() {
        if (isEditing()) getCellEditor().stopCellEditing();
    }

    private static final class Modelo extends AbstractTableModel {
        private final String[] columnas;
        private final Celdas celdas;
        TablaEditable tabla;

        Modelo(String[] columnas, Celdas celdas) {
            this.columnas = columnas;
            this.celdas = celdas;
        }

        @Override
        public int getRowCount() {
            return celdas.filas();
        }

        @Override
        public int getColumnCount() {
            return columnas.length;
        }

        @Override
        public String getColumnName(int c) {
            return columnas[c];
        }

        @Override
        public Object getValueAt(int f, int c) {
            Object v = celdas.leer(f, c);
            return v == null ? "" : v;
        }

        @Override
        public boolean isCellEditable(int f, int c) {
            return celdas.editable(f, c);
        }

        @Override
        public void setValueAt(Object v, int f, int c) {
            String error = celdas.escribir(f, c, v.toString().trim());
            if (error != null) {
                Component padre = tabla == null ? null : SwingUtilities.getWindowAncestor(tabla);
                JOptionPane.showMessageDialog(padre, error, "Valor no válido", JOptionPane.WARNING_MESSAGE);
            } else {
                tabla.alCambiar.run();
            }
            fireTableDataChanged();
        }
    }
}
