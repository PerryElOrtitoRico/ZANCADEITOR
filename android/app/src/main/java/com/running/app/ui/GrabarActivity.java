package com.running.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;

import com.running.app.App;
import com.running.app.R;
import com.running.app.grabacion.DiarioGrabacion;
import com.running.app.grabacion.Frases;
import com.running.app.grabacion.Recorrido;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pantalla de la grabación: pide los permisos, arranca {@link GrabacionService} y muestra lo que va grabando. Salir de
 * la pantalla no corta la grabación (se vuelve desde la notificación o desde Inicio).
 */
public class GrabarActivity extends AppCompatActivity {

    /** Id de la sesión del plan activo que se va a correr (con guía); sin él, salida libre. */
    public static final String EXTRA_SESION = "sesion";
    /** true: sigue la grabación que quedó en el diario. */
    public static final String EXTRA_RECUPERAR = "recuperar";

    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable refrescar = new Runnable() {
        @Override
        public void run() {
            mostrar();
            reloj.postDelayed(this, 500);
        }
    };

    private TextView estadoGps;
    private TextView tiempo;
    private TextView distancia;
    private TextView ritmos;
    private TextView fc;
    private TextView guia;
    private Button empezar;
    private Button pausa;
    private DiarioGrabacion.Rearmado aRecuperar;
    private boolean arrancado;

