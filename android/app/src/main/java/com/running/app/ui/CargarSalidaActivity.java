package com.running.app.ui;

import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.running.app.App;
import com.running.app.R;
import com.running.app.datos.RegistroIlegibleException;
import com.running.app.logica.AnotacionesSesion;
import com.running.app.logica.EntradaManual;
import com.running.app.logica.EscalasSesion;
import com.running.app.logica.GuardadoSalida;
import com.running.app.logica.OpcionesSalida;
import com.running.app.logica.OpcionesZapatilla;
import com.running.app.logica.TextosSesion;
import com.running.registro.ActividadTcx;
import com.running.registro.AnotacionSesion;
import com.running.registro.LectorTcx;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.RegistroMutable;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.registro.TcxInvalidoException;
import com.running.registro.Vinculador;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Carga una salida hecha: desde un TCX (que llega por Compartir, Abrir con o el selector de archivos) o a mano. Siempre
 * muestra la confirmación: a qué sesión corresponde (la propuesta, las demás de la semana o «Salida extra»), cómo terminé
 * y una nota. Hasta tocar Guardar no se modifica nada.
 */
public class CargarSalidaActivity extends AppCompatActivity {

    /** El TCX viene en el {@code data} del intent (con permiso de lectura) o, si no hay uri, en este extra. */
    public static final String EXTRA_TCX = "tcx";
    public static final String EXTRA_MANUAL = "manual";
    /** Id de una salida ya anotada para reabrirla y corregirla a mano (misma id, no crea otra). */
    public static final String EXTRA_CORREGIR = "corregir";
    /** Id de la sesión del plan desde la que se carga el TCX: es la que queda elegida (en vez de la propuesta). */
    public static final String EXTRA_SESION = "sesion";
    /** Id de la zapatilla elegida al grabar: es la que queda elegida (en vez de la preselección). */
    public static final String EXTRA_ZAPATILLA = "zapatilla";

    private PlanArchivo plan;
    private ActividadTcx actividad;
    private List<OpcionesSalida.Opcion> opciones = new ArrayList<>();
    private Spinner elegirSesion;
    private Spinner elegirZapatilla;
    private List<OpcionesZapatilla.OpcionZapatilla> zapatillas = List.of();
    /** Dónde arrancó el desplegable de la zapatilla: al corregir, si no se toca, se deja la que tenía la salida. */
    private int zapatillaInicial = -1;
    /** La zapatilla que ya tenía este mismo TCX si se está recargando (null es «Sin zapatilla»). */
    private String zapatillaGuardada;
    /** Si este mismo TCX ya estaba cargado: entonces {@link #zapatillaGuardada} vale aunque sea null. */
    private boolean habiaGuardada;
    private Spinner comoTermine;
    private EditText nota;
    private EditText campoFecha;
    private EditText campoTiempo;
    private EditText campoKm;
    private EditText campoFc;
    private boolean manual;
    /** La salida que se está corrigiendo; null si se está cargando una nueva. */
    private SalidaRegistro aCorregir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        Long activo = App.almacen().activo();
        plan = activo == null ? null : App.almacen().plan(activo);
        if (plan == null) {
            terminarConAviso("Falta el plan", "Primero cargá un plan en la pestaña Planes. No se guardó nada.");
            return;
        }
        manual = getIntent().getBooleanExtra(EXTRA_MANUAL, false);
        RegistroArchivo registro;
        try {
            registro = App.almacen().registro(plan.cicloId());
        } catch (RegistroIlegibleException e) {
            terminarConAviso("No se pudo leer el registro", e.getMessage());
            return;
        }
        String idCorregir = getIntent().getStringExtra(EXTRA_CORREGIR);
        if (idCorregir != null) {
            for (SalidaRegistro s : registro.vigentes()) {
                if (s.id().equals(idCorregir)) aCorregir = s;
            }
            if (aCorregir == null) {
                terminarConAviso("No se encontró la salida", "Ya no está en el registro. No se guardó nada.");
                return;
            }
            manual = true;
        }
        if (!manual) {
            try {
                actividad = LectorTcx.leer(leerTcx());
            } catch (TcxInvalidoException e) {
                terminarConAviso("No se pudo leer el TCX", e.getMessage() + " No se guardó nada.");
                return;
            } catch (IOException | SecurityException e) {
                terminarConAviso("No se pudo leer el archivo", String.valueOf(e.getMessage()) + " No se guardó nada.");
                return;
            }
        }

