package com.running.ui;

import com.running.model.Corredor;
import com.running.model.Zona;
import com.running.model.Zonas;
import com.running.service.calculo.EntradaCorredor;
import com.running.service.datos.CorredorRepo;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

/** Pestaña Corredor: FCU, zonas calculadas con el ritmo de cada una y marcas cargadas a mano. */
final class CorredorPanel extends JPanel {

    private static final class Marca {
        double km;
        int ritmo;

        Marca(double km, int ritmo) {
            this.km = km;
            this.ritmo = ritmo;
        }
    }

    private final CorredorRepo repo;
    private final Consumer<String> estado;

    private int fcu;
    private final Map<Integer, Integer> ritmos = new TreeMap<>();
    private final List<Marca> marcas = new ArrayList<>();

    private final JTextField campoFcu = new JTextField(5);
    private final JLabel avisoFcu = new JLabel(" ");
    private TablaEditable tablaZonas;
    private TablaEditable tablaMarcas;
    private final JButton botonAgregar = new JButton("Agregar marca…");
    private final JButton botonQuitar = new JButton("Quitar marca");
    /** Verdadero si los datos no se pudieron leer: no se edita nada para no pisar lo guardado. */
    private boolean bloqueado;
    private boolean aplicando;

    CorredorPanel(CorredorRepo repo, Consumer<String> estado) {
        super(new BorderLayout(0, 12));
        this.repo = repo;
        this.estado = estado;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        try {
            Corredor c = repo.cargar();
            fcu = c.fcu();
            ritmos.putAll(c.ritmosSegKm());
            c.marcasManual().forEach((km, r) -> marcas.add(new Marca(km, r)));
            ordenarMarcas();
        } catch (Exception e) {
            bloqueado = true;
            JOptionPane.showMessageDialog(this, e.getMessage() + "\n\nLa pestaña queda sin edición para no pisar "
                    + "los datos guardados.", "Error", JOptionPane.ERROR_MESSAGE);
        }
        add(armarFcu(), BorderLayout.NORTH);

        JPanel centro = new JPanel(new GridLayout(2, 1, 0, 12));
        centro.add(armarZonas());
        centro.add(armarMarcas());
        add(centro, BorderLayout.CENTER);
        mostrarFcu();
        if (bloqueado) {
            campoFcu.setEnabled(false);
            botonAgregar.setEnabled(false);
            botonQuitar.setEnabled(false);
            avisoFcu.setText("No se pudieron leer los datos del corredor: edición deshabilitada.");
        }
    }

    // ---- FCU -----------------------------------------------------------------------------------------------

