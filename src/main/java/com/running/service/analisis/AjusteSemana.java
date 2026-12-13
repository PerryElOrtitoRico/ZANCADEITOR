package com.running.service.analisis;

import com.running.model.PerfilVelocidad;
import com.running.model.PlanGenerado;
import com.running.model.RitmosMcMillan;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSemana;
import com.running.registro.AnotacionSesion;
import com.running.service.calculo.EditorPlan;
import com.running.service.calculo.Escalon;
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
 * Propone, si en la última semana terminada se hizo poco o se terminó destruido, repetir en la siguiente el volumen
 * de esa y correr la rampa (las subidas que quedan de la fase suben desde ahí). Si quedó corta no propone nada.
 * Solo cambia el nivel de los rodajes y la larga que todavía no se hicieron; la calidad queda igual. Ver docs/superpowers/plans/2026-12-01-plan-que-se-adapta.md.
 */
public final class AjusteSemana {

    static final double CUMPLIMIENTO_POCO = 0.8;
    static final double CUMPLIMIENTO_CORTO = 0.95;

    /**
     * {@code cambios} son las sesiones (de la semana objetivo y de las siguientes que cambian) con su nivel nuevo
     * (mismo id y día); {@code kmAntes} y {@code kmDespues} son la planilla de la semana objetivo.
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

        boolean poco = res.cumplimiento() < CUMPLIMIENTO_POCO;
        boolean destruido = destruidas >= 2;
        if (!poco && !destruido) return Optional.empty();
        String motivo = poco
                ? String.format(Locale.ROOT, "Semana %d: hiciste %s de %s km.", numE, km(res.hechoKm()),
                km(res.planillaKm()))
                : String.format(Locale.ROOT, "Semana %d: terminaste o llegaste cansado o destruido %d veces.", numE,
                destruidas);

        List<TipoSemana> tipos = new ArrayList<>();
        double[] km = new double[semanas.size()];
        for (int i = 0; i < km.length; i++) {
            tipos.add(semanas.get(i).tipo());
            km[i] = semanas.get(i).planillaKm();
        }
        if (tipos.get(e + 1) != TipoSemana.SUBIDA) return Optional.empty();
        double[] nuevo = Escalon.correr(semanas.stream().map(SemanaPlan::semana).toList(), tipos, km, e + 1,
                t.escalon().descarga());

        List<SesionGenerada> cambios = new ArrayList<>();
        double despues = objetivo.planillaKm();
        for (int i = e + 1; i < km.length; i++) {
            if (Math.abs(nuevo[i] - km[i]) < 1e-9) continue;
            List<SesionGenerada> nuevas = escalar(semanas.get(i), nuevo[i], datos, t, r, perfil, cambios);
            if (i == e + 1) despues = EditorPlan.recalcular(objetivo, nuevas).planillaKm();
        }
        if (cambios.isEmpty()) return Optional.empty();
        return Optional.of(new Propuesta(numE, objetivo.semana().numero(), motivo, objetivo.planillaKm(), despues,
                List.copyOf(cambios)));
    }

    /** Lleva la semana a {@code kmNuevo} cambiando solo rodajes y larga no hechos; agrega a {@code cambios} lo que cambia. */
    private static List<SesionGenerada> escalar(SemanaPlan sem, double kmNuevo, ProgresoCiclo.Datos datos, Tablas t,
                                                RitmosMcMillan r, PerfilVelocidad perfil, List<SesionGenerada> cambios) {
        List<SesionGenerada> ajustables = new ArrayList<>();
        double fijos = 0;
        double kmAjustables = 0;
        for (SesionGenerada s : sem.sesiones()) {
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
        if (ajustables.isEmpty() || kmAjustables <= 0) return sem.sesiones();
        double escala = Math.max(0, kmNuevo - fijos) / kmAjustables;
        List<SesionGenerada> nuevas = new ArrayList<>();
        for (SesionGenerada s : sem.sesiones()) {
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
        return nuevas;
    }

    /** El texto del aviso para el usuario. */
    public static String texto(Propuesta p) {
        return p.motivo() + "\nPropongo repetir en la semana " + p.semanaObjetivo() + " el volumen de la semana "
                + p.semanaEvaluada() + " (" + km(p.kmDespues()) + " km en vez de " + km(p.kmAntes())
                + ") y correr la rampa: las semanas que quedan de la fase suben desde ahí.";
    }

    private static String km(double km) {
        return String.format(Locale.ROOT, "%.0f", km);
    }
}
