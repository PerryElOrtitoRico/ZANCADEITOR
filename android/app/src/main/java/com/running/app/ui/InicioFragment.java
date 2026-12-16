package com.running.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.running.app.App;
import com.running.app.R;
import com.running.app.datos.RegistroIlegibleException;
import com.running.app.logica.AnotacionesSesion;
import com.running.app.logica.EscalasSesion;
import com.running.app.logica.GuardadoSalida;
import com.running.app.logica.Sesiones;
import com.running.app.logica.TextosSesion;
import com.running.registro.PlanArchivo;
import com.running.registro.AnotacionSesion;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Pestaña Sesión: elegir plan, semana y día, abrir la sesión y ver las sesiones ya anotadas. Abre en la semana y el día
 * de hoy (o el más cercano que tenga el plan).
 */
public class InicioFragment extends Fragment {

    private static final String ESTADO_SEMANA = "semana";
    private static final String ESTADO_SESION = "sesion";

    private View conPlan;
    private TextView sinPlan;
    private Spinner elegirPlan;
    private Spinner elegirSemana;
    private Spinner elegirDia;
    private TableLayout tabla;
    private TextView tituloTabla;

    private List<PlanArchivo> planes = new ArrayList<>();
    private List<Integer> semanas = new ArrayList<>();
    private List<SesionPlan> dias = new ArrayList<>();
    /** 0 = todavía sin elegir: se arma con la semana de hoy. */
    private int semanaSel;
    private String sesionSel;
    /** true mientras se llenan los desplegables por código (para ignorar los eventos que eso dispara). */
    private boolean cargando;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor, @Nullable Bundle estado) {
        View v = inflater.inflate(R.layout.fragment_inicio, contenedor, false);
        conPlan = v.findViewById(R.id.con_plan);
        sinPlan = v.findViewById(R.id.sin_plan);
        elegirPlan = v.findViewById(R.id.elegir_plan);
        elegirSemana = v.findViewById(R.id.elegir_semana);
        elegirDia = v.findViewById(R.id.elegir_dia);
        tabla = v.findViewById(R.id.tabla_sesiones);
        tituloTabla = v.findViewById(R.id.titulo_tabla);
        if (estado != null) {
            semanaSel = estado.getInt(ESTADO_SEMANA, 0);
            sesionSel = estado.getString(ESTADO_SESION);
        }

        elegirPlan.setOnItemSelectedListener(new AlElegir(posicion -> {
            if (posicion >= planes.size()) return;
            PlanArchivo plan = planes.get(posicion);
            Long activo = App.almacen().activo();
            if (activo != null && activo == plan.cicloId()) return;
            try {
                App.almacen().activar(plan.cicloId());
            } catch (IOException e) {
                // el plan se usa igual en esta pantalla
            }
            semanaSel = 0;
            sesionSel = null;
            rearmar(plan);
        }));
        elegirSemana.setOnItemSelectedListener(new AlElegir(posicion -> {
            if (posicion >= semanas.size() || semanas.get(posicion) == semanaSel) return;
            semanaSel = semanas.get(posicion);
            sesionSel = null;
            Long activo = App.almacen().activo();
            PlanArchivo plan = activo == null ? null : planDe(activo);
            if (plan != null) armarDias(plan);
        }));
        elegirDia.setOnItemSelectedListener(new AlElegir(posicion -> {
            if (posicion < dias.size()) sesionSel = dias.get(posicion).id();
        }));
        v.findViewById(R.id.abrir_sesion).setOnClickListener(x -> abrirSesion());
        v.findViewById(R.id.grabar_salida).setOnClickListener(x -> startActivity(
                new Intent(requireContext(), GrabarActivity.class)));
        v.findViewById(R.id.cargar_tcx).setOnClickListener(x -> selector.launch(new String[]{"*/*"}));
        v.findViewById(R.id.cargar_a_mano).setOnClickListener(x -> startActivity(
                new Intent(requireContext(), CargarSalidaActivity.class).putExtra(CargarSalidaActivity.EXTRA_MANUAL, true)));
        return v;
    }

    /** El selector de archivos del sistema: el TCX (o un plan) se reconoce por su contenido. */
    private final ActivityResultLauncher<String[]> selector =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try {
                    byte[] contenido = Archivos.leerBytes(requireContext().getContentResolver(), uri);
                    ((MainActivity) requireActivity()).recibir(contenido, uri);
                } catch (IOException | SecurityException e) {
                    Dialogos.aviso(requireContext(), "No se pudo leer el archivo", String.valueOf(e.getMessage()));
                }
            });

    /** Escucha un desplegable e ignora los eventos que se disparan al llenarlo por código. */
    private final class AlElegir implements AdapterView.OnItemSelectedListener {
        private final java.util.function.IntConsumer accion;

        AlElegir(java.util.function.IntConsumer accion) {
            this.accion = accion;
        }

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int posicion, long id) {
            if (!cargando) accion.accept(posicion);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        recargar();
        revisarGrabacion();
        revisarRunnerUp();
    }

    private boolean preguntandoGrabacion;

    /** Si quedó una grabación a medias (Android cerró la app), ofrece seguirla, terminarla o descartarla. */
    private void revisarGrabacion() {
        com.running.app.grabacion.DiarioGrabacion diario =
                new com.running.app.grabacion.DiarioGrabacion(App.almacen().archivoDiario());
        if (preguntandoGrabacion || GrabacionService.actual() != null || !diario.existe()) return;
        preguntandoGrabacion = true;
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle("Grabación sin terminar")
                .setMessage("La app se cerró mientras grababas una salida. Lo grabado hasta ese momento está guardado.")
                .setPositiveButton("Seguir grabando", (d, w) -> startActivity(new Intent(requireContext(),
                        GrabarActivity.class).putExtra(GrabarActivity.EXTRA_RECUPERAR, true)))
                .setNegativeButton("Terminar y cargar", (d, w) -> terminarGrabacion(diario))
                .setNeutralButton("Descartar", (d, w) -> Dialogos.confirmar(requireContext(),
                        "Se borra todo lo grabado de esa salida.", "Descartar", diario::borrar))
                .setOnDismissListener(d -> preguntandoGrabacion = false)
                .setCancelable(false).show();
    }

    private void terminarGrabacion(com.running.app.grabacion.DiarioGrabacion diario) {
        try {
            com.running.app.grabacion.DiarioGrabacion.Rearmado r = diario.leer();
            if (r.recorrido().marcas().isEmpty()) {
                diario.borrar();
                Dialogos.aviso(requireContext(), "No se grabó nada", "La grabación no tenía ningún punto.");
                return;
            }
            java.io.File tcx = Grabaciones.guardarTcx(r.recorrido());
            diario.borrar();
            startActivity(Grabaciones.cargar(requireContext(), tcx, r.idSesion(), r.zapatillaElegida(), r.idZapatilla()));
        } catch (java.io.IOException | RuntimeException e) {
            Dialogos.aviso(requireContext(), "No se pudo terminar la grabación", String.valueOf(e.getMessage()));
        }
    }

    private boolean revisandoRunnerUp;

    /**
     * Si hay carpeta de RunnerUp, busca (en un hilo) el .tcx nuevo más viejo que no sea de una salida ya cargada y
     * avisa con «Cargar» / «Ignorar»; en los dos casos se marca visto. Los ilegibles y los ya cargados se marcan vistos
     * sin avisar. Después de contestar se sigue con el próximo.
     */
    private void revisarRunnerUp() {
        String carpeta = App.almacen().carpetaRunnerUp();
        if (carpeta == null || revisandoRunnerUp) return;
        revisandoRunnerUp = true;
        android.content.ContentResolver cr = requireContext().getApplicationContext().getContentResolver();
        new Thread(() -> {
            RunnerUp.Hallado aviso = null;
            com.running.registro.ActividadTcx actividad = null;
            byte[] bytes = null;
            try {
                android.net.Uri arbol = android.net.Uri.parse(carpeta);
                java.util.Map<String, RunnerUp.Hallado> porClave = new java.util.HashMap<>();
                java.util.List<com.running.app.logica.NuevasDeRunnerUp.Archivo> archivos = new ArrayList<>();
                for (RunnerUp.Hallado h : RunnerUp.listar(cr, arbol)) {
                    archivos.add(h.archivo());
                    porClave.put(com.running.app.logica.NuevasDeRunnerUp.clave(h.archivo()), h);
                }
                Long activo = App.almacen().activo();
                RegistroArchivo registro = activo == null ? null : App.almacen().registro(activo);
                for (String clave : com.running.app.logica.NuevasDeRunnerUp.nuevas(archivos, App.almacen().vistosRunnerUp())) {
                    RunnerUp.Hallado h = porClave.get(clave);
                    try {
                        bytes = Archivos.leerBytes(cr, h.uri());
                        actividad = com.running.registro.LectorTcx.leer(bytes);
                    } catch (IOException | com.running.registro.TcxInvalidoException | RuntimeException e) {
                        App.almacen().marcarVistosRunnerUp(java.util.List.of(clave));
                        continue;
                    }
                    final String idSalida = "act:" + actividad.id();
                    if (registro != null && registro.salidas().stream().anyMatch(s -> idSalida.equals(s.id()))) {
                        App.almacen().marcarVistosRunnerUp(java.util.List.of(clave));
                        continue;
                    }
                    aviso = h;
                    break;
                }
            } catch (IOException | RuntimeException e) {
                aviso = null; // registro ilegible o carpeta sin acceso: no se avisa ahora
            }
            final RunnerUp.Hallado hallado = aviso;
            final com.running.registro.ActividadTcx act = actividad;
            final byte[] contenido = bytes;
            android.app.Activity a = getActivity();
            if (a == null) {
                revisandoRunnerUp = false;
                return;
            }
            a.runOnUiThread(() -> {
                revisandoRunnerUp = false;
                if (hallado == null || !isAdded()) return;
                String clave = com.running.app.logica.NuevasDeRunnerUp.clave(hallado.archivo());
                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Salida nueva de RunnerUp · " + TextosSesion.fechaCorta(act.inicio()) + " · "
                                + TextosSesion.km(act.metros()))
                        .setCancelable(false)
                        .setPositiveButton("Cargar", (d, w) -> {
                            marcarVistoRunnerUp(clave);
                            startActivity(new Intent(requireContext(), CargarSalidaActivity.class)
                                    .putExtra(CargarSalidaActivity.EXTRA_TCX, contenido));
                        })
                        .setNegativeButton("Ignorar", (d, w) -> {
                            marcarVistoRunnerUp(clave);
                            revisarRunnerUp();
                        }).show();
            });
        }).start();
    }

    private static void marcarVistoRunnerUp(String clave) {
        try {
            App.almacen().marcarVistosRunnerUp(java.util.List.of(clave));
        } catch (IOException e) {
            // sin marcar, vuelve a avisar la próxima vez: no se pierde nada
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle salida) {
        super.onSaveInstanceState(salida);
        salida.putInt(ESTADO_SEMANA, semanaSel);
        salida.putString(ESTADO_SESION, sesionSel);
    }

    private PlanArchivo planDe(long cicloId) {
        for (PlanArchivo p : planes) {
            if (p.cicloId() == cicloId) return p;
        }
        return null;
    }

    /** Vuelve a leer los planes del almacén y rearma los desplegables y la tabla. */
    private void recargar() {
        planes = App.almacen().planes();
        boolean hay = !planes.isEmpty();
        conPlan.setVisibility(hay ? View.VISIBLE : View.GONE);
        sinPlan.setVisibility(hay ? View.GONE : View.VISIBLE);
        if (!hay) return;

        Long activo = App.almacen().activo();
        int indice = 0;
        List<String> nombres = new ArrayList<>();
        for (int i = 0; i < planes.size(); i++) {
            PlanArchivo p = planes.get(i);
            nombres.add(TextosSesion.nombrePlan(p));
            if (activo != null && activo == p.cicloId()) indice = i;
        }
        PlanArchivo plan = planes.get(indice);
        if (activo == null || activo != plan.cicloId()) {
            try {
                App.almacen().activar(plan.cicloId());
            } catch (IOException e) {
                // sin poder guardarlo, se usa igual
            }
        }
        cargando = true;
        elegirPlan.setAdapter(adaptador(nombres));
        elegirPlan.setSelection(indice);
        cargando = false;
        rearmar(plan);
    }

    /** Semanas, días y tabla de sesiones anotadas del plan elegido. */
    private void rearmar(PlanArchivo plan) {
        TreeSet<Integer> s = new TreeSet<>();
        for (SesionPlan x : plan.sesiones()) s.add(x.semana());
        semanas = new ArrayList<>(s);
        if (!semanas.contains(semanaSel)) {
            semanaSel = semanas.isEmpty() ? 0 : Sesiones.semanaDe(plan, LocalDate.now());
            sesionSel = null;
        }
        List<String> textos = new ArrayList<>();
        for (int x : semanas) textos.add(String.valueOf(x));
        cargando = true;
        elegirSemana.setAdapter(adaptador(textos));
        if (semanas.contains(semanaSel)) elegirSemana.setSelection(semanas.indexOf(semanaSel));
        cargando = false;
        armarDias(plan);
        dibujarTabla(plan);
    }

    /** Los días de la semana elegida; elige el primero pendiente la primera vez, y después el que ya estaba. */
    private void armarDias(PlanArchivo plan) {
        dias = Sesiones.deSemana(plan, semanaSel);
        RegistroArchivo registro = registroDe(plan);
        List<String> textos = new ArrayList<>();
        int indice = -1;
        for (int i = 0; i < dias.size(); i++) {
            // Estado por forma: ✓ hecho, ○ pendiente
            textos.add((Sesiones.hecha(dias.get(i), registro) ? "✓ " : "○ ") + TextosSesion.lineaDia(dias.get(i)));
            if (dias.get(i).id().equals(sesionSel)) indice = i;
        }
        if (indice < 0 && !dias.isEmpty()) {
            SesionPlan inicial = Sesiones.sesionInicial(dias, registro);
            indice = dias.indexOf(inicial);
        }
        sesionSel = indice < 0 ? null : dias.get(indice).id();
        cargando = true;
        elegirDia.setAdapter(adaptador(textos));
        if (indice >= 0) elegirDia.setSelection(indice);
        cargando = false;
    }

    /** El registro del plan para saber qué días ya están hechos; vacío si no se puede leer (la tabla avisa del error). */
    private static RegistroArchivo registroDe(PlanArchivo plan) {
        try {
            return App.almacen().registro(plan.cicloId());
        } catch (Exception e) {
            return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, java.util.List.of());
        }
    }

    private ArrayAdapter<String> adaptador(List<String> textos) {
        ArrayAdapter<String> a = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, textos);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    /** Cómo empecé anotado en la sesión de la salida; null si es extra o no lo anotó. */
    private static Integer llegada(RegistroArchivo registro, SalidaRegistro s) {
        AnotacionSesion a = s.idPlan() == null ? null : AnotacionesSesion.de(registro, s.idPlan());
        return a == null ? null : a.comoLlegue();
    }

    /** Tabla Fecha | Dist. | Tiempo | Ritmo | FC | Inicio | Fin con las salidas ya anotadas del plan. */
    private void dibujarTabla(PlanArchivo plan) {
        tabla.removeAllViews();
        List<SalidaRegistro> salidas;
        RegistroArchivo registro;
        try {
            registro = App.almacen().registro(plan.cicloId());
            salidas = new ArrayList<>(registro.vigentes());
        } catch (RegistroIlegibleException e) {
            tituloTabla.setText("No se pudo leer lo anotado");
            Dialogos.aviso(requireContext(), "No se pudo leer el registro", e.getMessage());
            return;
        }
        salidas.sort(Comparator.comparing(SalidaRegistro::inicio));
        tituloTabla.setText("Sesiones anotadas: " + salidas.size()
                + (salidas.isEmpty() ? "" : " (tocá una para corregirla o borrarla)"));
        tabla.addView(fila(true, "Fecha", "Dist.", "Tiempo", "Ritmo", "FC", "Inicio", "Fin"));
        for (SalidaRegistro s : salidas) {
            TableRow f = fila(false, TextosSesion.fechaCorta(s.inicio()), TextosSesion.km(s.metros()),
                    TextosSesion.tiempo(s.segundos()), TextosSesion.ritmo(s.segundos(), s.metros()),
                    s.fcMedia() == null ? "—" : String.valueOf(s.fcMedia()), EscalasSesion.corto(llegada(registro, s)),
                    EscalasSesion.corto(s.comoTermine()));
            // Fila alternada pareja: el fondo va en la fila entera, no en cada celda
            if (tabla.getChildCount() % 2 == 0) f.setBackgroundResource(R.color.fila_alternada);
            f.setMinimumHeight(dp(48));
            f.setOnClickListener(x -> elegirAccion(plan, s));
            tabla.addView(f);
        }
    }

    /** Tocar una salida anotada: ver el detalle del TCX (si lo trae), reabrirla para corregirla o borrarla (con confirmación). */
    private void elegirAccion(PlanArchivo plan, SalidaRegistro salida) {
        String titulo = TextosSesion.fechaCorta(salida.inicio()) + " · " + TextosSesion.km(salida.metros());
        boolean conDetalle = salida.detalle() != null;
        String[] acciones = conDetalle ? new String[]{"Ver detalle", "Corregir", "Borrar"} : new String[]{"Corregir", "Borrar"};
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(titulo)
                .setItems(acciones, (d, elegida) -> {
                    int cual = conDetalle ? elegida - 1 : elegida;
                    if (cual < 0) {
                        java.io.File tcx = Grabaciones.de(salida);
                        androidx.appcompat.app.AlertDialog.Builder b = new androidx.appcompat.app.AlertDialog.Builder(
                                requireContext()).setTitle(titulo).setMessage(detalleConPlan(plan, salida))
                                .setPositiveButton("Cerrar", null);
                        if (tcx != null) {
                            b.setNeutralButton("Ver recorrido", (x, y) -> startActivity(new Intent(requireContext(),
                                    RecorridoActivity.class).putExtra(RecorridoActivity.EXTRA_ARCHIVO, tcx.getAbsolutePath())));
                            b.setNegativeButton("Compartir TCX", (x, y) -> Grabaciones.compartir(requireContext(), tcx));
                        }
                        b.show();
                    } else if (cual == 0) {
                        startActivity(new Intent(requireContext(), CargarSalidaActivity.class)
                                .putExtra(CargarSalidaActivity.EXTRA_CORREGIR, salida.id()));
                    } else {
                        Dialogos.confirmar(requireContext(), "¿Borrar esta salida? Deja de verse en la app y, al importar el "
                                + "registro en la PC, también se borra allá.", "Borrar", () -> borrar(plan, salida));
                    }
                }).setNegativeButton("Cancelar", null).show();
    }

    /** El detalle del TCX y, si la salida es de una sesión del plan, «Contra el plan:» con una línea por vuelta. */
    private static String detalleConPlan(PlanArchivo plan, SalidaRegistro salida) {
        String texto = salida.detalle().texto();
        for (com.running.registro.SesionPlan sesion : plan.sesiones()) {
            if (!sesion.id().equals(salida.idPlan())) continue;
            java.util.List<String> lineas =
                    com.running.registro.VueltasContraPlan.lineas(salida.detalle(), sesion,
                            com.running.registro.VueltasContraPlan.zonasConRitmo(plan));
            if (!lineas.isEmpty()) texto += "\n\nContra el plan:\n" + String.join("\n", lineas);
            break;
        }
        return texto;
    }

    private void borrar(PlanArchivo plan, SalidaRegistro salida) {
        try {
            // Se relee el registro: es lo que hay en disco, no lo que había al dibujar la tabla
            App.almacen().guardarRegistro(plan.cicloId(),
                    GuardadoSalida.borrar(App.almacen().registro(plan.cicloId()), salida.id()));
            SyncPanel.lanzar(requireActivity());
        } catch (IllegalArgumentException | IOException | RegistroIlegibleException e) {
            Dialogos.aviso(requireContext(), "No se pudo borrar", String.valueOf(e.getMessage()));
        }
        dibujarTabla(plan);
    }

    private TableRow fila(boolean encabezado, String... textos) {
        TableRow fila = new TableRow(requireContext());
        for (String t : textos) {
            TextView c = new TextView(requireContext());
            c.setText(t);
            c.setGravity(Gravity.CENTER);
            c.setTextSize(13);
            // Un renglón: si no entra, la tabla se desplaza en horizontal en vez de cortar palabras
            c.setSingleLine(true);
            c.setPadding(dp(8), dp(10), dp(8), dp(10));
            c.setTextColor(requireContext().getColor(encabezado ? R.color.secundario : R.color.texto));
            if (encabezado) c.setTypeface(c.getTypeface(), android.graphics.Typeface.BOLD);
            fila.addView(c, new TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT,
                    TableRow.LayoutParams.MATCH_PARENT));
        }
        return fila;
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    private void abrirSesion() {
        Long activo = App.almacen().activo();
        if (activo == null || sesionSel == null) return;
        Intent i = new Intent(requireContext(), SesionActivity.class);
        i.putExtra(SesionActivity.EXTRA_PLAN, (long) activo);
        i.putExtra(SesionActivity.EXTRA_SESION, sesionSel);
        startActivity(i);
    }
}