        setContentView(R.layout.activity_cargar_salida);
        Bordes.abajo(findViewById(R.id.desplazable), null);
        Toolbar barra = findViewById(R.id.barra_cargar);
        barra.setNavigationOnClickListener(v -> finish());
        elegirSesion = findViewById(R.id.elegir_sesion);
        elegirZapatilla = findViewById(R.id.elegir_zapatilla);
        comoTermine = findViewById(R.id.como_termine);
        nota = findViewById(R.id.campo_nota);
        campoFecha = findViewById(R.id.campo_fecha);
        campoTiempo = findViewById(R.id.campo_tiempo);
        campoKm = findViewById(R.id.campo_km);
        campoFc = findViewById(R.id.campo_fc);
        findViewById(R.id.guardar).setOnClickListener(v -> guardar());
        findViewById(R.id.cancelar).setOnClickListener(v -> finish());
        elegirSesion.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int posicion, long id) {
                precargarAnotacion(registroActual());
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        comoTermine.setAdapter(adaptador(EscalasSesion.textosFinal("Sin decir")));

        TextView resumen = findViewById(R.id.resumen);
        if (manual) {
            findViewById(R.id.manual).setVisibility(android.view.View.VISIBLE);
            if (aCorregir != null) {
                prellenar(registro);
            } else {
                campoFecha.setText(LocalDate.now().toString());
                resumen.setText("Salida cargada a mano");
                armarOpciones(registro, LocalDate.now().toString(), sesionDelDia(LocalDate.now().toString(), null), null);
            }
            // Al escribir otra fecha completa se vuelven a ofrecer las sesiones de esa semana.
            campoFecha.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence t, int a, int b, int c) {
                }

                @Override
                public void onTextChanged(CharSequence t, int a, int b, int c) {
                }

                @Override
                public void afterTextChanged(Editable e) {
                    String f = e.toString().trim();
                    try {
                        LocalDate.parse(f);
                    } catch (RuntimeException ex) {
                        return;
                    }
                    armarOpciones(registroActual(), f, sesionDelDia(f, aCorregir == null ? null : aCorregir.id()),
                            aCorregir == null ? null : aCorregir.id());
                }
            });
        } else {
            SalidaRegistro propia = RegistroMutable.desdeTcx(actividad, null, null, null);
            SesionPlan propuesta = sesionPedida();
            if (propuesta == null) propuesta = Vinculador.proponer(actividad, plan, registro).orElse(null);
            boolean yaEstaba = false;
            Integer fc = actividad.fcMedia();
            for (SalidaRegistro s : registro.vigentes()) {
                if (!s.id().equals(propia.id())) continue;
                yaEstaba = true;
                if (fc == null) fc = s.fcMedia(); // la FC escrita a mano antes no se pierde al recargar el archivo
                zapatillaGuardada = s.idZapatilla();
                habiaGuardada = true;
            }
            campoFc.setText(fc == null ? "" : String.valueOf(fc));
            resumen.setText(TextosSesion.diaYFecha(actividad.fecha()) + "\n"
                    + "Tiempo: " + TextosSesion.tiempo(actividad.segundos()) + "\n"
                    + "Distancia: " + TextosSesion.km(actividad.metros()) + "\n"
                    + "Ritmo medio: " + TextosSesion.ritmo(actividad.segundos(), actividad.metros()) + "\n"
                    + "FC media: " + (actividad.fcMedia() == null ? "—" : actividad.fcMedia() + " ppm")
                    + (actividad.detalle() == null ? "" : "\n" + actividad.detalle().texto())
                    + (yaEstaba ? "\n\nEste archivo ya estaba cargado: si guardás, se actualiza (no se duplica)." : ""));
            armarOpciones(registro, actividad.fecha(), propuesta, propia.id());
        }
        armarZapatillas(registro); // después de las sesiones: la preselección depende de la elegida
    }

    /** Al corregir: los campos arrancan con lo que ya estaba anotado, y la sesión elegida es la que tenía. */
    private void prellenar(RegistroArchivo registro) {
        SalidaRegistro s = aCorregir;
        ((TextView) findViewById(R.id.resumen)).setText("Corrigiendo la salida del " + TextosSesion.fechaCorta(s.inicio())
                + ". Si cambiás algo, se actualiza esta misma salida (no se crea otra).");
        campoFecha.setText(s.inicio().substring(0, 10));
        campoTiempo.setText(TextosSesion.tiempo(s.segundos()));
        campoKm.setText(String.format(java.util.Locale.ROOT, "%.3f", s.metros() / 1000.0).replace('.', ','));
        comoTermine.setSelection(EscalasSesion.posicionFinal(s.comoTermine()));
        nota.setText(s.nota() == null ? "" : s.nota());
        campoFc.setText(s.fcMedia() == null ? "" : String.valueOf(s.fcMedia()));
        SesionPlan vinculada = null;
        for (SesionPlan x : plan.sesiones()) {
            if (x.id().equals(s.idPlan())) vinculada = x;
        }
        armarOpciones(registro, s.inicio().substring(0, 10), vinculada, s.id());
    }

    private void armarOpciones(RegistroArchivo registro, String fecha, SesionPlan propuesta, String idPropio) {
        opciones = OpcionesSalida.armar(plan, registro, fecha, propuesta, idPropio);
        List<String> textos = new ArrayList<>();
        for (OpcionesSalida.Opcion o : opciones) textos.add(o.texto());
        elegirSesion.setAdapter(adaptador(textos));
        elegirSesion.setSelection(OpcionesSalida.indiceInicial(opciones, propuesta));
        precargarAnotacion(registro);
    }

    /**
     * El desplegable de la zapatilla: al corregir, la que tenía la salida; si no, la elegida al grabar o la que conviene
     * para la sesión propuesta (o la última usada si es salida extra).
     */
    private void armarZapatillas(RegistroArchivo registro) {
        zapatillas = OpcionesZapatilla.opciones(plan, registro);
        if (zapatillas.isEmpty()) return;
        findViewById(R.id.zapatilla).setVisibility(android.view.View.VISIBLE);
        List<String> textos = new ArrayList<>();
        for (OpcionesZapatilla.OpcionZapatilla o : zapatillas) textos.add(o.texto());
        elegirZapatilla.setAdapter(adaptador(textos));
        String id;
        if (aCorregir != null) {
            id = aCorregir.idZapatilla();
        } else if (getIntent().hasExtra(EXTRA_ZAPATILLA)) {
            id = getIntent().getStringExtra(EXTRA_ZAPATILLA);
        } else if (habiaGuardada) {
            id = zapatillaGuardada;
        } else {
            int pos = elegirSesion.getSelectedItemPosition();
            SesionPlan s = pos < 0 || pos >= opciones.size() ? null : opciones.get(pos).sesion();
            id = OpcionesZapatilla.inicial(plan, registro, s == null ? null : s.tipo());
        }
        zapatillaInicial = OpcionesZapatilla.indice(zapatillas, id);
        elegirZapatilla.setSelection(zapatillaInicial);
    }

    private String zapatillaElegida() {
        int pos = elegirZapatilla.getSelectedItemPosition();
        return pos < 0 || pos >= zapatillas.size() ? null : zapatillas.get(pos).id();
    }

    /** La sesión del plan con que se abrió la pantalla (desde «Cargar salida» de la sesión); null si no vino ninguna. */
    private SesionPlan sesionPedida() {
        String id = getIntent().getStringExtra(EXTRA_SESION);
        if (id == null) return null;
        for (SesionPlan s : plan.sesiones()) {
            if (s.id().equals(id)) return s;
        }
        return null;
    }

    /** Si la sesión elegida tiene anotación y todavía no se escribió nada, la pantalla arranca con su cómo terminé y su nota. */
    private void precargarAnotacion(RegistroArchivo registro) {
        if (aCorregir != null) return;
        int pos = elegirSesion.getSelectedItemPosition();
        if (pos < 0 || pos >= opciones.size() || opciones.get(pos).sesion() == null) return;
        AnotacionSesion a = AnotacionesSesion.de(registro, opciones.get(pos).sesion().id());
        if (a == null) return;
        if (comoTermine.getSelectedItemPosition() == 0) comoTermine.setSelection(EscalasSesion.posicionFinal(a.comoTermine()));
        if (nota.getText().toString().isBlank() && a.nota() != null) nota.setText(a.nota());
    }

    /** El primer día pendiente de la semana de esa fecha (o la carrera, si es ese día); null si no hay. */
    private SesionPlan sesionDelDia(String fecha, String idPropio) {
        return Vinculador.proponer(fecha, idPropio, plan, registroActual()).orElse(null);
    }

    private RegistroArchivo registroActual() {
        try {
            return App.almacen().registro(plan.cicloId());
        } catch (RegistroIlegibleException e) {
            return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of());
        }
    }

    private ArrayAdapter<String> adaptador(List<String> textos) {
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, textos);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    private byte[] leerTcx() throws IOException {
        Uri uri = getIntent().getData();
        if (uri != null) return Archivos.leerBytes(getContentResolver(), uri);
        byte[] bytes = getIntent().getByteArrayExtra(EXTRA_TCX);
        if (bytes == null) throw new IOException("No llegó ningún archivo.");
        return bytes;
    }

    private void guardar() {
        try {
            // Se relee el registro recién ahora: es lo que hay en disco, no lo que había al abrir la pantalla.
            RegistroArchivo registro = App.almacen().registro(plan.cicloId());
            OpcionesSalida.Opcion elegida = opciones.get(elegirSesion.getSelectedItemPosition());
            String idPlan = elegida.sesion() == null ? null : elegida.sesion().id();
            Integer como = EscalasSesion.valorFinal(comoTermine.getSelectedItemPosition());
            String texto = nota.getText().toString().strip();
            String notaFinal = texto.isEmpty() ? null : texto;
            Integer fc = EntradaManual.fc(campoFc.getText().toString());
            SalidaRegistro salida;
            if (aCorregir != null) {
                String fecha = EntradaManual.inicio(campoFecha.getText().toString()).substring(0, 10);
                salida = RegistroMutable.corregida(aCorregir, fecha, EntradaManual.segundos(campoTiempo.getText().toString()),
                        EntradaManual.metros(campoKm.getText().toString()), idPlan, como, notaFinal);
                salida = RegistroMutable.conFcMedia(salida, fc);
                // Sin tocar el desplegable (o sin calzado en el plan) se deja la que tenía, aunque ya no esté en el plan
                if (!zapatillas.isEmpty() && elegirZapatilla.getSelectedItemPosition() != zapatillaInicial) salida = RegistroMutable.conZapatilla(salida, zapatillaElegida());
                App.almacen().guardarRegistro(plan.cicloId(), GuardadoSalida.corregir(registro, salida));
                Toast.makeText(this, "Salida corregida", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            if (manual) {
                salida = RegistroMutable.manual(UUID.randomUUID().toString(), EntradaManual.inicio(campoFecha.getText().toString()),
                        EntradaManual.segundos(campoTiempo.getText().toString()), EntradaManual.metros(campoKm.getText().toString()),
                        idPlan, como, notaFinal);
            } else {
                salida = RegistroMutable.desdeTcx(actividad, idPlan, como, notaFinal);
            }
            salida = RegistroMutable.conFcMedia(salida, fc);
            salida = RegistroMutable.conZapatilla(salida, zapatillaElegida());
            // «Salida extra» desvincula la salida de la sesión a la que estuviera atada; una sesión elegida la vincula
            RegistroArchivo nuevo = idPlan == null ? GuardadoSalida.guardarDesvinculando(registro, salida)
                    : GuardadoSalida.guardar(registro, salida);
            // Si se tocó el desplegable, la elegida va tal cual (guardar conserva la vieja si la nueva es «Sin zapatilla»);
            // sin tocarlo queda la que tenía, aunque ya no esté en el plan
            if (!zapatillas.isEmpty() && elegirZapatilla.getSelectedItemPosition() != zapatillaInicial) nuevo = GuardadoSalida.conZapatilla(nuevo, salida.id(), zapatillaElegida());
            App.almacen().guardarRegistro(plan.cicloId(), nuevo);
            Toast.makeText(this, "Salida guardada", Toast.LENGTH_SHORT).show();
            finish();
        } catch (IllegalArgumentException e) {
            Dialogos.aviso(this, "No se pudo guardar", e.getMessage());
        } catch (RegistroIlegibleException e) {
            Dialogos.aviso(this, "No se pudo leer el registro", e.getMessage());
        } catch (IOException e) {
            Dialogos.aviso(this, "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    /** Un aviso y, al aceptarlo, se cierra la pantalla sin haber tocado nada. */
    private void terminarConAviso(String titulo, String mensaje) {
        new AlertDialog.Builder(this).setTitle(titulo).setMessage(mensaje).setCancelable(false)
                .setPositiveButton("Aceptar", (d, w) -> finish()).show();
    }
}
