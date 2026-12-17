package com.running.ui;

import com.running.model.BloquePrograma;
import com.running.model.Corredor;
import com.running.model.Fase;
import com.running.model.RitmosMcMillan;
import com.running.service.calculo.Programa;
import com.running.pdf.PlanPdf;
import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.Zona;
import com.running.model.Zonas;
import com.running.panel.EnvioRegistro;
import com.running.registro.AnotacionSesion;
import com.running.registro.PlanArchivo;
import com.running.registro.SalidaRegistro;
import com.running.service.analisis.HistoriaVolumen;
import com.running.service.analisis.ProgresoCiclo;
import com.running.service.analisis.ResumenSemana;
import com.running.service.calculo.ArmadorPlan;
import com.running.service.calculo.EditorPlan;
import com.running.service.calculo.EntradaPlan;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.Tablas;
import com.running.service.calculo.Textos;
import com.running.service.datos.CicloRepo;
import com.running.service.datos.CorredorRepo;
import com.running.service.datos.IntercambioArchivos;
import com.running.service.datos.RegistroRepo;
import com.running.service.datos.TablasRepo;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import panel.cliente.ConexionPanel;
import panel.cliente.PanelCompartido;

/**
 * Pestaña Plan: los parámetros arriba, la lista de semanas con su resumen y, debajo, la grilla de la semana elegida.
 * Genera el plan, lo guarda como ciclo, edita salidas y mueve los archivos con el celular.
 */
final class PlanPanel extends JPanel implements Recargable {

    private static final String[] COLUMNAS = {"Sem", "Lunes", "Fase", "Teoría (km)", "Planilla (km)", "Hecho (km)",
            "Cumpl.", "Suave % (estimado)", "Suave % hecho (estimado)"};

    private final CicloRepo ciclos;
    private final CorredorRepo corredorRepo;
    private final TablasRepo tablasRepo;
    private final RegistroRepo registroRepo;
    private final com.running.service.datos.ZapatillaRepo zapatillas;
    /** null si este perfil no usa el Panel. */
    private final PanelCompartido panel;
    private final Consumer<String> estado;

    private final JComboBox<OpcionCiclo> comboCiclo = new JComboBox<>();
    private final JComboBox<Distancia> comboDistancia = new JComboBox<>(Distancia.values());
    private final JComboBox<Integer> comboNivel = new JComboBox<>(new Integer[]{1, 2, 3});
    private final JComboBox<Integer> comboDias = new JComboBox<>(new Integer[]{2, 3, 4, 5, 6, 7});
    private final JTextField campoInicio = new JTextField(9);
    private final JComboBox<Fase> comboFase = new JComboBox<>(Fase.values());
    private final javax.swing.JSpinner spinnerSemanas = new javax.swing.JSpinner(
            new javax.swing.SpinnerNumberModel(4, 1, Programa.MAX_SEMANAS_BLOQUE, 1));
    private final JButton botonPlanCelular = new JButton("Plan al celular");
    private final JButton botonPdf = new JButton("Plan en PDF");
    private final TablaEditable tablaSemanas;
    private final SemanaTabla semanaTabla = new SemanaTabla(this::editar);
    private final ContadoresPanel contadores = new ContadoresPanel();
    private final JTextArea avisos = new JTextArea();

    private boolean actualizando;
    private long cicloId;
    /** El ciclo cuyos parámetros muestran los campos de arriba; null si es uno nuevo. */
    private Long parametrosDelCiclo;
    private PlanGenerado plan;
    /** Lo hecho del ciclo; null si no hay ciclo o no se pudo analizar. */
    private ProgresoCiclo.Datos progreso;
    /** Lo anotado por sesión (por id de la sesión); vacío si no se pudo leer. */
    private java.util.Map<String, AnotacionSesion> anotaciones = java.util.Map.of();
    private String errorProgreso;