    private final ActivityResultLauncher<String[]> permisos =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), this::alResponderPermisos);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_grabar);
        Bordes.abajo(findViewById(R.id.desplazable), null);
        Toolbar barra = findViewById(R.id.barra_grabar);
        barra.setNavigationOnClickListener(v -> finish());
        estadoGps = findViewById(R.id.estado_gps);
        tiempo = findViewById(R.id.tiempo);
        distancia = findViewById(R.id.distancia);
        ritmos = findViewById(R.id.ritmos);
        fc = findViewById(R.id.fc);
        guia = findViewById(R.id.guia);
        empezar = findViewById(R.id.empezar);
        pausa = findViewById(R.id.pausa);
        empezar.setOnClickListener(v -> empezar());
        pausa.setOnClickListener(v -> pausaOSeguir());
        findViewById(R.id.terminar).setOnClickListener(v -> terminar());

        if (GrabacionService.actual() != null) {
            arrancado = true; // se volvió a una grabación en curso
        } else {
            if (getIntent().getBooleanExtra(EXTRA_RECUPERAR, false)) {
                try {
                    aRecuperar = new DiarioGrabacion(App.almacen().archivoDiario()).leer();
                } catch (IOException e) {
                    Dialogos.aviso(this, "No se pudo leer la grabación", String.valueOf(e.getMessage()));
                    return;
                }
            }
            pedirPermisos();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloj.post(refrescar);
    }

    @Override
    protected void onPause() {
        reloj.removeCallbacks(refrescar);
        super.onPause();
    }

    // ---------- arranque ----------

    private void pedirPermisos() {
        List<String> pedir = new ArrayList<>(List.of(Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION));
        if (Build.VERSION.SDK_INT >= 33) pedir.add(Manifest.permission.POST_NOTIFICATIONS);
        if (Build.VERSION.SDK_INT >= 31 && App.almacen().bandaFc() != null) pedir.add(Manifest.permission.BLUETOOTH_CONNECT);
        permisos.launch(pedir.toArray(new String[0]));
    }

    private void alResponderPermisos(Map<String, Boolean> r) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            new AlertDialog.Builder(this).setTitle("Falta el permiso de ubicación")
                    .setMessage("Sin la ubicación precisa no se puede grabar la salida.")
                    .setPositiveButton("Cerrar", (d, w) -> finish()).setCancelable(false).show();
            return;
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            new AlertDialog.Builder(this).setTitle("Ahorro de batería")
                    .setMessage("Android puede cortar la grabación con la pantalla apagada. En la lista que se abre, "
                            + "buscá ZANCADEITOR y elegí «No optimizar» (o «Sin restricciones»).")
                    .setPositiveButton("Abrir ajuste", (d, w) -> {
                        startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                        arrancar();
                    })
                    .setNegativeButton("Ahora no", (d, w) -> arrancar())
                    .setCancelable(false).show();
            return;
        }
        arrancar();
    }

    private void arrancar() {
        Long activo = App.almacen().activo();
        Intent i = new Intent(this, GrabacionService.class);
        i.putExtra(GrabacionService.EXTRA_CICLO, activo == null ? -1L : activo);
        String sesion = getIntent().getStringExtra(EXTRA_SESION);
        if (sesion != null) i.putExtra(GrabacionService.EXTRA_SESION, sesion);
        ContextCompat.startForegroundService(this, i);
        arrancado = true;
    }

    // ---------- botones ----------

    private void empezar() {
        GrabacionService s = GrabacionService.actual();
        if (s == null || s.empezada()) return;
        if (s.gpsListo()) {
            s.empezar();
            return;
        }
        String cuanto = s.precision() == null ? "todavía no tiene señal" : "tiene ±" + Math.round(s.precision()) + " m";
        Dialogos.confirmar(this, "El GPS " + cuanto + ". Si empezás ahora, los primeros metros pueden salir mal.",
                "Empezar igual", s::empezar);
    }

    private void pausaOSeguir() {
        GrabacionService s = GrabacionService.actual();
        if (s == null || !s.empezada()) return;
        if (s.recorrido().pausado()) s.seguir();
        else s.pausar();
        mostrar();
    }

    private void terminar() {
        GrabacionService s = GrabacionService.actual();
        if (s == null) {
            finish();
            return;
        }
        if (!s.empezada()) {
            s.descartar();
            finish();
            return;
        }
        new AlertDialog.Builder(this).setTitle("¿Terminar la salida?")
                .setMessage(Frases.km(s.recorrido().metros()) + " en " + Frases.tiempo(s.recorrido().segundos()))
                .setPositiveButton("Terminar y cargar", (d, w) -> guardar(s))
                .setNegativeButton("Seguir grabando", null)
                .setNeutralButton("Descartar", (d, w) -> Dialogos.confirmar(this,
                        "Se borra todo lo grabado de esta salida.", "Descartar", () -> {
                            s.descartar();
                            finish();
                        }))
                .show();
    }

    private void guardar(GrabacionService s) {
        String idSesion = s.idSesion();
        try {
            File tcx = s.terminar();
            if (tcx == null) {
                Dialogos.aviso(this, "No se grabó nada", "El GPS no llegó a dar ningún punto. No se guardó nada.");
                return;
            }
            startActivity(Grabaciones.cargar(this, tcx, idSesion));
            finish();
        } catch (IOException | RuntimeException e) {
            Dialogos.aviso(this, "No se pudo guardar la salida",
                    e.getMessage() + "\nLa grabación sigue en el celular: probá de nuevo.");
        }
    }

    // ---------- pantalla ----------

    private void mostrar() {
        GrabacionService s = GrabacionService.actual();
        if (s == null) {
            estadoGps.setText(arrancado ? "Preparando…" : "");
            return;
        }
        if (aRecuperar != null) {
            try {
                s.continuar(aRecuperar);
            } catch (IOException e) {
                Dialogos.aviso(this, "No se pudo seguir la grabación", String.valueOf(e.getMessage()));
            }
            aRecuperar = null;
        }
        Recorrido r = s.recorrido();
        Toolbar barra = findViewById(R.id.barra_grabar);
        barra.setSubtitle(s.titulo());
        String gps = s.precision() == null ? "Buscando GPS…"
                : (s.gpsListo() ? "GPS listo" : "GPS impreciso") + " (±" + Math.round(s.precision()) + " m)";
        if (s.error() != null) gps = s.error() + "\n" + gps;
        if (s.empezada() && r.pausado()) gps = "En pausa · " + gps;
        estadoGps.setText(gps);
        tiempo.setText(Frases.tiempo(r.segundos(System.currentTimeMillis())));
        distancia.setText(Frases.km(r.metros()));
        ritmos.setText(String.format(Locale.ROOT, "Ahora %s · Vuelta %s · Media %s", ritmo(r.ritmoActual()),
                ritmo(r.ritmoVuelta()), ritmo(r.ritmoMedio())));
        Integer pulso = s.fc();
        fc.setText(!s.hayBanda() ? "" : pulso != null ? "FC " + pulso + " ppm"
                : s.bandaConectada() ? "FC —" : "Banda desconectada");
        String g = s.estadoGuia();
        guia.setText(g == null ? "" : g);
        empezar.setVisibility(s.empezada() ? android.view.View.GONE : android.view.View.VISIBLE);
        pausa.setVisibility(s.empezada() ? android.view.View.VISIBLE : android.view.View.GONE);
        pausa.setText(r.pausado() ? "Seguir" : "Pausa");
    }

    private static String ritmo(Integer segKm) {
        return segKm == null ? "—" : Frases.ritmo(segKm);
    }
}
