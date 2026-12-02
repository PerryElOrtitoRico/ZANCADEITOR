package com.running.app.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.running.app.App;
import com.running.app.grabacion.ConfigVoz;
import com.running.app.grabacion.FcBluetooth;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Las secciones «Avisos de voz al grabar» y «Banda de FC» de la pestaña Exportar. */
final class AjustesGrabacion {

    private static final long BUSQUEDA_MS = 10_000;

    private final Fragment fragmento;
    private final TextView resumenVoz;
    private final TextView banda;
    private final ActivityResultLauncher<String[]> permisos;
    private final Handler reloj = new Handler(Looper.getMainLooper());

    AjustesGrabacion(Fragment fragmento, TextView resumenVoz, TextView banda, ActivityResultLauncher<String[]> permisos) {
        this.fragmento = fragmento;
        this.resumenVoz = resumenVoz;
        this.banda = banda;
        this.permisos = permisos;
    }

    void mostrar() {
        resumenVoz.setText(resumen(App.almacen().configVoz()));
        String nombre = App.almacen().nombreBandaFc();
        banda.setText(App.almacen().bandaFc() == null ? "Sin banda" : (nombre == null ? "Banda" : nombre)
                + " (" + App.almacen().bandaFc() + ")");
    }

    static String resumen(ConfigVoz c) {
        List<String> cada = new ArrayList<>();
        if (c.cadaKm() != null) cada.add("cada " + km(c.cadaKm()));
        if (c.cadaMinutos() != null) cada.add("cada " + c.cadaMinutos() + " min");
        List<String> datos = new ArrayList<>();
        for (ConfigVoz.Dato d : c.datos()) datos.add(d.texto().toLowerCase(Locale.ROOT));
        return (cada.isEmpty() ? "Sin avisos periódicos" : "Avisa " + String.join(" y ", cada)
                + (datos.isEmpty() ? " (sin datos elegidos)" : ": " + String.join(", ", datos)))
                + "\n" + (c.cambioDeBloque() ? "Dice cada bloque de la sesión" : "No dice los bloques");
    }

    private static String km(double km) {
        return (km == Math.rint(km) ? String.valueOf((long) km) : String.valueOf(km).replace('.', ',')) + " km";
    }

    // ---------- voz ----------

    void configurarVoz() {
        Context ctx = fragmento.requireContext();
        ConfigVoz c = App.almacen().configVoz();
        LinearLayout caja = new LinearLayout(ctx);
        caja.setOrientation(LinearLayout.VERTICAL);
        int m = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        caja.setPadding(m, m / 2, m, 0);

        List<String> textosKm = new ArrayList<>(List.of("Apagado"));
        for (double k : ConfigVoz.OPCIONES_KM) textosKm.add("Cada " + km(k));
        Spinner cadaKm = desplegable(ctx, textosKm);
        int iKm = 0;
        for (int i = 0; i < ConfigVoz.OPCIONES_KM.length; i++) {
            if (c.cadaKm() != null && ConfigVoz.OPCIONES_KM[i] == c.cadaKm()) iKm = i + 1;
        }
        cadaKm.setSelection(iKm);
        List<String> textosMin = new ArrayList<>(List.of("Apagado"));
        for (int n : ConfigVoz.OPCIONES_MINUTOS) textosMin.add("Cada " + n + " min");
        Spinner cadaMin = desplegable(ctx, textosMin);
        int iMin = 0;
        for (int i = 0; i < ConfigVoz.OPCIONES_MINUTOS.length; i++) {
            if (c.cadaMinutos() != null && ConfigVoz.OPCIONES_MINUTOS[i] == c.cadaMinutos()) iMin = i + 1;
        }
        cadaMin.setSelection(iMin);

        caja.addView(etiqueta(ctx, "Por distancia"));
        caja.addView(cadaKm);
        caja.addView(etiqueta(ctx, "Por tiempo"));
        caja.addView(cadaMin);
        caja.addView(etiqueta(ctx, "Qué dice"));
        Map<ConfigVoz.Dato, CheckBox> casillas = new LinkedHashMap<>();
        for (ConfigVoz.Dato d : ConfigVoz.Dato.values()) {
            CheckBox cb = new CheckBox(ctx);
            cb.setText(d.texto());
            cb.setChecked(c.datos().contains(d));
            casillas.put(d, cb);
            caja.addView(cb);
        }
        CheckBox bloques = new CheckBox(ctx);
        bloques.setText("Decir cada bloque de la sesión");
        bloques.setChecked(c.cambioDeBloque());
        caja.addView(bloques);

        android.widget.ScrollView desplazable = new android.widget.ScrollView(ctx);
        desplazable.addView(caja);
        new AlertDialog.Builder(ctx).setTitle("Avisos de voz").setView(desplazable)
                .setPositiveButton("Guardar", (d, w) -> {
                    List<ConfigVoz.Dato> datos = new ArrayList<>();
                    casillas.forEach((dato, cb) -> {
                        if (cb.isChecked()) datos.add(dato);
                    });
                    int k = cadaKm.getSelectedItemPosition();
                    int n = cadaMin.getSelectedItemPosition();
                    ConfigVoz nueva = new ConfigVoz(k == 0 ? null : ConfigVoz.OPCIONES_KM[k - 1],
                            n == 0 ? null : ConfigVoz.OPCIONES_MINUTOS[n - 1], datos, bloques.isChecked());
                    try {
                        App.almacen().configVoz(nueva);
                    } catch (IOException e) {
                        Dialogos.aviso(ctx, "No se pudo guardar", String.valueOf(e.getMessage()));
                    }
                    mostrar();
                })
                .setNegativeButton("Cancelar", null).show();
    }