    PlanPanel(CicloRepo ciclos, CorredorRepo corredorRepo, TablasRepo tablasRepo, RegistroRepo registroRepo,
              com.running.service.datos.ZapatillaRepo zapatillas, PanelCompartido panel, Consumer<String> estado) {
        super(new BorderLayout(0, 8));
        this.ciclos = ciclos;
        this.corredorRepo = corredorRepo;
        this.tablasRepo = tablasRepo;
        this.registroRepo = registroRepo;
        this.zapatillas = zapatillas;
        this.panel = panel;
        this.estado = estado;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        comboDistancia.setRenderer((l, v, i, sel, foco) -> etiqueta(Textos.nombre(v), l, sel));
        comboDistancia.setSelectedItem(Distancia.K10);
        comboNivel.setSelectedItem(2);
        comboDias.setSelectedItem(5);
        campoInicio.setText(EntradaPlan.formatearFecha(EntradaPlan.proximoLunes(LocalDate.now())));
        comboFase.setRenderer((l, v, i, sel, foco) -> etiqueta(v == null ? "" : Textos.nombre(v), l, sel));
        comboCiclo.addActionListener(e -> {
            if (!actualizando) elegirCiclo(-1);
        });

        tablaSemanas = new TablaEditable(COLUMNAS, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return plan == null ? 0 : plan.semanas().size();
            }

            @Override
            public Object leer(int f, int c) {
                return celdaSemana(f, c);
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
        tablaSemanas.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) mostrarSemana();
        });

        add(armarParametros(), BorderLayout.NORTH);
        add(armarCentro(), BorderLayout.CENTER);
        botonPlanCelular.setEnabled(false);
        botonPdf.setEnabled(false);
        recargar(true);
    }

    // ---- armado --------------------------------------------------------------------------------------------

    private JPanel armarParametros() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JPanel fila1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        fila1.add(par("Ciclo", comboCiclo));
        fila1.add(par("Objetivo", comboDistancia));
        fila1.add(par("Nivel", comboNivel));
        fila1.add(par("Días por semana", comboDias));
        JButton generar = new JButton("Generar plan");
        generar.addActionListener(e -> generar());
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pie.add(generar);
        fila1.add(pie);

        fila1.remove(pie);
        JPanel filaBloques = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        filaBloques.add(par("Inicio (un lunes)", campoInicio));
        // Un plan es una sola fase: solo esas semanas, con las reglas de esa fase
        filaBloques.add(par("Fase", comboFase));
        filaBloques.add(par("Semanas (1 a 5)", spinnerSemanas));
        filaBloques.add(pie);

        JPanel fila2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        botonPlanCelular.addActionListener(e -> planAlCelular());
        JButton importar = new JButton("Importar registro");
        importar.addActionListener(e -> importarRegistro());
        fila2.add(botonPlanCelular);
        fila2.add(importar);
        botonPdf.addActionListener(e -> planEnPdf());
        fila2.add(botonPdf);
        p.add(fila1);
        p.add(filaBloques);
        p.add(fila2);
        return p;
    }

    private JSplitPane armarCentro() {
        JPanel derecha = new JPanel(new BorderLayout(0, 8));
        derecha.add(contadores, BorderLayout.NORTH);
        avisos.setEditable(false);
        avisos.setLineWrap(true);
        avisos.setWrapStyleWord(true);
        avisos.setOpaque(false);
        avisos.setForeground(Estilo.gris());
        JScrollPane spAvisos = new JScrollPane(avisos);
        spAvisos.setBorder(BorderFactory.createTitledBorder(Estilo.bordeFino(), "Avisos"));
        derecha.add(spAvisos, BorderLayout.CENTER);
        derecha.setPreferredSize(new Dimension(300, 100));

        JScrollPane spSemanas = new JScrollPane(tablaSemanas);
        spSemanas.setBorder(Estilo.bordeFino());
        spSemanas.setPreferredSize(new Dimension(600, 230));
        JPanel arriba = new JPanel(new BorderLayout(10, 0));
        arriba.add(spSemanas, BorderLayout.CENTER);
        arriba.add(derecha, BorderLayout.EAST);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, arriba, semanaTabla);
        split.setResizeWeight(0.4);
        split.setBorder(null);
        return split;
    }

    private static JPanel par(String titulo, Component campo) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        JLabel l = new JLabel(titulo);
        l.setForeground(Estilo.gris());
        p.add(l, BorderLayout.NORTH);
        p.add(campo, BorderLayout.CENTER);
        return p;
    }

    private static JLabel etiqueta(String texto, javax.swing.JList<?> lista, boolean sel) {
        JLabel l = new JLabel(texto);
        l.setOpaque(true);
        l.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        l.setBackground(sel ? lista.getSelectionBackground() : lista.getBackground());
        l.setForeground(sel ? lista.getSelectionForeground() : lista.getForeground());
        return l;
    }

    // ---- cargar --------------------------------------------------------------------------------------------

    @Override
    public void recargar() {
        recargar(false);
        proponerAjuste();
        if (!traidoAlAbrir) {
            traidoAlAbrir = true;
            traerDelCelular(true);
        }
    }

    /** Se mira el buzón del Panel solo la primera vez que se abre la pestaña; después, con el botón. */
    private boolean traidoAlAbrir;

    /** Vuelve a leer los ciclos. Conserva el ciclo y la semana elegidos; la primera vez abre el último ciclo. */
    private void recargar(boolean primera) {
        int fila = tablaSemanas.getSelectedRow();
        try {
            Long elegido = opcionElegida().id();
            List<CicloRepo.Resumen> lista = ciclos.listar();
            if (primera && !lista.isEmpty()) elegido = lista.get(lista.size() - 1).id();
            actualizando = true;
            try {
                comboCiclo.removeAllItems();
                comboCiclo.addItem(OpcionCiclo.nuevo());
                for (CicloRepo.Resumen r : lista) {
                    OpcionCiclo o = OpcionCiclo.de(r);
                    comboCiclo.addItem(o);
                    if (r.id() == (elegido == null ? -1 : elegido)) comboCiclo.setSelectedItem(o);
                }
            } finally {
                actualizando = false;
            }
            elegirCiclo(fila);
        } catch (SQLException | RuntimeException e) {
            Avisos.error(this, "No se pudieron leer los ciclos", e);
        }
    }

    private OpcionCiclo opcionElegida() {
        OpcionCiclo o = (OpcionCiclo) comboCiclo.getSelectedItem();
        return o == null ? OpcionCiclo.nuevo() : o;
    }

    /** @param filaPreferida la semana a mostrar; negativa para abrir la de hoy */
    private void elegirCiclo(int filaPreferida) {
        Long id = opcionElegida().id();
        if (id == null) {
            parametrosDelCiclo = null;
            plan = null;
            progreso = null;
            errorProgreso = null;
            mostrarPlan(0);
            return;
        }
        try {
            Optional<PlanGenerado> cargado = ciclos.cargar(id);
            if (cargado.isEmpty()) {
                plan = null;
                mostrarPlan(0);
                return;
            }
            cicloId = id;
            plan = cargado.get();
            // Solo al cambiar de ciclo: si no, se pisaría lo que el usuario está escribiendo
            if (!id.equals(parametrosDelCiclo)) {
                Parametros p = plan.parametros();
                comboDistancia.setSelectedItem(p.distancia());
                comboNivel.setSelectedItem(p.nivel());
                comboDias.setSelectedItem(p.dias());
                campoInicio.setText(EntradaPlan.formatearFecha(p.inicio()));
                comboFase.setSelectedItem(p.bloques().get(0).fase());
                spinnerSemanas.setValue(p.bloques().get(0).semanas());
                parametrosDelCiclo = id;
            }
            analizar();
            mostrarPlan(filaPreferida >= 0 ? filaPreferida : semanaInicial());
        } catch (SQLException | RuntimeException e) {
            plan = null;
            mostrarPlan(0);
            Avisos.error(this, "No se pudo cargar el ciclo", e);
        }
    }

    /** Vuelve a calcular lo hecho; si falla, lo deja como error visible en vez de romper la pestaña. */
    private void analizar() {
        progreso = null;
        anotaciones = java.util.Map.of();
        errorProgreso = null;
        if (plan == null) return;
        try {
            List<SalidaRegistro> hechas = registroRepo.listar(cicloId);
            progreso = ProgresoCiclo.calcular(cicloId, plan, hechas, zapatillas.nombres());
            java.util.Map<String, AnotacionSesion> porSesion = new java.util.HashMap<>();
            for (AnotacionSesion a : registroRepo.listarAnotaciones(cicloId)) porSesion.put(a.idPlan(), a);
            anotaciones = porSesion;
        } catch (SQLException | RuntimeException e) {
            errorProgreso = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
    }

    private List<Zona> zonasDelPlan(Corredor c) {
        return Zonas.desdeCorredor(c);
    }

    /** Los ritmos del corredor; si no los cargó, un error con el mensaje para el usuario. */
    private static RitmosMcMillan ritmos(Corredor c) {
        if (c.ritmos() == null) {
            throw new IllegalArgumentException("Cargá el PDF de McMillan o tus ritmos en la pestaña Corredor.");
        }
        return c.ritmos();
    }

    /** La semana de hoy, o la primera. */
    private int semanaInicial() {
        LocalDate hoy = LocalDate.now();
        for (int i = 0; i < plan.semanas().size(); i++) {
            LocalDate lunes = plan.semanas().get(i).semana().lunes();
            if (!hoy.isBefore(lunes) && hoy.isBefore(lunes.plusDays(7))) return i;
        }
        return 0;
    }

    private void mostrarPlan(int semanaElegida) {
        botonPlanCelular.setEnabled(plan != null);
        botonPdf.setEnabled(plan != null);
        tablaSemanas.refrescar();
        if (plan == null) {
            contadores.vaciar();
            avisos.setText("");
            semanaTabla.vaciar();
            return;
        }
        contadores.mostrar(plan, progreso, LocalDate.now());
        StringBuilder texto = new StringBuilder();
        if (errorProgreso != null) texto.append("No se pudo analizar lo hecho: ").append(errorProgreso).append("\n\n");
        plan.avisos().forEach(a -> texto.append("- ").append(a).append("\n"));
        avisos.setText(texto.length() == 0 ? "Sin avisos." : texto.toString());
        avisos.setCaretPosition(0);
        if (!plan.semanas().isEmpty()) {
            int i = Math.max(0, Math.min(semanaElegida, plan.semanas().size() - 1));
            tablaSemanas.setRowSelectionInterval(i, i);
            mostrarSemana();
        }
    }

    private void mostrarSemana() {
        int fila = tablaSemanas.getSelectedRow();
        if (plan == null || fila < 0 || fila >= plan.semanas().size()) {
            semanaTabla.vaciar();
            return;
        }
        semanaTabla.mostrar(plan.semanas().get(fila), progreso == null ? null : progreso.hechoPorSesion(), anotaciones);
    }

    private Object celdaSemana(int f, int c) {
        SemanaPlan s = plan.semanas().get(f);
        ResumenSemana r = progreso != null && f < progreso.semanas().size() ? progreso.semanas().get(f) : null;
        boolean hecho = r != null && r.hechoKm() > 0;
        return switch (c) {
            case 0 -> s.semana().numero();
            case 1 -> EntradaPlan.formatearFecha(s.semana().lunes());
            case 2 -> Textos.nombre(s.semana().fase());
            case 3 -> Textos.km(s.teoriaKm());
            case 4 -> Textos.km(s.planillaKm());
            case 5 -> r == null ? "—" : Textos.km(r.hechoKm());
            case 6 -> hecho ? Textos.porcentaje(r.cumplimiento()) : "—";
            case 7 -> s.planillaKm() > 0 ? Textos.porcentaje(s.balanceBaja()) : "—";
            default -> r != null && r.evaluable() > 0 ? Textos.porcentaje(r.balanceEstimado()) : "—";
        };
    }

    // ---- generar -------------------------------------------------------------------------------------------

    private void generar() {
        try {
            Corredor corredor = corredorRepo.cargar();
            Tablas tablas = tablasRepo.cargar();
            LocalDate inicio = EntradaPlan.leerFecha(campoInicio.getText());
            Long existente = opcionElegida().id();
            Parametros p = EntradaPlan.parametros((Distancia) comboDistancia.getSelectedItem(),
                    (Integer) comboNivel.getSelectedItem(), (Integer) comboDias.getSelectedItem(), inicio,
                    List.of(new BloquePrograma((Fase) comboFase.getSelectedItem(), (Integer) spinnerSemanas.getValue())), corredor);
            long id = existente != null ? existente : ciclos.siguienteId();
            PlanGenerado nuevo = GeneradorPlan.generar(id, p, tablas, corredor.ritmos(), corredor.perfil(),
                    HistoriaVolumen.cuenta(registroRepo.listarEntre(inicio.minusWeeks(8), inicio), inicio, tablas.escalon().semanasSubida()));

            if (existente != null) {
                int hechas = registroRepo.listar(existente).size();
                String conservado = hechas == 0 ? "" : "Las " + hechas + (hechas == 1 ? " salida hecha se conserva" : " salidas hechas se conservan")
                        + " (siguen en su mismo día de la semana del plan).\n";
                if (!Avisos.confirmar(this, "Regenerar el ciclo", "Vas a reemplazar el plan del ciclo " + existente
                        + ".\nSe pierden las ediciones que hiciste en sus salidas.\n" + conservado + "\n¿Regenerar?")) {
                    return;
                }
            }
            ciclos.guardar(nuevo);
            estado.accept("Plan generado: ciclo " + id + ", " + nuevo.semanas().size() + " semanas.");
            actualizando = true;
            try {
                recargarLista(id);
            } finally {
                actualizando = false;
            }
            elegirCiclo(-1);
        } catch (SQLException | RuntimeException e) {
            // incluye ParametrosInvalidosException: el mensaje ya está pensado para el usuario
            Avisos.error(this, "No se pudo generar el plan", e);
        }
    }

    private void recargarLista(long elegir) throws SQLException {
        comboCiclo.removeAllItems();
        comboCiclo.addItem(OpcionCiclo.nuevo());
        for (CicloRepo.Resumen r : ciclos.listar()) {
            OpcionCiclo o = OpcionCiclo.de(r);
            comboCiclo.addItem(o);
            if (r.id() == elegir) comboCiclo.setSelectedItem(o);
        }
    }

    // ---- editar --------------------------------------------------------------------------------------------

    private void editar(SesionGenerada sesion) {
        if (plan == null) return;
        try {
            Corredor corredor = corredorRepo.cargar();
            Tablas tablas = tablasRepo.cargar();
            Optional<SesionGenerada> nueva = EditorSalidaDialog.pedir(this, sesion, tablas, ritmos(corredor),
                    corredor.perfil());
            if (nueva.isEmpty()) return;
            ciclos.guardarEdicion(cicloId, nueva.get());
            int fila = Math.max(0, tablaSemanas.getSelectedRow());
            plan = EditorPlan.reemplazar(plan, nueva.get());
            analizar();
            mostrarPlan(fila);
            estado.accept("Salida editada: " + Textos.nombre(nueva.get().salida().tipo()) + " nivel "
                    + nueva.get().salida().nivel() + ".");
        } catch (SQLException | RuntimeException e) {
            Avisos.error(this, "No se pudo editar la salida", e);
        }
    }

    /** Un aviso de ajuste a la vez: traer del celular puede terminar mientras el primero está abierto. */
    private boolean proponiendo;

    /**
     * Si la última semana terminada pide ajustar el volumen de la siguiente y todavía no se decidió, lo propone. Al
     * aplicar, guarda, refresca y deja el plan nuevo en el Panel para el celular.
     */
    private void proponerAjuste() {
        if (plan == null || progreso == null || proponiendo) return;
        proponiendo = true;
        try {
            Corredor corredor = corredorRepo.cargar();
            if (corredor.ritmos() == null) return; // sin ritmos no se puede armar ninguna salida
            var propuesta = com.running.service.analisis.AjusteSemana.proponer(plan, progreso, anotaciones,
                    java.time.LocalDate.now(), tablasRepo.cargar(), ritmos(corredor), corredor.perfil());
            if (propuesta.isEmpty() || ciclos.ajusteDecidido(cicloId, propuesta.get().semanaObjetivo())) return;
            var p = propuesta.get();
            Object[] opciones = {"Aplicar", "Dejar igual"};
            int elegida = JOptionPane.showOptionDialog(this, com.running.service.analisis.AjusteSemana.texto(p),
                    "Ajustar la semana " + p.semanaObjetivo(), JOptionPane.DEFAULT_OPTION,
                    JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
            if (elegida == JOptionPane.CLOSED_OPTION) return; // sin elegir: se vuelve a proponer la próxima vez
            boolean aplicar = elegida == 0;
            ciclos.guardarAjuste(cicloId, p.semanaObjetivo(), aplicar, p.cambios());
            if (!aplicar) {
                estado.accept("Semana " + p.semanaObjetivo() + ": quedó como estaba.");
                return;
            }
            int fila = Math.max(0, tablaSemanas.getSelectedRow());
            for (SesionGenerada s : p.cambios()) plan = EditorPlan.reemplazar(plan, s);
            analizar();
            mostrarPlan(fila);
            String enPanel = subirPlanAlPanel(zonasDelPlan(corredor));
            estado.accept(("Semana " + p.semanaObjetivo() + " ajustada a "
                    + Math.round(p.kmDespues()) + " km." + enPanel).replace('\n', ' '));
        } catch (SQLException | RuntimeException e) {
            Avisos.error(this, "No se pudo ajustar la semana", e);
        } finally {
            proponiendo = false;
        }
    }

    // ---- archivos ------------------------------------------------------------------------------------------

    private void planAlCelular() {
        if (plan == null) return;
        try {
            Path destino = elegirArchivoParaGuardar("running-plan-c" + cicloId + ".json", "JSON", "json");
            if (destino == null) return;
            var zonas = zonasDelPlan(corredorRepo.cargar());
            var calzado = armarCalzado();
            IntercambioArchivos.exportarPlan(cicloId, plan, zonas, calzado, zapatillas.idsContados(), destino);
            String enPanel = subirPlanAlPanel(cicloId, plan, zonas, calzado);
            estado.accept("Plan guardado en " + destino);
            Avisos.info(this, "Plan al celular", "Listo. Pasá el archivo al celular:\n" + destino + enPanel);
        } catch (SQLException | RuntimeException e) {
            Avisos.error(this, "No se pudo guardar el plan", e);
        }
    }

    private java.util.List<com.running.registro.ZapatillaPlan> armarCalzado() throws SQLException {
        return com.running.service.calculo.ArmadorCalzado.armar(zapatillas.listar(), zapatillas.kmHechos(),
                zapatillas.carpetaFotos());
    }

    private static final String FALLA_PANEL = "\nNo se pudo dejar el plan en el Panel; el archivo quedó guardado igual.";

    /** Deja el plan del ciclo abierto en el buzón del Panel; devuelve el texto para el aviso (vacío si no hay Panel). */
    private String subirPlanAlPanel(java.util.List<com.running.model.Zona> zonas) {
        try {
            return subirPlanAlPanel(cicloId, plan, zonas, armarCalzado());
        } catch (SQLException | RuntimeException e) {
            return FALLA_PANEL;
        }
    }

    /** Deja el plan en el buzón del Panel para que el celular lo baje solo; devuelve el texto para el aviso (vacío si no hay Panel). */
    private String subirPlanAlPanel(long id, PlanGenerado elPlan, java.util.List<com.running.model.Zona> zonas,
                                    java.util.List<com.running.registro.ZapatillaPlan> calzado) {
        try {
            ConexionPanel conexion = conexion();
            if (conexion == null || !conexion.activo()) return "";
            String json = com.running.registro.JsonRunning.aJson(
                    ArmadorPlan.armar(id, elPlan, zonas, calzado, zapatillas.idsContados()));
            return conexion.subirArchivo(IntercambioArchivos.nombrePlanBuzon(id), json)
                    ? "\nTambién quedó en el Panel para el celular."
                    : FALLA_PANEL;
        } catch (SQLException | RuntimeException e) {
            return FALLA_PANEL;
        }
    }

    /**
     * Vuelve a subir el plan del ciclo más reciente (con el calzado al día), sea cual sea el abierto, si el Panel está
     * activo. Devuelve el aviso para la barra de estado si la subida falló o no hay plan; vacío si no hay Panel o si
     * salió bien.
     */
    String reenviarPlanAlPanel() {
        ConexionPanel conexion = conexion();
        if (conexion == null || !conexion.activo()) return "";
        String falla = "No se pudo actualizar el plan en el Panel; el celular tiene el calzado de antes.";
        try {
            List<CicloRepo.Resumen> lista = ciclos.listar();
            long ultimo = lista.isEmpty() ? -1 : lista.get(lista.size() - 1).id();
            Optional<PlanGenerado> cargado = lista.isEmpty() ? Optional.empty() : ciclos.cargar(ultimo);
            if (cargado.isEmpty()) return "Todavía no hay un plan: el celular no tiene el calzado nuevo.";
            return subirPlanAlPanel(ultimo, cargado.get(), zonasDelPlan(corredorRepo.cargar()), armarCalzado())
                    .equals(FALLA_PANEL) ? falla : "";
        } catch (SQLException | RuntimeException e) {
            return falla;
        }
    }

    /**
     * Baja del Panel los registros que subió el celular y los importa (salteando los viejos y los ya importados). Con
     * {@code silencioso} solo avisa en la barra de estado y solo si importó algo; si no, muestra el mismo mensaje que
     * «Importar registro».
     */
    /** Acción principal de la ventana (botón verde de la barra de herramientas). */
    void traerDelCelular() {
        traerDelCelular(false);
    }

    private void traerDelCelular(boolean silencioso) {
        if (panel == null) {
            if (!silencioso) {
                Avisos.info(this, "Traer del celular", "Este perfil no usa el Panel: importá el registro desde un archivo.");
            }
            return;
        }
        ConexionPanel conexion = conexion();
        if (conexion == null || !conexion.activo()) {
            if (!silencioso) {
                Avisos.info(this, "Traer del celular", "El Panel no está activo: configurá la conexión en el menú Panel.");
            }
            return;
        }
        new Thread(() -> {
            var textos = new java.util.LinkedHashMap<String, String>();
            try {
                for (var f : conexion.listarArchivos(IntercambioArchivos.PREFIJO_REGISTRO_BUZON)) {
                    conexion.bajarArchivo(f.nombre()).ifPresent(texto -> textos.put(f.nombre(), texto));
                }
            } catch (RuntimeException e) {
                textos.clear();
            }
            javax.swing.SwingUtilities.invokeLater(() -> importarTraidos(textos, silencioso));
        }, "traer-del-celular").start();
    }

    private void importarTraidos(java.util.Map<String, String> textos, boolean silencioso) {
        try {
            var traidos = IntercambioArchivos.importarDeTextos(textos, registroRepo);
            var lineas = new java.util.ArrayList<String>();
            boolean importo = false;
            for (var t : traidos) {
                if (t.importacion() != null) {
                    importo = true;
                    lineas.add(t.importacion().mensaje() + enviarAlPanel(t.importacion()));
                } else if (!"ya estaba importado".equals(t.omitido())) {
                    lineas.add(t.nombre() + ": " + t.omitido() + ".");
                }
            }
            if (silencioso && !importo) return;
            String aviso = lineas.isEmpty() ? "No hay registros nuevos del celular en el Panel." : String.join("\n", lineas);
            estado.accept(aviso.replace('\n', ' '));
            if (!silencioso) Avisos.info(this, "Traer del celular", aviso);
            if (importo) {
                analizar();
                mostrarPlan(Math.max(0, tablaSemanas.getSelectedRow()));
                proponerAjuste();
            }
        } catch (SQLException | RuntimeException e) {
            if (!silencioso) Avisos.error(this, "No se pudo importar lo del celular", e);
        }
    }

    private void planEnPdf() {
        if (plan == null) return;
        try {
            Path destino = elegirArchivoParaGuardar("plan-c" + cicloId + ".pdf", "PDF", "pdf");
            if (destino == null) return;
            Corredor c = corredorRepo.cargar();
            PlanPdf.exportar(plan, ritmos(c), c.perfil(), zonasDelPlan(c), destino);
            estado.accept("PDF guardado en " + destino);
            Avisos.info(this, "Plan en PDF", "Listo:\n" + destino);
        } catch (SQLException | RuntimeException e) {
            Avisos.error(this, "No se pudo guardar el PDF", e);
        }
    }

    private void importarRegistro() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Importar registro del celular");
        fc.setFileFilter(new FileNameExtensionFilter("Registro (*.json)", "json"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            var registro = IntercambioArchivos.leerRegistro(fc.getSelectedFile().toPath());
            if (registroRepo.esMasViejoQueElImportado(registro) && JOptionPane.showConfirmDialog(this,
                    "Este registro se exportó el " + registro.exportado().replace('T', ' ') + ", antes que el último que"
                            + " importaste de este ciclo.\nSi lo importás, vuelven atrás las correcciones y reaparecen las"
                            + " salidas que borraste después.\n¿Importar igual?", "Registro más viejo",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
            IntercambioArchivos.Importacion r = IntercambioArchivos.importarRegistro(registro, registroRepo);
            // Ya está guardado: el panel es aparte y un error suyo no deshace la importación
            String aviso = r.mensaje() + enviarAlPanel(r);
            estado.accept(aviso);
            Avisos.info(this, "Importar registro", aviso);
            analizar();
            mostrarPlan(Math.max(0, tablaSemanas.getSelectedRow()));
            proponerAjuste();
        } catch (SQLException | RuntimeException e) {
            Avisos.error(this, "No se pudo importar el registro", e);
        }
    }

    /** La conexión con el Panel; null si este perfil no lo usa (solo lo usa el primero). */
    private ConexionPanel conexion() {
        return panel == null ? null : panel.get();
    }

    /** Manda las salidas importadas al panel; devuelve el texto para el aviso (vacío si no hay panel activo). */
    private String enviarAlPanel(IntercambioArchivos.Importacion importacion) {
        try {
            ConexionPanel conexion = conexion();
            if (conexion == null || !conexion.activo() || importacion.registro() == null) return "";
            PlanArchivo delPlan = null;
            if (plan != null) {
                delPlan = ArmadorPlan.armar(cicloId, plan, zonasDelPlan(corredorRepo.cargar()));
            }
            String mensaje = EnvioRegistro.mensaje(EnvioRegistro.enviar(conexion, importacion.registro(), delPlan,
                    System.currentTimeMillis()));
            return mensaje == null ? "" : "\n" + mensaje;
        } catch (SQLException | RuntimeException e) {
            return "\nNo se pudo mandar al panel; el registro quedó importado igual.";
        }
    }

    /** Pide dónde guardar; null si cancela. Pregunta antes de reemplazar un archivo que ya existe. */
    private Path elegirArchivoParaGuardar(String nombre, String descripcion, String extension) {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter(descripcion + " (*." + extension + ")", extension));
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), nombre));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return null;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith("." + extension)) f = new File(f.getParentFile(), f.getName() + "." + extension);
        if (f.exists() && JOptionPane.showConfirmDialog(this, "El archivo " + f.getName() + " ya existe. ¿Reemplazarlo?",
                "Guardar", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return null;
        }
        return f.toPath();
    }
}
