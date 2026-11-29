package com.running.app.datos;

import com.running.app.logica.Exportacion;
import com.running.app.logica.NombresBuzon;
import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Sube los registros pendientes y baja los planes nuevos por el buzón del Panel. Corre en un hilo, nunca en el de la UI;
 * los errores no se muestran (cada paso se reintenta la próxima vez).
 */
public final class SincronizacionPanel {

    private final Almacen almacen;
    private final Buzon buzon;

    public SincronizacionPanel(Almacen almacen, Buzon buzon) {
        this.almacen = almacen;
        this.buzon = buzon;
    }

    /**
     * Sube cada ciclo marcado como pendiente ({@code zancadeitor-registro-<ciclo>}). Un ciclo queda desmarcado solo si
     * se subió; si algo falla vuelve a quedar pendiente. Devuelve cuántos subió.
     */
    public int subirPendientes() {
        int subidos = 0;
        for (Long ciclo : almacen.pendientesPanel()) {
            boolean subido = false;
            try {
                almacen.marcarPendientePanel(ciclo, false);
                String json = Exportacion.contenido(Exportacion.sellar(almacen.registro(ciclo), ciclo, LocalDateTime.now()));
                subido = buzon.subir(NombresBuzon.registro(ciclo), json);
            } catch (IOException | RuntimeException e) {
                subido = false;
            }
            if (subido) {
                subidos++;
            } else {
                try { almacen.marcarPendientePanel(ciclo, true); } catch (IOException e) { /* se reintenta al próximo guardado */ }
            }
        }
        return subidos;
    }

    /**
     * Baja los planes del Panel más nuevos que el último bajado de cada ciclo, los valida y los guarda. Devuelve los
     * ciclos de los planes guardados.
     */
    public List<Long> bajarPlanes() {
        List<Long> nuevos = new ArrayList<>();
        for (String[] f : buzon.listar(NombresBuzon.PREFIJO_PLAN)) {
            Long ciclo = NombresBuzon.cicloDePlan(f[0]);
            if (ciclo == null) continue;
            long remoto;
            try { remoto = Long.parseLong(f[1]); } catch (NumberFormatException e) { continue; }
            if (remoto <= almacen.planBajado(ciclo)) continue;
            String json = buzon.bajar(f[0]);
            if (json == null) continue;
            try {
                PlanArchivo plan = JsonRunning.planDeJson(json);
                if (plan.cicloId() != ciclo) continue;
                almacen.guardarPlan(plan);
                almacen.planBajado(ciclo, remoto);
                if (almacen.activo() == null) almacen.activar(ciclo);
                nuevos.add(ciclo);
            } catch (IllegalArgumentException | IOException e) {
                // plan que no sirve: se saltea
            }
        }
        return nuevos;
    }
}
