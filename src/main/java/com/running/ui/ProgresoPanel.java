package com.running.ui;

import com.francos.ui.EstadoVacio;
import com.francos.ui.Recuadro;
import com.running.model.Corredor;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.Zona;
import com.running.model.Zonas;
import com.running.service.analisis.Marca;
import com.running.service.analisis.ProgresoCiclo;
import com.running.service.analisis.ResumenSemana;
import com.running.service.calculo.EntradaCorredor;
import com.running.service.calculo.EntradaPlan;
import com.running.service.calculo.Textos;
import com.running.service.datos.CicloRepo;
import com.running.service.datos.CorredorRepo;
import com.running.service.datos.RegistroRepo;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;

/**
 * Pestaña Progreso: lo hecho de un ciclo contra su plan, con tarjetas de resumen, cumplimiento, carga, balance
 * estimado y evolución de marcas.
 */
final class ProgresoPanel extends JPanel implements Recargable {

    private static final String[] COLUMNAS = {"Sem", "Fase", "Planilla (km)", "Hecho (km)", "Cumplimiento", "Tiempo hecho",
            "Suave % plan (estimado)", "Suave % hecho (estimado)"};
    private static final String[] COLUMNAS_MARCAS = {"Distancia", "Ritmo", "Fecha", "Origen"};

    private final CicloRepo ciclos;
    private final CorredorRepo corredorRepo;
    private final RegistroRepo registroRepo;
    private final Consumer<String> estado;

    private final JComboBox<OpcionCiclo> comboCiclo = new JComboBox<>();
    private final JLabel mensaje = new JLabel(" ");
    private final JPanel tarjetas = new JPanel(new GridLayout(0, 4, 8, 8));
    private final JTabbedPane graficos = new JTabbedPane();
    private final JPanel panelCumplimiento = new JPanel(new BorderLayout());
    private final JPanel panelCarga = new JPanel(new BorderLayout());
    private final JPanel panelBalance = new JPanel(new BorderLayout());
    private final JPanel panelMarcas = new JPanel(new BorderLayout());
    private final List<Object[]> filasSemanas = new ArrayList<>();
    private final List<Object[]> filasMarcas = new ArrayList<>();
    private final TablaEditable tablaSemanas = TablaDatos.crear(COLUMNAS, filasSemanas);
    private final TablaEditable tablaMarcas = TablaDatos.crear(COLUMNAS_MARCAS, filasMarcas);
    private boolean actualizando;

    ProgresoPanel(CicloRepo ciclos, CorredorRepo corredorRepo, RegistroRepo registroRepo, Consumer<String> estado,
                  Runnable irAPlan) {
        super(new CardLayout());
        this.ciclos = ciclos;
        this.corredorRepo = corredorRepo;
        this.registroRepo = registroRepo;
        this.estado = estado;
        JPanel datos = new JPanel(new BorderLayout(0, 8));
        datos.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        add(datos, "datos");
        add(new EstadoVacio("Todavía no hay ciclos",
                "Acá vas a ver lo que corriste contra lo planeado: cumplimiento, volumen, balance y marcas. "
                        + "Empezá generando un plan.", "Generar un plan", irAPlan), "vacio");

        JPanel marcas = new JPanel(new BorderLayout(0, 8));
        marcas.add(panelMarcas, BorderLayout.CENTER);
        JScrollPane spMarcas = new JScrollPane(tablaMarcas);
        spMarcas.setBorder(Estilo.bordeFino());
        spMarcas.setPreferredSize(new java.awt.Dimension(400, 110));
        marcas.add(spMarcas, BorderLayout.SOUTH);
        graficos.addTab("Cumplimiento", panelCumplimiento);
        graficos.addTab("Carga", panelCarga);
        graficos.addTab("Balance (estimado)", panelBalance);
        graficos.addTab("Marcas", marcas);

        JScrollPane spSemanas = new JScrollPane(tablaSemanas);
        spSemanas.setBorder(Estilo.bordeFino());
        spSemanas.setPreferredSize(new java.awt.Dimension(600, 150));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, graficos, spSemanas);
        split.setResizeWeight(0.7);
        split.setBorder(null);

        JPanel arriba = new JPanel(new BorderLayout(0, 8));
        JPanel selector = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        selector.add(new JLabel("Ciclo:"));
        selector.add(comboCiclo);
        mensaje.setForeground(Estilo.gris());
        selector.add(mensaje);
        arriba.add(selector, BorderLayout.NORTH);
        arriba.add(tarjetas, BorderLayout.CENTER);
        datos.add(arriba, BorderLayout.NORTH);
        datos.add(split, BorderLayout.CENTER);

