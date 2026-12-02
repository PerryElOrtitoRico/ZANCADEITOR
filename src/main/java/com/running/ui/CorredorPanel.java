package com.running.ui;

import com.running.model.Corredor;
import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import com.running.service.calculo.EntradaPlan;
import com.running.service.ritmos.LectorMcMillan;
import com.running.service.ritmos.McMillanInvalidoException;
import com.running.service.ritmos.ValidadorRitmos;
import java.time.LocalDate;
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

/** Pestaña Corredor: ritmos de McMillan (del PDF o a mano), perfil de velocidad, FCU opcional y marcas. */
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

    /** Filas de la tabla de ritmos: nombre y clave ({@code RitmosMcMillan.*} o {@code SPEED:<metros>}). */
    private static final String[][] FILAS_RITMOS = {
            {"Recovery · Z1 (recuperación y pausas)", RitmosMcMillan.RECOVERY},
            {"Easy · Z2 (rodajes)", RitmosMcMillan.EASY},
            {"Long · Z2 en la tirada larga", RitmosMcMillan.LONG},
            {"Tempo · Z3", RitmosMcMillan.TEMPO},
            {"Cruise · Z3 en intervalos de crucero", RitmosMcMillan.CRUISE},
            {"Speed 1000 m · Z4", "SPEED:1000"},
            {"Speed 1200 m · Z4", "SPEED:1200"},
            {"Speed 400 m · Z5", "SPEED:400"},
            {"Threshold (vLT)", RitmosMcMillan.THRESHOLD},
            {"Critical Velocity (CV)", RitmosMcMillan.CV},
            {"VO₂ Max", RitmosMcMillan.VO2MAX},
    };

    private int fcu;
    private RitmosMcMillan ritmosMc;
    private PerfilVelocidad perfil = PerfilVelocidad.SPEEDSTER;
    private TablaEditable tablaRitmos;
    private final JLabel origenRitmos = new JLabel(" ");
    private final JButton botonPdf = new JButton("Cargar PDF de McMillan…");
    private final javax.swing.JComboBox<String> comboPerfil = new javax.swing.JComboBox<>(new String[]{"Speedster", "Endurance Monster"});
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
            ritmosMc = c.ritmos();
            perfil = c.perfil();
            c.marcasManual().forEach((km, r) -> marcas.add(new Marca(km, r)));
            ordenarMarcas();
        } catch (Exception e) {
            bloqueado = true;
            JOptionPane.showMessageDialog(this, e.getMessage() + "\n\nLa pestaña queda sin edición para no pisar "
                    + "los datos guardados.", "Error", JOptionPane.ERROR_MESSAGE);
        }
        JPanel arriba = new JPanel();
        arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.add(armarMcMillan());
        arriba.add(armarFcu());
        add(arriba, BorderLayout.NORTH);

        JPanel centro = new JPanel(new GridLayout(3, 1, 0, 12));
        centro.add(armarRitmos());
        centro.add(armarZonas());
        centro.add(armarMarcas());
        add(centro, BorderLayout.CENTER);
        mostrarFcu();
        if (bloqueado) {
            campoFcu.setEnabled(false);
            botonPdf.setEnabled(false);
            comboPerfil.setEnabled(false);
            botonAgregar.setEnabled(false);
            botonQuitar.setEnabled(false);
            avisoFcu.setText("No se pudieron leer los datos del corredor: edición deshabilitada.");
        }
    }

    // ---- FCU -----------------------------------------------------------------------------------------------

    private JPanel armarFcu() {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fila.add(new JLabel("FCU (opcional, solo como dato; lpm):"));
        fila.add(campoFcu);
        avisoFcu.setForeground(Estilo.gris());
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
        avisoFcu.setText(fcu == 0 ? "Sin FCU no se muestran zonas de FC: el plan usa solo los ritmos." : " ");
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
        tablaZonas = new TablaEditable(new String[]{"Zona", "Nombre", "FC mín. (lpm)", "FC máx. (lpm)"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return fcu == 0 ? 0 : Zonas.desdeFcu(fcu).size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        Zona z = Zonas.desdeFcu(fcu).get(f);
                        return switch (c) {
                            case 0 -> "Z" + z.numero();
                            case 1 -> z.nombre();
                            case 2 -> fcu == 0 ? "—" : z.fcMin();
                            default -> fcu == 0 ? "—" : z.fcMax() == null ? "sin tope" : z.fcMax();
                        };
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
        JPanel p = seccion("Zonas de frecuencia cardíaca (solo como dato)", tablaZonas);
        p.add(nota("Tu reloj puede no ser preciso: el plan se arma solo con los ritmos."), BorderLayout.SOUTH);
        return p;
    }

    // ---- ritmos de McMillan ------------------------------------------------------------------------------------

    private JPanel armarMcMillan() {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        fila.add(botonPdf);
        fila.add(new JLabel("Perfil de velocidad:"));
        comboPerfil.setSelectedIndex(perfil == PerfilVelocidad.SPEEDSTER ? 0 : 1);
        fila.add(comboPerfil);
        origenRitmos.setForeground(Estilo.gris());
        fila.add(origenRitmos);
        botonPdf.addActionListener(e -> cargarPdf());
        comboPerfil.addActionListener(e -> {
            PerfilVelocidad nuevo = comboPerfil.getSelectedIndex() == 0 ? PerfilVelocidad.SPEEDSTER
                    : PerfilVelocidad.ENDURANCE_MONSTER;
            if (nuevo == perfil) return;
            perfil = nuevo;
            if (tablaRitmos != null) tablaRitmos.refrescar();
            guardar();
        });
        mostrarOrigen();
        return fila;
    }

    private void mostrarOrigen() {
        if (ritmosMc == null) {
            origenRitmos.setText("Sin ritmos: cargá el PDF guardado de la calculadora de McMillan.");
            return;
        }
        String texto = (ritmosMc.origen() != null ? "Marca " + ritmosMc.origen() : "Ritmos cargados")
                + (ritmosMc.objetivo() != null ? " · objetivo " + ritmosMc.objetivo() : "")
                + (ritmosMc.cargado() != null ? " · cargados el " + EntradaPlan.formatearFecha(ritmosMc.cargado()) : "");
        origenRitmos.setText(texto);
    }

    private void cargarPdf() {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser(System.getProperty("user.home"));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PDF de McMillan", "pdf"));
        if (fc.showOpenDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        RitmosMcMillan leidos;
        try {
            leidos = LectorMcMillan.leer(fc.getSelectedFile().toPath(), LocalDate.now());
        } catch (McMillanInvalidoException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "No se pudo leer el PDF", JOptionPane.WARNING_MESSAGE);
            return;
        }
        List<String> errores = ValidadorRitmos.errores(leidos);
        if (!errores.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Los ritmos del PDF no tienen sentido, no se guardaron:\n- "
                    + String.join("\n- ", errores), "Ritmos no válidos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        ritmosMc = leidos;
        mostrarOrigen();
        tablaRitmos.refrescar();
        guardar();
        estado.accept("Ritmos de McMillan cargados" + (leidos.origen() != null ? " (" + leidos.origen() + ")" : "") + ".");
    }

    private RangoRitmo ritmoDe(String clave) {
        if (ritmosMc == null) return null;
        if (clave.startsWith("SPEED:")) {
            Map<Integer, RangoRitmo> speed = ritmosMc.speed().get(perfil);
            return speed == null ? null : speed.get(Integer.parseInt(clave.substring(6)));
        }
        return ritmosMc.entrenamiento().get(clave);
    }

    /** Los ritmos con uno cambiado (los mapas se copian: el record guardado no se toca). */
    private RitmosMcMillan con(String clave, RangoRitmo rango) {
        RitmosMcMillan base = ritmosMc != null ? ritmosMc
                : new RitmosMcMillan(Map.of(), Map.of(), Map.of(), null, null, LocalDate.now());
        Map<String, RangoRitmo> entrenamiento = new java.util.HashMap<>(base.entrenamiento());
        Map<PerfilVelocidad, Map<Integer, RangoRitmo>> speed = new java.util.EnumMap<>(PerfilVelocidad.class);
        base.speed().forEach((p, m) -> speed.put(p, new java.util.TreeMap<>(m)));
        if (clave.startsWith("SPEED:")) {
            speed.computeIfAbsent(perfil, p -> new java.util.TreeMap<>()).put(Integer.parseInt(clave.substring(6)), rango);
        } else {
            entrenamiento.put(clave, rango);
        }
        return new RitmosMcMillan(entrenamiento, speed, base.sprint(), base.origen(), base.objetivo(), LocalDate.now());
    }

    private JPanel armarRitmos() {
        tablaRitmos = new TablaEditable(new String[]{"Ritmo", "min/km"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return FILAS_RITMOS.length;
            }

            @Override
            public Object leer(int f, int c) {
                if (c == 0) return FILAS_RITMOS[f][0];
                RangoRitmo r = ritmoDe(FILAS_RITMOS[f][1]);
                return r == null ? "—" : EntradaCorredor.formatearRango(r);
            }

            @Override
            public boolean editable(int f, int c) {
                return c == 1 && !bloqueado;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                RitmosMcMillan nuevos;
                try {
                    nuevos = con(FILAS_RITMOS[f][1], EntradaCorredor.leerRango(valor));
                } catch (IllegalArgumentException e) {
                    return e.getMessage();
                }
                List<String> errores = ValidadorRitmos.errores(nuevos);
                if (!errores.isEmpty()) return errores.get(0);
                ritmosMc = nuevos;
                mostrarOrigen();
                return null;
            }
        }, this::guardar);
        tablaRitmos.getColumnModel().getColumn(0).setPreferredWidth(280);
        JPanel p = seccion("Ritmos de entrenamiento (McMillan)", tablaRitmos);
        p.add(nota("Se pueden cargar o corregir a mano como 6:43 - 7:11. Con estos ritmos se arma todo el plan."),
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
            repo.guardar(new Corredor(fcu, ritmosMc, perfil, manual));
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
        l.setForeground(Estilo.gris());
        l.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        return l;
    }
}
