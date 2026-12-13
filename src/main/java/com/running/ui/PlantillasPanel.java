package com.running.ui;

import com.google.gson.Gson;
import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import com.running.service.calculo.CalidadFase;
import com.running.service.calculo.Multiplicadores;
import com.running.service.calculo.NivelSalida;
import com.running.service.calculo.Rango;
import com.running.service.calculo.ReglaEscalon;
import com.running.service.calculo.ReglaLarga;
import com.running.service.calculo.RitmoZona;
import com.running.service.calculo.Textos;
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

        aviso.setForeground(Estilo.gris());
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
        pestanas.addTab("Volumen", envolver(tablaMultiplicadores()));
        pestanas.addTab("Larga", envolver(tablaLarga()));
        pestanas.addTab("Escalón", envolver(tablaEscalon()));
        pestanas.addTab("Balance", envolver(tablaBalance()));
        pestanas.addTab("Calidad", envolver(tablaCalidad()));
        pestanas.addTab("Zona → ritmo", envolver(tablaRitmoZona()));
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

    private TablaEditable tablaMultiplicadores() {
        List<Object[]> filas = new ArrayList<>();
        for (Distancia dist : Distancia.values()) {
            for (int n = 1; n <= 3; n++) filas.add(new Object[]{dist, n});
        }
        return new TablaEditable(new String[]{"Distancia", "Nivel", "Base (× km de la carrera)", "Pico", "Taper"},
                new TablaEditable.Celdas() {
                    private Multiplicadores m(int f) {
                        return t.multiplicadores().get((Distancia) filas.get(f)[0]).get((Integer) filas.get(f)[1]);
                    }

                    @Override
                    public int filas() {
                        return filas.size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        if (c == 0) return Textos.nombre((Distancia) filas.get(f)[0]);
                        if (c == 1) return filas.get(f)[1];
                        Multiplicadores m = m(f);
                        return m == null ? "" : texto(c == 2 ? m.base() : c == 3 ? m.pico() : m.taper());
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c >= 2 && m(f) != null;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        Double v = leerNumero(valor);
                        if (v == null) return NUMERO_INVALIDO;
                        Multiplicadores m = m(f);
                        Multiplicadores nuevo = c == 2 ? new Multiplicadores(v, m.pico(), m.taper())
                                : c == 3 ? new Multiplicadores(m.base(), v, m.taper()) : new Multiplicadores(m.base(), m.pico(), v);
                        t.multiplicadores().get((Distancia) filas.get(f)[0]).put((Integer) filas.get(f)[1], nuevo);
                        return null;
                    }
                }, this::cambio);
    }

    /** Fracciones de la larga y, por distancia, sus topes. */
    private TablaEditable tablaLarga() {
        return new TablaEditable(new String[]{"Distancia", "Larga mín. (fracción)", "Larga máx. (fracción)",
                "Tope (km)", "Tope (min)", "Tope 2–3 días (min)"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return Distancia.values().length;
            }

            @Override
            public Object leer(int f, int c) {
                Distancia dist = Distancia.values()[f];
                ReglaLarga l = t.larga();
                return switch (c) {
                    case 0 -> Textos.nombre(dist);
                    case 1 -> texto(l.minFraccion());
                    case 2 -> texto(l.maxFraccion());
                    case 3 -> l.topeKm().containsKey(dist) ? texto(l.topeKm().get(dist)) : "";
                    case 4 -> l.topeMinutos().containsKey(dist) ? texto(l.topeMinutos().get(dist)) : "";
                    default -> l.topeMinutosPocosDias().containsKey(dist) ? texto(l.topeMinutosPocosDias().get(dist)) : "";
                };
            }

            @Override
            public boolean editable(int f, int c) {
                return c > 0;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                Distancia dist = Distancia.values()[f];
                ReglaLarga l = t.larga();
                Double v = valor.isBlank() && c >= 3 ? null : leerNumero(valor);
                if (v == null && c < 3) return NUMERO_INVALIDO;
                java.util.Map<Distancia, Double> topeKm = new java.util.EnumMap<>(Distancia.class);
                topeKm.putAll(l.topeKm());
                java.util.Map<Distancia, Double> topeMin = new java.util.EnumMap<>(Distancia.class);
                topeMin.putAll(l.topeMinutos());
                java.util.Map<Distancia, Double> topePocos = new java.util.EnumMap<>(Distancia.class);
                topePocos.putAll(l.topeMinutosPocosDias());
                double min = l.minFraccion();
                double max = l.maxFraccion();
                switch (c) {
                    case 1 -> min = v;
                    case 2 -> max = v;
                    case 3 -> { if (v == null) topeKm.remove(dist); else topeKm.put(dist, v); }
                    case 4 -> { if (v == null) topeMin.remove(dist); else topeMin.put(dist, v); }
                    default -> { if (v == null) topePocos.remove(dist); else topePocos.put(dist, v); }
                }
                t = new Tablas(t.multiplicadores(), new ReglaLarga(min, max, topeKm, topeMin, topePocos), t.balance(),
                        t.calidad(), t.ritmoZona(), t.menu(), t.escalon());
                return null;
            }
        }, this::cambio);
    }

    /** Arranque, descarga y semanas de subida del volumen escalonado. */
    private TablaEditable tablaEscalon() {
        return new TablaEditable(new String[]{"Parámetro", "Valor"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return 3;
            }

            @Override
            public Object leer(int f, int c) {
                ReglaEscalon e = t.escalon();
                if (c == 0) {
                    return switch (f) {
                        case 0 -> "Arranque (fracción del volumen objetivo)";
                        case 1 -> "Descarga (fracción de la semana anterior)";
                        default -> "Semanas de subida entre descargas";
                    };
                }
                return f == 0 ? texto(e.arranque()) : f == 1 ? texto(e.descarga()) : String.valueOf(e.semanasSubida());
            }

            @Override
            public boolean editable(int f, int c) {
                return c == 1;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                Double v = leerNumero(valor);
                if (v == null) return NUMERO_INVALIDO;
                ReglaEscalon e = t.escalon();
                if (f == 2 && v != Math.rint(v)) return "Las semanas tienen que ser un número entero.";
                ReglaEscalon nuevo = f == 0 ? new ReglaEscalon(v, e.descarga(), e.semanasSubida())
                        : f == 1 ? new ReglaEscalon(e.arranque(), v, e.semanasSubida())
                        : new ReglaEscalon(e.arranque(), e.descarga(), v.intValue());
                t = new Tablas(t.multiplicadores(), t.larga(), t.balance(), t.calidad(), t.ritmoZona(), t.menu(), nuevo);
                return null;
            }
        }, this::cambio);
    }

    private TablaEditable tablaBalance() {
        return new TablaEditable(new String[]{"Fase", "Mínimo (fracción de tiempo suave)", "Máximo"},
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

    /** Las calidades de cada fase y grupo, como nombres de tipo separados por coma (se alternan en ese orden). */
    private TablaEditable tablaCalidad() {
        return new TablaEditable(new String[]{"Fase", "Distancias", "Calidades (se alternan en este orden)"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return t.calidad().size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        CalidadFase r = t.calidad().get(f);
                        return switch (c) {
                            case 0 -> Textos.nombre(r.fase());
                            case 1 -> r.grupo() == Tablas.GrupoDistancia.CORTA ? "5K y 10K" : "Media y maratón";
                            default -> String.join(", ", r.tipos().stream().map(TipoSalida::name).toList());
                        };
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c == 2;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        List<TipoSalida> tipos = new ArrayList<>();
                        for (String parte : valor.split(",")) {
                            if (parte.isBlank()) continue;
                            try {
                                tipos.add(TipoSalida.valueOf(parte.trim().toUpperCase(java.util.Locale.ROOT)));
                            } catch (IllegalArgumentException e) {
                                return "Tipo de salida desconocido: " + parte.trim() + ".";
                            }
                        }
                        if (tipos.isEmpty()) return "Poné al menos un tipo de salida.";
                        CalidadFase r = t.calidad().get(f);
                        t.calidad().set(f, new CalidadFase(r.fase(), r.grupo(), List.copyOf(tipos)));
                        return null;
                    }
                }, this::cambio);
    }

    /** Qué ritmo de McMillan corresponde a cada zona (y a cada tipo, si tiene una regla propia). */
    private TablaEditable tablaRitmoZona() {
        return new TablaEditable(new String[]{"Zona", "Tipo (vacío = todos)", "Ritmo de McMillan"},
                new TablaEditable.Celdas() {
                    @Override
                    public int filas() {
                        return t.ritmoZona().size();
                    }

                    @Override
                    public Object leer(int f, int c) {
                        RitmoZona r = t.ritmoZona().get(f);
                        return switch (c) {
                            case 0 -> "Z" + r.zona();
                            case 1 -> r.tipo() == null ? "" : r.tipo().name();
                            default -> r.clave();
                        };
                    }

                    @Override
                    public boolean editable(int f, int c) {
                        return c == 2;
                    }

                    @Override
                    public String escribir(int f, int c, String valor) {
                        String clave = valor.trim().toUpperCase(java.util.Locale.ROOT);
                        if (!clave.matches("RECOVERY|EASY|LONG|BAKKEN|STEADY|TEMPO|TEMPO_INTERVALS|CRUISE|THRESHOLD|CV|VO2MAX"
                                + "|SPEED:\\d+(\\+\\d+)*")) {
                            return "Usá RECOVERY, EASY, LONG, TEMPO, CRUISE… o SPEED:400 / SPEED:1000+1200.";
                        }
                        RitmoZona r = t.ritmoZona().get(f);
                        t.ritmoZona().set(f, new RitmoZona(r.zona(), r.tipo(), clave));
                        return null;
                    }
                }, this::cambio);
    }

    // ---- menú de salidas (solo lectura) --------------------------------------------------------------------

    private JComponent envolverMenu() {
        DefaultTableModel modelo = new DefaultTableModel(new String[]{"Tipo", "Nivel", "Bloques"}, 0) {
            @Override
            public boolean isCellEditable(int f, int c) {
                return false;
            }
        };
        for (TipoSalida tipo : TipoSalida.values()) {
            List<NivelSalida> niveles = t.menu().get(tipo);
            if (niveles == null) continue;
            for (NivelSalida n : niveles) {
                modelo.addRow(new Object[]{Textos.nombre(tipo), n.nivel(), describir(n.bloques())});
            }
        }
        JTable tabla = new JTable(modelo);
        Estilo.ajustarTabla(tabla);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(600);

        JLabel nota = new JLabel("Solo lectura: es la hoja Tipos. Cada zona se corre al ritmo de McMillan de la pestaña "
                + "«Zona → ritmo».");
        nota.setForeground(Estilo.gris());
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
