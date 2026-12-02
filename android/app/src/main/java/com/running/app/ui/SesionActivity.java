package com.running.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.running.app.App;
import com.running.app.R;
import com.running.app.datos.RegistroIlegibleException;
import com.running.app.logica.AnotacionesSesion;
import com.running.app.logica.EscalasSesion;
import com.running.app.logica.TextosSesion;
import com.running.app.logica.TipoArchivo;
import com.running.registro.AnotacionSesion;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;

import java.io.IOException;
import java.util.List;

/**
 * Pantalla de una sesión del plan: tipo, fase, duración y sus bloques con la zona, la frecuencia cardíaca y el ritmo.
 * El cronómetro es el del reloj: acá solo se mira lo que hay que hacer. Debajo se anota cómo empecé, cómo terminé y notas
 * (se guardan solas al cambiar) y se puede cargar la salida de Mi Fitness ya vinculada a esta sesión.
 */
public class SesionActivity extends AppCompatActivity {

    public static final String EXTRA_PLAN = "plan";
    public static final String EXTRA_SESION = "sesion";

    /** Cuánto se espera sin teclear antes de guardar la nota. */
    private static final long ESPERA_NOTA_MS = 700;

    private PlanArchivo plan;
    private SesionPlan sesion;
    private Spinner comoEmpece;
    private Spinner comoTermine;
    private EditText notas;
    private TextView hecha;
    private final Handler reloj = new Handler(Looper.getMainLooper());
    private final Runnable guardarNota = this::guardarAnotacion;

