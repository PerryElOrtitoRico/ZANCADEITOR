package com.running.service.analisis;

import com.running.model.Fase;
import com.running.model.PerfilVelocidad;
import com.running.model.PlanGenerado;
import com.running.model.RitmosMcMillan;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.registro.AnotacionSesion;
import com.running.service.calculo.EditorPlan;
import com.running.service.calculo.MenuSalidas;
import com.running.service.calculo.RolDia;
import com.running.service.calculo.Tablas;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Propone ajustar el volumen de la semana siguiente a la última terminada según lo que pasó en ella: si se hizo poco,
 * si se terminó destruido o si quedó corta. Solo cambia el nivel de los rodajes y la larga que todavía no se hicieron;
 * la calidad queda igual. Ver docs/superpowers/plans/2026-12-01-plan-que-se-adapta.md.
 */
public final class AjusteSemana {

    static final double CUMPLIMIENTO_POCO = 0.8;
    static final double CUMPLIMIENTO_CORTO = 0.95;
    static final double MARGEN_POCO = 1.1;
    static final double PISO = 0.7;
    static final double FACTOR_DESTRUIDO = 0.85;
    static final double FACTOR_CORTO = 1.05;

    /**
     * {@code cambios} son las sesiones de la semana objetivo con su nivel nuevo (mismo id y día); {@code kmDespues} es
     * la planilla de esa semana con los cambios.
     */
    public record Propuesta(int semanaEvaluada, int semanaObjetivo, String motivo, double kmAntes, double kmDespues,
                            List<SesionGenerada> cambios) {}

    private AjusteSemana() {}

    /** @param anotaciones por id de sesión (puede faltar alguna) */
    public static Optional<Propuesta> proponer(PlanGenerado plan, ProgresoCiclo.Datos datos,
                                               Map<String, AnotacionSesion> anotaciones, LocalDate hoy, Tablas t,
                                               RitmosMcMillan r, PerfilVelocidad perfil) {
        List<SemanaPlan> semanas = plan.semanas();
        int e = -1;
        for (int i = 0; i < semanas.size(); i++) {
            if (semanas.get(i).semana().lunes().plusDays(6).isBefore(hoy)) e = i;
        }
        if (e < 0 || e + 1 >= semanas.size()) return Optional.empty();
        SemanaPlan evaluada = semanas.get(e);
        SemanaPlan objetivo = semanas.get(e + 1);
        int numE = evaluada.semana().numero();
        ResumenSemana res = datos.semanas().stream().filter(s -> s.semana() == numE).findFirst().orElse(null);
        if (res == null || res.planillaKm() <= 0 || objetivo.planillaKm() <= 0) return Optional.empty();

        int destruidas = 0;
        int conFinal = 0;
        boolean todasBien = true;
        for (SesionGenerada s : evaluada.sesiones()) {
            AnotacionSesion a = anotaciones.get(s.id());
            ProgresoCiclo.Hecho h = datos.hechoPorSesion().get(s.id());
            Integer termine = a != null && a.comoTermine() != null ? a.comoTermine() : h == null ? null : h.comoTermine();
            Integer llegue = a == null ? null : a.comoLlegue();
            if ((termine != null && termine <= 2) || (llegue != null && llegue <= 2)) destruidas++;
            if (termine != null) {
                conFinal++;
                if (termine < 4) todasBien = false;
            }
        }

        double factor;
        String motivo;
        boolean poco = res.cumplimiento() < CUMPLIMIENTO_POCO;
        boolean destruido = destruidas >= 2;
        if (poco || destruido) {
            double fPoco = poco ? clamp(res.hechoKm() * MARGEN_POCO / objetivo.planillaKm(), PISO, 1) : 1;
            double fDestruido = destruido ? FACTOR_DESTRUIDO : 1;
            factor = Math.min(fPoco, fDestruido);
            motivo = fPoco <= fDestruido
                    ? String.format(Locale.ROOT, "Semana %d: hiciste %s de %s km.", numE, km(res.hechoKm()),
                    km(res.planillaKm()))
                    : String.format(Locale.ROOT, "Semana %d: terminaste o llegaste cansado o destruido %d veces.",
                    numE, destruidas);
        } else if (res.cumplimiento() >= CUMPLIMIENTO_CORTO && conFinal > 0 && todasBien && destruidas == 0
                && objetivo.semana().fase() != Fase.TAPER) {
            factor = FACTOR_CORTO;
            motivo = String.format(Locale.ROOT, "Semana %d: cumpliste todo (%s de %s km) y terminaste bien.", numE,
                    km(res.hechoKm()), km(res.planillaKm()));
        } else {
            return Optional.empty();
        }

        List<SesionGenerada> ajustables = new ArrayList<>();
        double fijos = 0;
        double kmAjustables = 0;
        for (SesionGenerada s : objetivo.sesiones()) {
            RolDia rol = s.dia().rol();
            if (rol == RolDia.CARRERA) continue;
            boolean ajustable = (rol == RolDia.RODAJE || rol == RolDia.LARGA) && !datos.hechoPorSesion().containsKey(s.id());
            if (ajustable) {
                ajustables.add(s);
                kmAjustables += s.salida().km();
            } else {
                fijos += s.salida().km();
            }
        }
        if (ajustables.isEmpty() || kmAjustables <= 0) return Optional.empty();
        double escala = Math.max(0, objetivo.planillaKm() * factor - fijos) / kmAjustables;

        List<SesionGenerada> cambios = new ArrayList<>();
        List<SesionGenerada> nuevas = new ArrayList<>();
        for (SesionGenerada s : objetivo.sesiones()) {
            SesionGenerada nueva = s;
            if (ajustables.contains(s)) {
                int nivel = MenuSalidas.nivelMasCercanoKm(s.salida().tipo(), s.salida().km() * escala, t, r, perfil);
                if (nivel != s.salida().nivel()) {
                    nueva = EditorPlan.editar(s, s.salida().tipo(), nivel, t, r, perfil);
                    cambios.add(nueva);
                }
            }
            nuevas.add(nueva);
        }
        if (cambios.isEmpty()) return Optional.empty();
        double despues = EditorPlan.recalcular(objetivo, nuevas).planillaKm();
        return Optional.of(new Propuesta(numE, objetivo.semana().numero(), motivo, objetivo.planillaKm(), despues,
                List.copyOf(cambios)));
    }

    /** El texto del aviso para el usuario. */
    public static String texto(Propuesta p) {
        String verbo = p.kmDespues() < p.kmAntes() ? "bajar" : "subir";
        return p.motivo() + "\nPropongo " + verbo + " la semana " + p.semanaObjetivo() + " de " + km(p.kmAntes())
                + " a " + km(p.kmDespues()) + " km (rodajes y larga; la calidad queda igual).";
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static String km(double km) {
        return String.format(Locale.ROOT, "%.0f", km);
    }
}