        comboCiclo.addActionListener(e -> {
            if (!actualizando) mostrar();
        });
        recargar();
    }

    @Override
    public void recargar() {
        try {
            OpcionCiclo previa = (OpcionCiclo) comboCiclo.getSelectedItem();
            List<CicloRepo.Resumen> lista = ciclos.listar();
            actualizando = true;
            try {
                comboCiclo.removeAllItems();
                for (CicloRepo.Resumen r : lista) {
                    OpcionCiclo o = OpcionCiclo.de(r);
                    comboCiclo.addItem(o);
                    boolean esElUltimo = r == lista.get(lista.size() - 1);
                    if (previa == null ? esElUltimo : previa.id().equals(r.id())) comboCiclo.setSelectedItem(o);
                }
            } finally {
                actualizando = false;
            }
        } catch (SQLException | RuntimeException e) {
            actualizando = false;
            limpiar("No se pudieron leer los ciclos: " + e.getMessage());
            return;
        }
        mostrar();
    }

    private void limpiar(String texto) {
        mensaje.setText(texto);
        tarjetas.removeAll();
        for (JPanel p : new JPanel[]{panelCumplimiento, panelCarga, panelBalance, panelMarcas}) p.removeAll();
        filasSemanas.clear();
        filasMarcas.clear();
        tablaSemanas.refrescar();
        tablaMarcas.refrescar();
        revalidate();
        repaint();
    }

    private void mostrar() {
        OpcionCiclo o = (OpcionCiclo) comboCiclo.getSelectedItem();
        ((CardLayout) getLayout()).show(this, o == null ? "vacio" : "datos");
        if (o == null) {
            limpiar(" ");
            return;
        }
        PlanGenerado plan;
        ProgresoCiclo.Datos datos;
        Corredor corredor;
        try {
            plan = ciclos.cargar(o.id()).orElse(null);
            if (plan == null) {
                limpiar("El ciclo " + o.id() + " ya no existe.");
                return;
            }
            corredor = corredorRepo.cargar();
            datos = ProgresoCiclo.calcular(o.id(), plan, registroRepo.listar(o.id()));
        } catch (SQLException | RuntimeException e) {
            // Un registro con fecha inválida llega acá: se muestra el motivo en vez de dejar la pestaña rota
            limpiar("No se pudo analizar lo hecho: " + e.getMessage());
            return;
        }
        mensaje.setText(datos.totales().salidas() == 0
                ? "Todavía no hay salidas hechas en este ciclo. Traelas del celular desde Plan." : " ");
        dibujarTarjetas(datos.totales());
        dibujarGraficos(plan, datos);
        llenarTablas(plan, datos, corredor);
        revalidate();
        repaint();
        estado.accept("Progreso del ciclo " + o.id() + ".");
    }

    // ---- tarjetas ------------------------------------------------------------------------------------------

    private void dibujarTarjetas(ProgresoCiclo.Totales t) {
        tarjetas.removeAll();
        tarjetas.add(tarjeta("Salidas hechas", String.valueOf(t.salidas())));
        tarjetas.add(tarjeta("Km hechos", Textos.km(t.kmHechos())));
        tarjetas.add(tarjeta("Km planeados", Textos.km(t.kmPlanilla())));
        tarjetas.add(tarjeta("Cumplimiento (ciclo completo)", Textos.porcentaje(t.cumplimiento())));
        tarjetas.add(tarjeta("Cumplimiento hasta hoy", TextosProgreso.cumplimientoHastaHoy(t)));
        tarjetas.add(tarjeta("Tiempo hecho", Textos.duracion(t.minutosHechos())));
        tarjetas.add(tarjeta("Suave (estimado)", t.balanceEstimado() == null ? "—"
                : Textos.porcentaje(t.balanceEstimado())));
        if (t.fueraDelPlan().salidas() > 0) {
            tarjetas.add(tarjeta("Fuera del plan", TextosProgreso.fueraDelPlan(t.fueraDelPlan())));
        }
    }

    /** Recuadro con el número grande y la unidad en gris («42,0» «km»): se corta en el primer espacio. */
    private static Recuadro tarjeta(String titulo, String valor) {
        Recuadro r = new Recuadro(titulo);
        int espacio = valor.indexOf(' ');
        r.setValor(espacio < 0 ? valor : valor.substring(0, espacio), espacio < 0 ? null : valor.substring(espacio + 1));
        return r;
    }

    // ---- gráficos y tablas ---------------------------------------------------------------------------------

    private void dibujarGraficos(PlanGenerado plan, ProgresoCiclo.Datos datos) {
        List<String> semanas = new ArrayList<>();
        int n = plan.semanas().size();
        double[] cumplimiento = new double[n];
        double[] teoria = new double[n];
        double[] planilla = new double[n];
        double[] hecho = new double[n];
        double[] bajaPlan = new double[n];
        double[] bajaHecho = new double[n];
        for (int i = 0; i < n; i++) {
            SemanaPlan s = plan.semanas().get(i);
            ResumenSemana r = datos.semanas().get(i);
            semanas.add("S" + s.semana().numero());
            cumplimiento[i] = Math.round(r.cumplimiento() * 1000) / 10.0;
            teoria[i] = Math.round(s.teoriaKm() * 10) / 10.0;
            planilla[i] = Math.round(s.planillaKm() * 10) / 10.0;
            hecho[i] = Math.round(r.hechoKm() * 10) / 10.0;
            bajaPlan[i] = s.planillaKm() > 0 ? Math.round(s.balanceBaja() * 1000) / 10.0 : Double.NaN;
            bajaHecho[i] = r.evaluable() > 0 ? Math.round(r.balanceEstimado() * 1000) / 10.0 : Double.NaN;
        }
        reemplazar(panelCumplimiento, Graficos.barras("Cumplimiento por semana (hecho / planilla)", "%", semanas,
                Map.of("Cumplimiento", cumplimiento)));
        Map<String, double[]> carga = new LinkedHashMap<>();
        carga.put("Teoría", teoria);
        carga.put("Planilla", planilla);
        carga.put("Hecho", hecho);
        reemplazar(panelCarga, Graficos.barras("Volumen por semana", "km", semanas, carga));
        Map<String, double[]> balance = new LinkedHashMap<>();
        balance.put("Plan (estimado)", bajaPlan);
        balance.put("Hecho (estimado)", bajaHecho);
        reemplazar(panelBalance, Graficos.lineas("Balance estimado: % del tiempo suave", "% en Z1 y Z2",
                semanas, balance, 0, 100));

        Map<String, List<Marca>> marcas = new LinkedHashMap<>();
        datos.evolucionMarcas().forEach((km, lista) -> marcas.put(EntradaCorredor.formatearKm(km) + " km", lista));
        if (marcas.isEmpty()) {
            panelMarcas.removeAll();
            panelMarcas.add(new JLabel("Todavía no hay carreras, tempos ni salidas extra de 5, 10, 21,1 o 42,2 km.",
                    SwingConstants.CENTER), BorderLayout.CENTER);
        } else {
            reemplazar(panelMarcas, Graficos.marcas("Evolución de las marcas", marcas));
        }
    }

    private static void reemplazar(JPanel panel, java.awt.Component grafico) {
        panel.removeAll();
        panel.add(grafico, BorderLayout.CENTER);
    }

    private void llenarTablas(PlanGenerado plan, ProgresoCiclo.Datos datos, Corredor corredor) {
        filasSemanas.clear();
        for (int i = 0; i < plan.semanas().size(); i++) {
            SemanaPlan s = plan.semanas().get(i);
            ResumenSemana r = datos.semanas().get(i);
            boolean hay = r.hechoKm() > 0;
            filasSemanas.add(new Object[]{s.semana().numero(), Textos.nombre(s.semana().fase()),
                    Textos.km(s.planillaKm()), Textos.km(r.hechoKm()), hay ? Textos.porcentaje(r.cumplimiento()) : "—",
                    Textos.duracion(r.minutosHechos()),
                    s.planillaKm() > 0 ? Textos.porcentaje(s.balanceBaja()) : "—",
                    r.evaluable() > 0 ? Textos.porcentaje(r.balanceEstimado()) : "—"});
        }
        tablaSemanas.refrescar();

        filasMarcas.clear();
        datos.evolucionMarcas().forEach((km, lista) -> {
            Marca mejor = lista.get(lista.size() - 1);
            filasMarcas.add(new Object[]{EntradaCorredor.formatearKm(km) + " km",
                    EntradaCorredor.formatearRitmo(mejor.ritmoSegKm()) + " /km",
                    EntradaPlan.formatearFecha(java.time.LocalDate.parse(mejor.fecha())), "Mejor del ciclo"});
        });
        corredor.marcasManual().forEach((km, ritmo) -> filasMarcas.add(new Object[]{EntradaCorredor.formatearKm(km) + " km",
                EntradaCorredor.formatearRitmo(ritmo) + " /km", "—", "Cargada a mano"}));
        tablaMarcas.refrescar();
    }
}
