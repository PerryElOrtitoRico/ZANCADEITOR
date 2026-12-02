package com.running.app.ui;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.running.app.App;
import com.running.app.R;
import com.running.app.datos.RegistroIlegibleException;
import com.running.app.logica.Exportacion;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;

/**
 * Pestaña Exportar: compartir el registro del plan activo o guardarlo en Descargas. Desde Android 10 se guarda con
 * MediaStore (sin permisos de almacenamiento); en Android 8 y 9 se usa el selector de destino del sistema, que tampoco
 * pide permisos.
 */
public class ExportarFragment extends Fragment {

    private TextView info;
    private TextView carpetaRunnerUp;
    private android.widget.EditText panelUrl;
    private android.widget.EditText panelToken;

    private final ActivityResultLauncher<String> crearDocumento =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), this::alElegirDestino);

    private final ActivityResultLauncher<Uri> elegirCarpeta =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::alElegirCarpeta);

    private AjustesGrabacion ajustesGrabacion;
    private final ActivityResultLauncher<String[]> permisosBanda = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), r -> ajustesGrabacion.alResponderPermisos());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor, @Nullable Bundle estado) {
        View v = inflater.inflate(R.layout.fragment_exportar, contenedor, false);
        info = v.findViewById(R.id.info_exportar);
        v.findViewById(R.id.compartir_registro).setOnClickListener(x -> compartir());
        v.findViewById(R.id.guardar_descargas).setOnClickListener(x -> guardarEnDescargas());
        carpetaRunnerUp = v.findViewById(R.id.carpeta_runnerup);
        v.findViewById(R.id.elegir_carpeta_runnerup).setOnClickListener(x -> elegirCarpeta.launch(null));
        panelUrl = v.findViewById(R.id.panel_url);
        panelToken = v.findViewById(R.id.panel_token);
        panelUrl.setText(App.almacen().panelUrl());
        // El token guardado nunca se vuelve a mostrar: queda el campo vacío y un aviso de que ya hay uno
        panelToken.setHint(App.almacen().panelToken() == null ? "Token" : "Token guardado (dejalo vacío para conservarlo)");
        v.findViewById(R.id.panel_probar).setOnClickListener(x -> probarPanel());
        v.findViewById(R.id.panel_guardar).setOnClickListener(x -> guardarPanel());
        ajustesGrabacion = new AjustesGrabacion(this, v.findViewById(R.id.resumen_voz), v.findViewById(R.id.banda_fc),
                permisosBanda);
        v.findViewById(R.id.configurar_voz).setOnClickListener(x -> ajustesGrabacion.configurarVoz());
        v.findViewById(R.id.buscar_banda).setOnClickListener(x -> ajustesGrabacion.buscarBanda());
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        String carpeta = App.almacen().carpetaRunnerUp();
        carpetaRunnerUp.setText(carpeta == null ? "Sin elegir" : nombreCarpeta(Uri.parse(carpeta)));
        ajustesGrabacion.mostrar();
        PlanArchivo plan = planActivo();
        if (plan == null) {
            info.setText("Cargá un plan en la pestaña Planes");
            return;
        }
        try {
            info.setText("Plan: " + plan.titulo() + "\nSalidas cargadas: " + App.almacen().registro(plan.cicloId()).vigentes().size()
                    + "\nArchivo: " + nombre());
        } catch (RegistroIlegibleException e) {
            info.setText("No se pudo leer el registro: " + e.getMessage());
        }
    }

    /** Guarda la carpeta con permiso de lectura persistente y marca como vistos los .tcx que ya tiene (no avisar de carreras viejas). */
    private void alElegirCarpeta(Uri uri) {
        if (uri == null) return;
        ContentResolver cr = requireContext().getContentResolver();
        try {
            cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            App.almacen().carpetaRunnerUp(uri.toString());
            carpetaRunnerUp.setText(nombreCarpeta(uri));
        } catch (IOException | RuntimeException e) {
            Dialogos.aviso(requireContext(), "No se pudo usar la carpeta", String.valueOf(e.getMessage()));
            return;
        }
        new Thread(() -> {
            try {
                App.almacen().marcarVistosRunnerUp(RunnerUp.claves(cr, uri));
            } catch (IOException | RuntimeException e) {
                // sin marcar, el primer aviso mostraría las carreras viejas: no se rompe nada más
            }
        }).start();
    }

    private static String nombreCarpeta(Uri uri) {
        String id = DocumentsContract.getTreeDocumentId(uri);
        return id.substring(id.indexOf(':') + 1).isEmpty() ? id : id.substring(id.indexOf(':') + 1);
    }

    /** El token escrito o, si el campo está vacío, el guardado (null si no hay ninguno). */
    private String tokenElegido() {
        String escrito = panelToken.getText().toString().strip();
        return escrito.isEmpty() ? App.almacen().panelToken() : escrito;
    }

    private void probarPanel() {
        String url = panelUrl.getText().toString().strip();
        String token = tokenElegido();
        if (url.isEmpty() || token == null || token.isEmpty()) {
            Dialogos.aviso(requireContext(), "Panel", "Escribí la dirección y el token.");
            return;
        }
        android.content.Context ctx = requireContext();
        new Thread(() -> {
            String resultado;
            try {
                int estado = new com.running.app.red.BuzonPanel(url, token).probar(LocalDate.now().toString());
                resultado = estado == 200 ? "Conectado." : estado == 401 ? "El Panel respondió, pero rechazó el token."
                        : "El Panel respondió con el código " + estado + ".";
            } catch (IOException | RuntimeException e) {
                resultado = "No se pudo conectar: revisá la dirección. (" + e.getClass().getSimpleName() + ")";
            }
            final String texto = resultado;
            if (isAdded()) requireActivity().runOnUiThread(() -> Dialogos.aviso(ctx, "Probar conexión", texto));
        }).start();
    }

    private void guardarPanel() {
        String url = panelUrl.getText().toString().strip();
        String token = tokenElegido();
        if (url.isEmpty() || token == null || token.isEmpty()) {
            Dialogos.aviso(requireContext(), "Panel", "Escribí la dirección y el token.");
            return;
        }
        try {
            App.almacen().panel(url, token);
            panelToken.setText("");
            panelToken.setHint("Token guardado (dejalo vacío para conservarlo)");
            Toast.makeText(requireContext(), "Conexión guardada", Toast.LENGTH_SHORT).show();
            SyncPanel.lanzar(requireActivity());
        } catch (IOException e) {
            Dialogos.aviso(requireContext(), "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    private static String nombre() {
        return Exportacion.nombreArchivo(LocalDate.now());
    }

    private PlanArchivo planActivo() {
        Long id = App.almacen().activo();
        return id == null ? null : App.almacen().plan(id);
    }

    /** El registro del plan activo, o null (con un aviso) si no hay plan, no se puede leer o no hay nada cargado. */
    private RegistroArchivo registroParaExportar() {
        PlanArchivo plan = planActivo();
        if (plan == null) {
            Dialogos.aviso(requireContext(), "Exportar", "Cargá un plan en la pestaña Planes");
            return null;
        }
        RegistroArchivo r;
        try {
            r = App.almacen().registro(plan.cicloId());
        } catch (RegistroIlegibleException e) {
            Dialogos.aviso(requireContext(), "No se pudo leer el registro", e.getMessage());
            return null;
        }
        if (r.salidas().isEmpty()) {
            Dialogos.aviso(requireContext(), "Exportar", "Todavía no cargaste ninguna salida");
            return null;
        }
        return Exportacion.sellar(r, plan.cicloId(), java.time.LocalDateTime.now());
    }

    private void compartir() {
        RegistroArchivo r = registroParaExportar();
        if (r == null) return;
        String nombre = nombre();
        try {
            File carpeta = new File(requireContext().getCacheDir(), "exportados");
            if (!carpeta.isDirectory() && !carpeta.mkdirs()) throw new IOException("No se pudo crear la carpeta temporal");
            File archivo = new File(carpeta, nombre);
            Files.write(archivo.toPath(), Exportacion.contenido(r).getBytes(StandardCharsets.UTF_8));
            Uri uri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".archivos", archivo);
            Intent enviar = new Intent(Intent.ACTION_SEND);
            enviar.setType("application/json");
            enviar.putExtra(Intent.EXTRA_STREAM, uri);
            enviar.putExtra(Intent.EXTRA_SUBJECT, nombre);
            enviar.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(enviar, "Compartir registro"));
        } catch (IOException e) {
            Dialogos.aviso(requireContext(), "No se pudo exportar", String.valueOf(e.getMessage()));
        }
    }

    private void guardarEnDescargas() {
        RegistroArchivo r = registroParaExportar();
        if (r == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            guardarConMediaStore(r);
        } else {
            crearDocumento.launch(nombre());
        }
    }

    /**
     * Android 10 o más: crea el archivo en Descargas sin pedir permisos. Si algo falla (también por una excepción
     * inesperada del sistema), se borra la fila pendiente para no dejar un archivo a medias en Descargas.
     */
    private void guardarConMediaStore(RegistroArchivo r) {
        ContentResolver cr = requireContext().getContentResolver();
        ContentValues valores = new ContentValues();
        valores.put(MediaStore.Downloads.DISPLAY_NAME, nombre());
        valores.put(MediaStore.Downloads.MIME_TYPE, "application/json");
        valores.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        valores.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores);
            if (uri == null) {
                Dialogos.aviso(requireContext(), "No se pudo guardar", "Android no dejó crear el archivo en Descargas.");
                return;
            }
            try (OutputStream out = cr.openOutputStream(uri)) {
                if (out == null) throw new IOException("No se pudo abrir el archivo para guardar");
                out.write(Exportacion.contenido(r).getBytes(StandardCharsets.UTF_8));
            }
            ContentValues listo = new ContentValues();
            listo.put(MediaStore.Downloads.IS_PENDING, 0);
            cr.update(uri, listo, null, null);
            Toast.makeText(requireContext(), "Guardado en Descargas", Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            if (uri != null) {
                try {
                    cr.delete(uri, null, null);
                } catch (RuntimeException ignorada) {
                    // queda el error original
                }
            }
            Dialogos.aviso(requireContext(), "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    /** Android 8 y 9: el destino lo elige el usuario en el selector del sistema. */
    private void alElegirDestino(Uri uri) {
        if (uri == null) return;
        ContentResolver cr = requireContext().getContentResolver();
        // El selector ya creó el documento (vacío): si no hay registro que escribir, no se lo deja ahí
        RegistroArchivo r = registroParaExportar();
        if (r == null) {
            borrarDocumento(cr, uri);
            return;
        }
        try {
            Archivos.escribirTexto(cr, uri, Exportacion.contenido(r));
            Toast.makeText(requireContext(), "Registro guardado", Toast.LENGTH_SHORT).show();
        } catch (IOException | RuntimeException e) {
            borrarDocumento(cr, uri);
            Dialogos.aviso(requireContext(), "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    /** Borra el documento que creó el selector del sistema; si no se puede, queda donde está. */
    private static void borrarDocumento(ContentResolver cr, Uri uri) {
        try {
            DocumentsContract.deleteDocument(cr, uri);
        } catch (java.io.FileNotFoundException | RuntimeException ignorada) {
            // sin poder borrarlo, el aviso al usuario ya dice qué pasó
        }
    }
}
