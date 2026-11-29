package com.running.app.ui;

import android.app.Activity;
import android.widget.Toast;

import com.running.app.App;
import com.running.app.datos.SincronizacionPanel;
import com.running.app.red.BuzonPanel;
import com.running.registro.PlanArchivo;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Lanza la sincronización con el Panel en un hilo: sube los registros pendientes, manda las salidas al Panel y baja los planes nuevos. Sin conexión configurada no hace nada. */
final class SyncPanel {

    private static final AtomicBoolean corriendo = new AtomicBoolean();

    private SyncPanel() {}

    static void lanzar(Activity actividad) {
        String url = App.almacen().panelUrl();
        String token = App.almacen().panelToken();
        if (url == null || token == null || url.isEmpty() || token.isEmpty()) return;
        if (!corriendo.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                SincronizacionPanel s = new SincronizacionPanel(App.almacen(), new BuzonPanel(url, token));
                s.subirPendientes();
                for (PlanArchivo plan : App.almacen().planes()) {
                    s.publicarSalidas(App.almacen().registro(plan.cicloId()), plan);
                }
                List<Long> nuevos = s.bajarPlanes();
                if (!nuevos.isEmpty()) {
                    actividad.runOnUiThread(() -> {
                        Toast.makeText(actividad, "Plan nuevo de la PC", Toast.LENGTH_LONG).show();
                        if (actividad instanceof MainActivity) ((MainActivity) actividad).recargarPestana();
                    });
                }
            } catch (RuntimeException e) {
                // los errores de red no se muestran: se reintenta la próxima vez
            } finally {
                corriendo.set(false);
            }
        }).start();
    }
}
