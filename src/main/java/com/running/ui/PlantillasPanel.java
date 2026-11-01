package com.running.ui;

import com.google.gson.Gson;
import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import com.running.service.calculo.MenuSalidas;
import com.running.service.calculo.NivelPlan;
import com.running.service.calculo.NivelSalida;
import com.running.service.calculo.Rango;
import com.running.service.calculo.ReglaCalidad;
import com.running.service.calculo.Tablas;
import com.running.service.calculo.ValidadorTablas;
import com.running.service.datos.TablasRepo;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Pestaña Plantillas: las tablas del método, editables, con Guardar, Descartar y «Restaurar valores originales».
 * No se guarda una edición con errores. El menú de salidas se muestra de solo lectura.
 */
final class PlantillasPanel extends JPanel {

    private static final Gson GSON = new Gson();
    private static final String[] DIAS = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};

    private final TablasRepo repo;
    private final Consumer<String> estado;
    private final JTabbedPane pestanas = new JTabbedPane();
    private final JLabel aviso = new JLabel(" ");
    private final List<TablaEditable> tablas = new ArrayList<>();
    /** Copia de trabajo: editar no toca lo guardado hasta «Guardar». */
    private Tablas t;
    private boolean sinGuardar;

    PlantillasPanel(TablasRepo repo, Consumer<String> estado) {
        super(new BorderLayout(0, 8));
        this.repo = repo;
        this.estado = estado;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        aviso.setForeground(Estilo.GRIS);
        add(aviso, BorderLayout.NORTH);
        pestanas.setBorder(Estilo.bordeFino());
        add(pestanas, BorderLayout.CENTER);

        JButton guardar = new JButton("Guardar");
        guardar.addActionListener(e -> guardar());
        JButton descartar = new JButton("Descartar cambios");
        descartar.addActionListener(e -> cargar());
        JButton restaurar = new JButton("Restaurar valores originales");
        restaurar.addActionListener(e -> restaurar());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        botones.add(guardar);
        botones.add(descartar);
        botones.add(restaurar);
        add(botones, BorderLayout.SOUTH);

        cargar();
    }

    // ---- carga, guardado, restauración ---------------------------------------------------------------------

    private static Tablas copia(Tablas original) {
        return GSON.fromJson(GSON.toJson(original), Tablas.class);
    }

    private void cargar() {
        String problema = null;
        try {
            t = copia(repo.cargar());
        } catch (Exception e) {
            problema = e.getMessage();
            t = copia(Tablas.originales());
        }
        sinGuardar = false;
        armar();
        textoAviso();
        if (problema != null) {
            aviso.setText("Las tablas guardadas no se pudieron leer: se muestran las originales sin guardar.");
            JOptionPane.showMessageDialog(this, problema, "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void guardar() {
        tablas.forEach(TablaEditable::confirmarEdicion);
        List<String> errores = ValidadorTablas.errores(t);
        if (!errores.isEmpty()) {
            JOptionPane.showMessageDialog(this, String.join("\n", errores) + "\n\nCorregilo antes de guardar.",
                    "No se guardó", JOptionPane.WARNING_MESSAGE);
            estado.accept("Plantillas sin guardar: hay errores.");
            return;
        }
        try {
            repo.guardar(t);
            sinGuardar = false;
            textoAviso();
            estado.accept("Plantillas guardadas.");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar: " + e.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void restaurar() {
        if (JOptionPane.showConfirmDialog(this,
                "¿Volver todas las tablas a los valores originales del método? Se pierden tus cambios.",
                "Restaurar valores originales", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE)
                != JOptionPane.YES_OPTION) return;
        try {
            t = copia(repo.restaurar());
            sinGuardar = false;
            armar();
            textoAviso();
            estado.accept("Plantillas restauradas a los valores originales.");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "No se pudo restaurar: " + e.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cambio() {
        sinGuardar = true;
        textoAviso();
    }

    private void textoAviso() {
        aviso.setText(sinGuardar ? "Hay cambios sin guardar." : " ");
    }

    // ---- tablas --------------------------------------------------------------------------------------------

    private void armar() {
        int sel = Math.max(0, pestanas.getSelectedIndex());
        tablas.clear();
        pestanas.removeAll();
        pestanas.addTab("Planes", envolver(tablaPlanes()));
        pestanas.addTab("Factor de días", envolver(tablaFactorDias()));
        pestanas.addTab("Descansos", envolver(tablaDescansos()));
        pestanas.addTab("Reparto", envolver(tablaReparto()));
        pestanas.addTab("Balance", envolver(tablaBalance()));
        pestanas.addTab("Recuperación y taper", envolver(tablaRecuperacionYTaper()));
        pestanas.addTab("Calidad", envolver(tablaCalidad()));
        pestanas.addTab("Menú de salidas", envolverMenu());
        pestanas.setSelectedIndex(Math.min(sel, pestanas.getTabCount() - 1));
    }

    private JComponent envolver(TablaEditable tabla) {
        tablas.add(tabla);
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createEmptyBorder());
        return sp;
    }

    private static Double leerNumero(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String texto(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static final String NUMERO_INVALIDO = "Escribí un número (con coma o punto decimal).";

    private TablaEditable tablaPlanes() {
        List<Object[]> filas = new ArrayList<>();
        for (Distancia d : Distancia.values()) {
            if (t.planes().get(d) == null) continue;
            for (int n : new java.util.TreeSet<>(t.planes().get(d).niveles().keySet())) filas.add(new Object[]{d, n});
        }
        return new TablaEditable(new String[]{"Distancia", "Nivel", "Semanas base", "Semanas pico", "Semanas taper",
                "Carga inicial (min)", "Carga pico (min)"}, new TablaEditable.Celdas() {
            private NivelPlan nivel(int f) {
                return t.planes().get((Distancia) filas.get(f)[0]).niveles().get((Integer) filas.get(f)[1]);
            }

            @Override
            public int filas() {
                return filas.size();
            }

            @Override
            public Object leer(int f, int c) {
                NivelPlan n = nivel(f);
                return switch (c) {
                    case 0 -> filas.get(f)[0];
                    case 1 -> filas.get(f)[1];
                    case 2 -> n.base();
                    case 3 -> n.pico();
                    case 4 -> n.taper();
                    case 5 -> n.cargaInicial();
                    default -> n.cargaPico();
                };
            }

            @Override
            public boolean editable(int f, int c) {
                return c >= 2;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                int v;
                try {
                    v = Integer.parseInt(valor.trim());
                } catch (NumberFormatException e) {
                    return "Escribí un número entero.";
                }
                if (v < 0) return "No puede ser negativo.";
                NivelPlan n = nivel(f);
                NivelPlan nuevo = switch (c) {
                    case 2 -> new NivelPlan(v, n.pico(), n.taper(), n.cargaInicial(), n.cargaPico());
                    case 3 -> new NivelPlan(n.base(), v, n.taper(), n.cargaInicial(), n.cargaPico());
                    case 4 -> new NivelPlan(n.base(), n.pico(), v, n.cargaInicial(), n.cargaPico());
                    case 5 -> new NivelPlan(n.base(), n.pico(), n.taper(), v, n.cargaPico());
                    default -> new NivelPlan(n.base(), n.pico(), n.taper(), n.cargaInicial(), v);
                };
                t.planes().get((Distancia) filas.get(f)[0]).niveles().put((Integer) filas.get(f)[1], nuevo);
                return null;
            }
        }, this::cambio);
    }

    private TablaEditable tablaFactorDias() {
        List<Integer> dias = List.of(2, 3, 4, 5, 6, 7);
        return new TablaEditable(new String[]{"Días por semana", "Factor de la carga"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return dias.size();
            }

            @Override
            public Object leer(int f, int c) {
                if (c == 0) return dias.get(f);
                Double v = t.factorDias().get(dias.get(f));
                return v == null ? "" : texto(v);
            }

            @Override
            public boolean editable(int f, int c) {
                return c == 1;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                Double v = leerNumero(valor);
                if (v == null) return NUMERO_INVALIDO;
                t.factorDias().put(dias.get(f), v);
                return null;
            }
        }, this::cambio);
    }

    private TablaEditable tablaDescansos() {
        List<Integer> dias = List.of(2, 3, 4, 5, 6, 7);
        return new TablaEditable(new String[]{"Días por semana", "Días de descanso (0 = lunes … 6 = domingo)"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return dias.size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        if (c == 0) return dias.get(f);
                        List<Integer> d = t.descansos().get(dias.get(f));
                        return d == null ? "" : d.toString().replaceAll("[\\[\\]]", "");
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c == 1;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        List<Integer> nuevos = new ArrayList<>();
                        for (String parte : valor.split("[,\\s]+")) {
                            if (parte.isEmpty()) continue;
                            try {
                                nuevos.add(Integer.parseInt(parte));
                            } catch (NumberFormatException e) {
                                return "Escribí los días como números separados por comas, por ejemplo 0, 2, 5.";
                            }
                        }
                        t.descansos().put(dias.get(f), nuevos);
                        return null;
                    }
                }, this::cambio);
    }

    private TablaEditable tablaReparto() {
        return new TablaEditable(new String[]{"Día", "Fracción de la carga semanal"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return DIAS.length + 1;
            }

            @Override
            public Object leer(int f, int c) {
                if (f == DIAS.length) {
                    return c == 0 ? "Total (tiene que dar 1)" : texto(Arrays.stream(t.repartoDias()).sum());
                }
                return c == 0 ? DIAS[f] : f < t.repartoDias().length ? texto(t.repartoDias()[f]) : "";
            }

            @Override
            public boolean editable(int f, int c) {
                return c == 1 && f < DIAS.length && f < t.repartoDias().length;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                Double v = leerNumero(valor);
                if (v == null) return NUMERO_INVALIDO;
                t.repartoDias()[f] = v;
                return null;
            }
        }, this::cambio);
    }

    private TablaEditable tablaBalance() {
        return new TablaEditable(new String[]{"Fase", "Mínimo (fracción en baja intensidad)", "Máximo"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return Fase.values().length;
                    }

                    @Override
                    public Object leer(int f, int c) {
                        Rango r = t.balance().get(Fase.values()[f]);
                        if (c == 0) return Fase.values()[f];
                        return r == null ? "" : texto(c == 1 ? r.min() : r.max());
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c > 0 && t.balance().get(Fase.values()[f]) != null;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        Double v = leerNumero(valor);
                        if (v == null) return NUMERO_INVALIDO;
                        Rango r = t.balance().get(Fase.values()[f]);
                        t.balance().put(Fase.values()[f], c == 1 ? new Rango(v, r.max()) : new Rango(r.min(), v));
                        return null;
                    }
                }, this::cambio);
    }

    /** Factor de recuperación y factores de taper, que viven juntos en una tabla. */
    private TablaEditable tablaRecuperacionYTaper() {
        String[] nombres = {"Semana de recuperación", "Taper de 1 semana", "Taper de 2 semanas"};
        return new TablaEditable(new String[]{"Concepto", "Factor (semana 1)", "Factor (semana 2)"},
                new TablaEditable.Celdas() {
                    private double[] fila(int f) {
                        return switch (f) {
                            case 0 -> new double[]{t.factorRecuperacion()};
                            case 1 -> t.taper1();
                            default -> t.taper2();
                        };
                    }

                    @Override
                    public int filas() {
                        return nombres.length;
                    }

                    @Override
                    public Object leer(int f, int c) {
                        if (c == 0) return nombres[f];
                        double[] v = fila(f);
                        return c - 1 < v.length ? texto(v[c - 1]) : "";
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c > 0 && c - 1 < fila(f).length;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        Double v = leerNumero(valor);
                        if (v == null) return NUMERO_INVALIDO;
                        if (f == 0) {
                            // El factor de recuperación es un componente final del record: se arma uno nuevo
                            t = new Tablas(t.planes(), t.factorDias(), t.descansos(), t.repartoDias(), v, t.taper1(),
                                    t.taper2(), t.balance(), t.calidad(), t.menu());
                        } else {
                            fila(f)[c - 1] = v;
                        }
                        return null;
                    }
                }, this::cambio);
    }

    private TablaEditable tablaCalidad() {
        TablaEditable tabla = new TablaEditable(new String[]{"Fase", "Distancia", "Martes", "Viernes"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return t.calidad().size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        ReglaCalidad r = t.calidad().get(f);
                        return switch (c) {
                            case 0 -> r.fase();
                            case 1 -> r.distancia();
                            case 2 -> r.martes();
                            default -> r.viernes();
                        };
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c >= 2;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        ReglaCalidad r = t.calidad().get(f);
                        TipoSalida tipo;
                        try {
                            tipo = TipoSalida.valueOf(valor);
                        } catch (IllegalArgumentException e) {
                            return "Tipo de salida desconocido.";
                        }
                        t.calidad().set(f, c == 2 ? new ReglaCalidad(r.fase(), r.distancia(), tipo, r.viernes())
                                : new ReglaCalidad(r.fase(), r.distancia(), r.martes(), tipo));
                        return null;
                    }
                }, this::cambio);
        tabla.conOpciones(2, TipoSalida.values());
        tabla.conOpciones(3, TipoSalida.values());
        return tabla;
    }

    // ---- menú de salidas (solo lectura) --------------------------------------------------------------------

    private JComponent envolverMenu() {
        DefaultTableModel modelo = new DefaultTableModel(new String[]{"Tipo", "Nivel", "Minutos", "Bloques"}, 0) {
            @Override
            public boolean isCellEditable(int f, int c) {
                return false;
            }
        };
        for (TipoSalida tipo : TipoSalida.values()) {
            List<NivelSalida> niveles = t.menu().get(tipo);
            if (niveles == null) continue;
            for (NivelSalida n : niveles) {
                String minutos;
                try {
                    minutos = texto(Math.round(MenuSalidas.armar(tipo, n.nivel(), t, null).minutos() * 10) / 10.0);
                } catch (RuntimeException e) {
                    minutos = "—";
                }
                modelo.addRow(new Object[]{tipo, n.nivel(), minutos, describir(n.bloques())});
            }
        }
        JTable tabla = new JTable(modelo);
        Estilo.ajustarTabla(tabla);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(600);

        JLabel nota = new JLabel("Solo lectura: el menú tiene hasta 40 bloques por nivel y todavía no se edita acá. "
                + "Los minutos de los bloques en km usan un ritmo de referencia.");
        nota.setForeground(Estilo.GRIS);
        nota.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        JPanel p = new JPanel(new BorderLayout());
        p.add(nota, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createEmptyBorder());
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    /** "5' Z1 + 4 × 3' Z4 pausa 2' Z1 + 5' Z1". */
    private static String describir(List<Bloque> bloques) {
        List<String> partes = new ArrayList<>();
        for (Bloque b : bloques) {
            StringBuilder s = new StringBuilder();
            if (b.repeticiones() > 1) s.append(b.repeticiones()).append(" × ");
            s.append(b.minutos() != null ? texto(b.minutos()) + "'" : b.km() != null ? texto(b.km()) + " km" : "?");
            s.append(" Z").append(b.zona());
            if (b.minutosPausa() != null) {
                s.append(" pausa ").append(texto(b.minutosPausa())).append("'");
                if (b.zonaPausa() != null) s.append(" Z").append(b.zonaPausa());
            }
            partes.add(s.toString());
        }
        return String.join(" + ", partes);
    }
}
