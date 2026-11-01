package com.running.app.ui;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.running.app.App;
import com.running.app.R;
import com.running.app.datos.RegistroIlegibleException;
import com.running.app.logica.TextosSesion;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;

/**
 * Pantalla de una sesión del plan: tipo, fase, duración y sus bloques con la zona, la frecuencia cardíaca y el ritmo.
 * El cronómetro es el del reloj: acá solo se mira lo que hay que hacer.
 */
public class SesionActivity extends AppCompatActivity {

    public static final String EXTRA_PLAN = "plan";
    public static final String EXTRA_SESION = "sesion";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PlanArchivo plan = App.almacen().plan(getIntent().getLongExtra(EXTRA_PLAN, -1));
        String id = getIntent().getStringExtra(EXTRA_SESION);
        SesionPlan sesion = null;
        if (plan != null) {
            for (SesionPlan s : plan.sesiones()) {
                if (s.id().equals(id)) sesion = s;
            }
        }
        if (sesion == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_sesion);
        Toolbar barra = findViewById(R.id.barra_sesion);
        barra.setNavigationOnClickListener(v -> finish());
        barra.setTitle(TextosSesion.titulo(sesion));
        barra.setSubtitle(TextosSesion.diaYFecha(sesion.fecha()));
        ((TextView) findViewById(R.id.fase_duracion)).setText(TextosSesion.faseYDuracion(sesion));

        LinearLayout bloques = findViewById(R.id.bloques);
        if (sesion.bloques().isEmpty()) {
            bloques.addView(texto("Este día no tiene bloques.", false));
        }
        for (BloquePlan b : sesion.bloques()) {
            bloques.addView(texto(TextosSesion.bloque(b, plan.zonas()), true));
        }

        TextView hecha = findViewById(R.id.hecha);
        SalidaRegistro salida = null;
        boolean ilegible = false;
        try {
            for (SalidaRegistro s : App.almacen().registro(plan.cicloId()).vigentes()) {
                if (sesion.id().equals(s.idPlan())) salida = s;
            }
        } catch (RegistroIlegibleException e) {
            ilegible = true;
            Dialogos.aviso(this, "No se pudo leer el registro", e.getMessage());
        }
        if (ilegible) {
            hecha.setText("No se pudo leer lo anotado");
            return;
        }
        hecha.setText(salida == null ? "Sin anotar todavía"
                : "Anotada el " + TextosSesion.fechaCorta(salida.inicio()) + ": " + TextosSesion.tiempo(salida.segundos())
                + " · " + TextosSesion.km(salida.metros()) + " · " + TextosSesion.ritmo(salida.segundos(), salida.metros()));
    }

    private TextView texto(String t, boolean enRecuadro) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(16);
        v.setTextColor(getColor(R.color.texto));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        if (enRecuadro) {
            int p = Math.round(12 * getResources().getDisplayMetrics().density);
            v.setPadding(p, p, p, p);
            v.setBackgroundResource(R.drawable.recuadro);
            lp.bottomMargin = Math.round(8 * getResources().getDisplayMetrics().density);
        }
        v.setLayoutParams(lp);
        return v;
    }
}