    private JPanel armarFcu() {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fila.add(new JLabel("FCU (frecuencia cardíaca de umbral, lpm):"));
        fila.add(campoFcu);
        avisoFcu.setForeground(Estilo.GRIS);
        fila.add(avisoFcu);
        campoFcu.addActionListener(e -> aplicarFcu());
        campoFcu.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                aplicarFcu();
            }
        });
        return fila;
    }

    private void mostrarFcu() {
        campoFcu.setText(fcu == 0 ? "" : String.valueOf(fcu));
        avisoFcu.setText(fcu == 0 ? "Cargá tu FCU para ver las zonas." : " ");
    }

    private void aplicarFcu() {
        if (bloqueado || aplicando) return; // el diálogo mueve el foco y volvería a entrar acá
        aplicando = true;
        try {
            int nueva;
            try {
                nueva = EntradaCorredor.leerFcu(campoFcu.getText());
            } catch (IllegalArgumentException e) {
                mostrarFcu(); // primero el valor válido, así ningún evento siguiente vuelve a fallar
                JOptionPane.showMessageDialog(this, e.getMessage(), "Valor no válido", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (nueva == fcu) return;
            fcu = nueva;
            mostrarFcu();
            tablaZonas.refrescar();
            guardar();
        } finally {
            aplicando = false;
        }
    }

    // ---- zonas ---------------------------------------------------------------------------------------------

    private JPanel armarZonas() {
        tablaZonas = new TablaEditable(new String[]{"Zona", "Nombre", "FC mín. (lpm)", "FC máx. (lpm)", "Ritmo (min/km)"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return Zonas.desdeFcu(fcu).size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        Zona z = Zonas.desdeFcu(fcu).get(f);
                        return switch (c) {
                            case 0 -> "Z" + z.numero();
                            case 1 -> z.nombre();
                            case 2 -> fcu == 0 ? "—" : z.fcMin();
                            case 3 -> fcu == 0 ? "—" : z.fcMax() == null ? "sin tope" : z.fcMax();
                            default -> ritmos.containsKey(f + 1) ? EntradaCorredor.formatearRitmo(ritmos.get(f + 1)) : "";
                        };
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c == 4 && !bloqueado;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        int zona = f + 1;
                        if (valor.isEmpty()) {
                            ritmos.remove(zona);
                        } else {
                            try {
                                ritmos.put(zona, EntradaCorredor.leerRitmo(valor));
                            } catch (IllegalArgumentException e) {
                                return e.getMessage();
                            }
                        }
                        return null;
                    }
                }, this::guardar);
        JPanel p = seccion("Zonas", tablaZonas);
        p.add(nota("Escribí el ritmo de cada zona como minutos:segundos (por ejemplo 5:30). Vacío = sin ritmo."),
                BorderLayout.SOUTH);
        return p;
    }

    // ---- marcas --------------------------------------------------------------------------------------------

    private JPanel armarMarcas() {
        tablaMarcas = new TablaEditable(new String[]{"Distancia (km)", "Ritmo (min/km)"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return marcas.size();
            }

            @Override
            public Object leer(int f, int c) {
                Marca m = marcas.get(f);
                return c == 0 ? EntradaCorredor.formatearKm(m.km) : EntradaCorredor.formatearRitmo(m.ritmo);
            }

            @Override
            public boolean editable(int f, int c) {
                return !bloqueado;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                Marca m = marcas.get(f);
                try {
                    if (c == 0) {
                        double km = EntradaCorredor.leerKm(valor);
                        for (Marca otra : marcas) {
                            if (otra != m && otra.km == km) return "Ya hay una marca de esa distancia.";
                        }
                        m.km = km;
                        ordenarMarcas();
                    } else {
                        m.ritmo = EntradaCorredor.leerRitmo(valor);
                    }
                } catch (IllegalArgumentException e) {
                    return e.getMessage();
                }
                return null;
            }
        }, this::guardar);

        botonAgregar.addActionListener(e -> agregarMarca());
        botonQuitar.addActionListener(e -> quitarMarca());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        botones.add(botonAgregar);
        botones.add(botonQuitar);

        JPanel p = seccion("Marcas", tablaMarcas);
        JPanel abajo = new JPanel();
        abajo.setLayout(new BoxLayout(abajo, BoxLayout.Y_AXIS));
        abajo.add(botones);
        abajo.add(nota("Marcas cargadas a mano. Se suman a las que salen de las salidas hechas."));
        p.add(abajo, BorderLayout.SOUTH);
        return p;
    }

    private void agregarMarca() {
        JTextField km = new JTextField(8);
        JTextField ritmo = new JTextField(8);
        JPanel form = new JPanel(new GridLayout(2, 2, 8, 6));
        form.add(new JLabel("Distancia (km):"));
        form.add(km);
        form.add(new JLabel("Ritmo (min/km, ej. 5:30):"));
        form.add(ritmo);
        while (true) {
            if (JOptionPane.showConfirmDialog(this, form, "Agregar marca", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                double d = EntradaCorredor.leerKm(km.getText());
                int r = EntradaCorredor.leerRitmo(ritmo.getText());
                if (marcas.stream().anyMatch(m -> m.km == d)) {
                    throw new IllegalArgumentException("Ya hay una marca de esa distancia.");
                }
                marcas.add(new Marca(d, r));
                ordenarMarcas();
                tablaMarcas.refrescar();
                guardar();
                return;
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Valor no válido", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private void quitarMarca() {
        int fila = tablaMarcas.getSelectedRow();
        if (fila < 0) {
            estado.accept("Elegí la marca que querés quitar.");
            return;
        }
        marcas.remove(fila);
        tablaMarcas.refrescar();
        guardar();
    }

    private void ordenarMarcas() {
        marcas.sort(Comparator.comparingDouble(m -> m.km));
    }

    // ---- guardado y armado ---------------------------------------------------------------------------------

    private void guardar() {
        if (bloqueado) return;
        Map<Double, Integer> manual = new TreeMap<>();
        marcas.forEach(m -> manual.put(m.km, m.ritmo));
        try {
            repo.guardar(new Corredor(fcu, new TreeMap<>(ritmos), manual));
            estado.accept("Corredor guardado.");
        } catch (SQLException | RuntimeException e) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + e.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private static JPanel seccion(String titulo, TablaEditable tabla) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        JLabel t = new JLabel(titulo);
        t.setFont(t.getFont().deriveFont(java.awt.Font.BOLD));
        p.add(t, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(Estilo.bordeFino());
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private static JLabel nota(String texto) {
        JLabel l = new JLabel(texto);
        l.setForeground(Estilo.GRIS);
        l.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        return l;
    }
}
