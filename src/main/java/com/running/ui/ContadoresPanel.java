package com.running.ui;

import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.service.analisis.ProgresoCiclo;
import com.running.service.calculo.EntradaPlan;
import com.running.service.calculo.Textos;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Recuadro «Resumen» del ciclo: cuántas semanas y salidas, cuánto se planeó, cuánto se hizo. */
final class ContadoresPanel extends JPanel {

    private final JPanel filas = new JPanel(new GridBagLayout());

    ContadoresPanel() {
        super(new BorderLayout());
        setBorder(Estilo.bordeFino());
        JLabel titulo = new JLabel("Resumen");
        titulo.setFont(titulo.getFont().deriveFont(java.awt.Font.BOLD));
        titulo.setOpaque(true);
        titulo.setBackground(Estilo.CABECERA);
        titulo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Estilo.BORDE), BorderFactory.createEmptyBorder(5, 8, 5, 8)));
        add(titulo, BorderLayout.NORTH);
        filas.setBackground(Estilo.PANEL);
        filas.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(filas, BorderLayout.CENTER);
        vaciar();
    }

    void vaciar() {
        filas.removeAll();
        agregar(0, "Todavía no hay un plan.", "");
        filas.revalidate();
        filas.repaint();
    }

    /** {@code datos} puede ser null si no se pudo analizar lo hecho. */
    void mostrar(PlanGenerado plan, ProgresoCiclo.Datos datos, LocalDate hoy) {
        filas.removeAll();
        int i = 0;
        LocalDate carrera = plan.parametros().carrera();
        long dias = ChronoUnit.DAYS.between(hoy, carrera);
        agregar(i++, "Carrera", EntradaPlan.formatearFecha(carrera));
        agregar(i++, "Faltan", dias > 0 ? dias + (dias == 1 ? " día" : " días") : dias == 0 ? "es hoy" : "ya pasó");
        agregar(i++, "Semanas", String.valueOf(plan.semanas().size()));
        agregar(i++, "Salidas planeadas", String.valueOf(plan.semanas().stream()
                .mapToLong(s -> s.sesiones().stream().filter(x -> x.dia().rol() != com.running.service.calculo.RolDia.CARRERA).count()).sum()));
        double planilla = plan.semanas().stream().mapToDouble(SemanaPlan::planillaKm).sum();
        agregar(i++, "Planilla total", Textos.km(planilla));
        agregar(i++, "Pico semanal", Textos.km(plan.semanas().stream().mapToDouble(SemanaPlan::planillaKm)
                .max().orElse(0)));
        if (datos == null) {
            agregar(i, "Hecho", "—");
        } else {
            ProgresoCiclo.Totales t = datos.totales();
            agregar(i++, "Salidas hechas", String.valueOf(t.salidas()));
            agregar(i++, "Km hechos", Textos.km(t.kmHechos()) + " · " + Textos.duracion(t.minutosHechos()));
            agregar(i++, "Cumplimiento (ciclo completo)", Textos.porcentaje(t.cumplimiento()));
            agregar(i++, "Cumplimiento hasta hoy", TextosProgreso.cumplimientoHastaHoy(t));
            if (t.fueraDelPlan().salidas() > 0) {
                agregar(i++, "Fuera del plan", TextosProgreso.fueraDelPlan(t.fueraDelPlan()));
            }
            agregar(i, "Suave (estimado)", t.balanceEstimado() == null ? "—" : Textos.porcentaje(t.balanceEstimado()));
        }
        filas.revalidate();
        filas.repaint();
    }

    private void agregar(int fila, String etiqueta, String valor) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = fila;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(2, 0, 2, 12);
        JLabel e = new JLabel(etiqueta);
        e.setForeground(Estilo.GRIS);
        filas.add(e, c);
        c.weightx = 1;
        c.insets = new Insets(2, 0, 2, 0);
        filas.add(new JLabel(valor), c);
    }
}