    private final ActivityResultLauncher<String[]> selector =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::alElegirArchivo);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        plan = App.almacen().plan(getIntent().getLongExtra(EXTRA_PLAN, -1));
        String id = getIntent().getStringExtra(EXTRA_SESION);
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
        Bordes.abajo(findViewById(R.id.desplazable), null);
        Toolbar barra = findViewById(R.id.barra_sesion);
        barra.setNavigationOnClickListener(v -> finish());
        barra.setTitle(TextosSesion.titulo(sesion));
        barra.setSubtitle(sesion.fecha() != null ? null : "Hacela cuando puedas dentro de la semana");
        ((TextView) findViewById(R.id.fase_duracion)).setText(TextosSesion.faseYDuracion(plan, sesion));

        LinearLayout bloques = findViewById(R.id.bloques);
        if (sesion.bloques().isEmpty()) {
            bloques.addView(texto("Este día no tiene bloques.", false));
        }
        for (BloquePlan b : sesion.bloques()) {
            bloques.addView(texto(TextosSesion.bloque(b), true));
        }

        hecha = findViewById(R.id.hecha);
        comoEmpece = findViewById(R.id.como_empece);
        comoTermine = findViewById(R.id.como_termine_sesion);
        notas = findViewById(R.id.notas_sesion);
        comoEmpece.setAdapter(adaptador(EscalasSesion.textosLlegada("Sin anotar")));
        comoTermine.setAdapter(adaptador(EscalasSesion.textosFinal("Sin anotar")));
        findViewById(R.id.cargar_mi_fitness).setOnClickListener(v -> selector.launch(new String[]{"*/*"}));
        findViewById(R.id.grabar_sesion).setOnClickListener(v -> {
            guardarAnotacion();
            Long activo = App.almacen().activo();
            if (activo == null || activo != plan.cicloId()) {
                Dialogos.aviso(this, "Plan no activo", "Activá este plan en Planes para grabar sus sesiones.");
                return;
            }
            startActivity(new Intent(this, GrabarActivity.class).putExtra(GrabarActivity.EXTRA_SESION, sesion.id()));
        });

        RegistroArchivo registro = registro();
        if (registro == null) {
            hecha.setText("No se pudo leer lo anotado");
            return;
        }
        mostrar(registro);

        // Los listeners se ponen después de llenar los campos; si igual se disparan, guardar no cambia nada
        AdapterView.OnItemSelectedListener alElegir = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int posicion, long id) {
                guardarAnotacion();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };
        comoEmpece.setOnItemSelectedListener(alElegir);
        comoTermine.setOnItemSelectedListener(alElegir);
        notas.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence t, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence t, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                reloj.removeCallbacks(guardarNota);
                reloj.postDelayed(guardarNota, ESPERA_NOTA_MS);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Al volver de «Cargar salida» la salida pudo actualizar la anotación
        if (sesion == null) return;
        RegistroArchivo registro = registro();
        if (registro != null) mostrar(registro);
    }

    @Override
    protected void onPause() {
        super.onPause();
        reloj.removeCallbacks(guardarNota);
        if (sesion != null) guardarAnotacion();
    }

    /** El registro del plan; null (y un aviso) si no se puede leer. */
    private RegistroArchivo registro() {
        try {
            return App.almacen().registro(plan.cicloId());
        } catch (RegistroIlegibleException e) {
            Dialogos.aviso(this, "No se pudo leer el registro", e.getMessage());
            return null;
        }
    }

    /** Pone en pantalla la salida anotada y la anotación de la sesión. */
    private void mostrar(RegistroArchivo registro) {
        SalidaRegistro salida = null;
        for (SalidaRegistro s : registro.vigentes()) {
            if (sesion.id().equals(s.idPlan())) salida = s;
        }
        hecha.setText(salida == null ? "Sin anotar todavía"
                : "Anotada el " + TextosSesion.fechaCorta(salida.inicio()) + ": " + TextosSesion.tiempo(salida.segundos())
                + " · " + TextosSesion.km(salida.metros()) + " · " + TextosSesion.ritmo(salida.segundos(), salida.metros()));
        AnotacionSesion a = AnotacionesSesion.de(registro, sesion.id());
        comoEmpece.setSelection(EscalasSesion.posicionLlegada(a == null ? null : a.comoLlegue()));
        comoTermine.setSelection(EscalasSesion.posicionFinal(a == null ? null : a.comoTermine()));
        String nota = a == null || a.nota() == null ? "" : a.nota();
        if (!notas.getText().toString().strip().equals(nota)) notas.setText(nota);
    }

    /** Guarda lo que hay en pantalla; si no cambió nada respecto de lo guardado, no escribe. */
    private void guardarAnotacion() {
        reloj.removeCallbacks(guardarNota);
        try {
            RegistroArchivo registro = App.almacen().registro(plan.cicloId());
            RegistroArchivo nuevo = AnotacionesSesion.guardar(registro, sesion.id(),
                    EscalasSesion.valorLlegada(comoEmpece.getSelectedItemPosition()),
                    EscalasSesion.valorFinal(comoTermine.getSelectedItemPosition()), notas.getText().toString());
            if (nuevo != registro) App.almacen().guardarRegistro(plan.cicloId(), nuevo);
        } catch (RegistroIlegibleException e) {
            Dialogos.aviso(this, "No se pudo leer el registro", e.getMessage());
        } catch (IllegalArgumentException | IOException e) {
            Dialogos.aviso(this, "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    /** Abre la confirmación de la salida con esta sesión ya elegida; el archivo tiene que ser un TCX. */
    private void alElegirArchivo(Uri uri) {
        if (uri == null) return;
        try {
            byte[] contenido = Archivos.leerBytes(getContentResolver(), uri);
            if (TipoArchivo.de(contenido) != TipoArchivo.TCX) {
                Dialogos.aviso(this, "No se reconoce el archivo", "No es un TCX de Mi Fitness. No se cambió nada.");
                return;
            }
            guardarAnotacion();
            Intent i = new Intent(this, CargarSalidaActivity.class);
            i.setData(uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.putExtra(CargarSalidaActivity.EXTRA_SESION, sesion.id());
            startActivity(i);
        } catch (IOException | SecurityException e) {
            Dialogos.aviso(this, "No se pudo leer el archivo", String.valueOf(e.getMessage()));
        }
    }

    private ArrayAdapter<String> adaptador(List<String> textos) {
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, textos);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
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