    private static Spinner desplegable(Context ctx, List<String> textos) {
        Spinner s = new Spinner(ctx);
        ArrayAdapter<String> a = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, textos);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        return s;
    }

    private static TextView etiqueta(Context ctx, String texto) {
        TextView t = new TextView(ctx);
        t.setText(texto);
        t.setPadding(0, (int) (12 * ctx.getResources().getDisplayMetrics().density), 0, 0);
        return t;
    }

    // ---------- banda ----------

    void buscarBanda() {
        if (App.almacen().bandaFc() != null) {
            new AlertDialog.Builder(fragmento.requireContext()).setTitle("Banda de FC")
                    .setMessage("Ya hay una banda guardada.")
                    .setPositiveButton("Buscar otra", (d, w) -> pedirPermisos())
                    .setNeutralButton("Olvidar banda", (d, w) -> guardarBanda(null, null))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        pedirPermisos();
    }

    private String[] permisosNecesarios() {
        return Build.VERSION.SDK_INT >= 31
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private void pedirPermisos() {
        permisos.launch(permisosNecesarios());
    }

    void alResponderPermisos() {
        Context ctx = fragmento.requireContext();
        for (String p : permisosNecesarios()) {
            if (ContextCompat.checkSelfPermission(ctx, p) != PackageManager.PERMISSION_GRANTED) {
                Dialogos.aviso(ctx, "Falta un permiso", "Sin el permiso de Bluetooth no se pueden buscar bandas.");
                return;
            }
        }
        buscar();
    }

    @SuppressLint("MissingPermission")
    private void buscar() {
        Context ctx = fragmento.requireContext();
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adaptador = bm == null ? null : bm.getAdapter();
        if (adaptador == null || !adaptador.isEnabled()) {
            Dialogos.aviso(ctx, "Bluetooth apagado", "Prendé el Bluetooth y probá de nuevo.");
            return;
        }
        BluetoothLeScanner escaner = adaptador.getBluetoothLeScanner();
        if (escaner == null) {
            Dialogos.aviso(ctx, "Sin Bluetooth", "El celular no puede buscar bandas ahora.");
            return;
        }
        Map<String, String> halladas = new LinkedHashMap<>();
        ScanCallback alHallar = new ScanCallback() {
            @Override
            public void onScanResult(int tipo, ScanResult r) {
                String nombre = r.getDevice().getName();
                halladas.put(r.getDevice().getAddress(), nombre == null ? "Banda sin nombre" : nombre);
            }
        };
        List<ScanFilter> filtros = List.of(new ScanFilter.Builder()
                .setServiceUuid(new ParcelUuid(FcBluetooth.SERVICIO)).build());
        escaner.startScan(filtros, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                alHallar);
        Toast.makeText(ctx, "Buscando bandas (10 s)…", Toast.LENGTH_SHORT).show();
        reloj.postDelayed(() -> {
            try {
                escaner.stopScan(alHallar);
            } catch (RuntimeException ignorada) {
                // el Bluetooth se apagó mientras buscaba
            }
            if (!fragmento.isAdded()) return;
            elegir(halladas);
        }, BUSQUEDA_MS);
    }

    private void elegir(Map<String, String> halladas) {
        Context ctx = fragmento.requireContext();
        if (halladas.isEmpty()) {
            Dialogos.aviso(ctx, "No se encontró ninguna banda",
                    "Ponete la banda (se prende con el contacto de la piel) y probá de nuevo.");
            return;
        }
        List<String> direcciones = new ArrayList<>(halladas.keySet());
        String[] textos = new String[direcciones.size()];
        for (int i = 0; i < textos.length; i++) textos[i] = halladas.get(direcciones.get(i)) + " (" + direcciones.get(i) + ")";
        new AlertDialog.Builder(ctx).setTitle("Elegí la banda")
                .setItems(textos, (d, i) -> guardarBanda(direcciones.get(i), halladas.get(direcciones.get(i))))
                .setNegativeButton("Cancelar", null).show();
    }

    private void guardarBanda(String direccion, String nombre) {
        try {
            App.almacen().bandaFc(direccion, nombre);
        } catch (IOException e) {
            Dialogos.aviso(fragmento.requireContext(), "No se pudo guardar", String.valueOf(e.getMessage()));
        }
        mostrar();
    }
}
