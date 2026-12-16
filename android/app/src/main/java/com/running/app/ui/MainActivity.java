package com.running.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;

import androidx.activity.EdgeToEdge;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.running.app.App;
import com.running.app.R;
import com.running.app.logica.TipoArchivo;
import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;

import java.io.IOException;

/**
 * Inicio de ZANCADEITOR: secciones Sesión · Planes · Calzado · Exportar en la barra de navegación de abajo, y el interruptor de modo oscuro en el menú. También recibe el
 * plan que llega por el menú Compartir o "Abrir con" de Android, sin mirar el nombre ni el tipo del archivo (decide el
 * campo "formato").
 */
public class MainActivity extends AppCompatActivity {

    private static final String ESTADO_PESTANA = "pestana";

    /** Las secciones de la barra de navegación, en orden (la posición es la que se guarda al rotar). */
    private static final int[] SECCIONES = {R.id.seccion_sesion, R.id.seccion_planes, R.id.seccion_calzado, R.id.seccion_exportar};

    private BottomNavigationView secciones;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setSupportActionBar((Toolbar) findViewById(R.id.barra));

        secciones = findViewById(R.id.secciones);
        Bordes.abajo(findViewById(R.id.contenido), secciones);
        secciones.setOnItemSelectedListener(item -> {
            mostrar(posicion(item.getItemId()));
            return true;
        });
        // Tocar la sección en la que ya se está no la rearma (como antes con las pestañas)
        secciones.setOnItemReselectedListener(item -> { });

        int inicial = savedInstanceState == null ? 0 : savedInstanceState.getInt(ESTADO_PESTANA, 0);
        secciones.setSelectedItemId(SECCIONES[inicial]);
        if (inicial == 0) mostrar(0); // elegir la que ya está elegida no avisa al listener
        if (savedInstanceState == null) manejarIntent(getIntent());
    }

    private static int posicion(int itemId) {
        for (int i = 0; i < SECCIONES.length; i++) {
            if (SECCIONES[i] == itemId) return i;
        }
        return 0;
    }

    private int elegida() {
        return posicion(secciones.getSelectedItemId());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        manejarIntent(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(ESTADO_PESTANA, elegida());
    }

    private void mostrar(int posicion) {
        Fragment f;
        switch (posicion) {
            case 1:
                f = new PlanesFragment();
                break;
            case 2:
                f = new CalzadoFragment();
                break;
            case 3:
                f = new ExportarFragment();
                break;
            default:
                f = new InicioFragment();
        }
        getSupportFragmentManager().beginTransaction().replace(R.id.contenido, f).commit();
    }

    @Override
    protected void onResume() {
        super.onResume();
        SyncPanel.lanzar(this);
    }

    /** Vuelve a armar la pestaña que se está viendo (por ejemplo cuando llegó un plan nuevo). */
    void recargarPestana() {
        mostrar(elegida());
    }

    /** Muestra la pestaña Sesión (y la rearma si ya estaba ahí). */
    void irASesion() {
        if (elegida() == 0) {
            mostrar(0);
        } else {
            secciones.setSelectedItemId(SECCIONES[0]);
        }
    }

    /** Un archivo recibido por Compartir (ACTION_SEND) o "Abrir con" (ACTION_VIEW). */
    @SuppressWarnings("deprecation")
    private void manejarIntent(Intent intent) {
        if (intent == null) return;
        String accion = intent.getAction();
        Uri uri = null;
        byte[] contenido = null;
        try {
            if (Intent.ACTION_SEND.equals(accion)) {
                uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                if (uri == null && intent.getStringExtra(Intent.EXTRA_TEXT) != null) {
                    contenido = intent.getStringExtra(Intent.EXTRA_TEXT).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
            } else if (Intent.ACTION_VIEW.equals(accion)) {
                uri = intent.getData();
            }
            if (uri != null) contenido = Archivos.leerBytes(getContentResolver(), uri);
        } catch (IOException | SecurityException e) {
            Dialogos.aviso(this, "No se pudo leer el archivo", String.valueOf(e.getMessage()));
            return;
        }
        if (contenido != null) recibir(contenido, uri);
    }

    /**
     * Qué hacer con un archivo, según su contenido: un plan se carga; un TCX abre la confirmación de la salida; cualquier
     * otra cosa avisa y no toca nada.
     */
    void recibir(byte[] contenido, Uri uri) {
        switch (TipoArchivo.de(contenido)) {
            case PLAN:
                cargarTexto(new String(contenido, java.nio.charset.StandardCharsets.UTF_8));
                break;
            case TCX:
                Intent i = new Intent(this, CargarSalidaActivity.class);
                if (uri != null) {
                    i.setData(uri);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } else {
                    i.putExtra(CargarSalidaActivity.EXTRA_TCX, contenido);
                }
                startActivity(i);
                break;
            default:
                Dialogos.aviso(this, "No se reconoce el archivo",
                        "No es un TCX ni un plan de ZANCADEITOR. No se cambió nada.");
        }
    }

    /** Carga un plan; lo deja activo y muestra la pestaña Sesión. Si ya estaba (mismo ciclo), lo reemplaza y conserva lo anotado. */
    void cargarTexto(String texto) {
        try {
            PlanArchivo plan = JsonRunning.planDeJson(texto.replace("\uFEFF", "").strip());
            App.almacen().guardarPlan(plan);
            App.almacen().activar(plan.cicloId());
            Toast.makeText(this, "Plan cargado: " + plan.titulo(), Toast.LENGTH_SHORT).show();
            irASesion();
        } catch (IllegalArgumentException e) {
            Dialogos.aviso(this, "No se pudo cargar", String.valueOf(e.getMessage()));
        } catch (IOException e) {
            Dialogos.aviso(this, "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.principal, menu);
        menu.findItem(R.id.menu_oscuro).setChecked(App.almacen().oscuro());
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.menu_oscuro) {
            boolean oscuro = !item.isChecked();
            item.setChecked(oscuro);
            try {
                App.almacen().oscuro(oscuro);
            } catch (IOException e) {
                // si no se puede guardar, el modo igual se aplica en esta sesión
            }
            App.aplicarTema(oscuro);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
