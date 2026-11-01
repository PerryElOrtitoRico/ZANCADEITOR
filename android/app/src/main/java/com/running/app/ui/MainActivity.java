package com.running.app.ui;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;

import com.google.android.material.tabs.TabLayout;
import com.running.app.App;
import com.running.app.R;

import java.io.IOException;

/** Inicio de RUNNING: pestañas Sesión · Planes · Exportar y el interruptor de modo oscuro en el menú. */
public class MainActivity extends AppCompatActivity {

    private static final String ESTADO_PESTANA = "pestana";

    private TabLayout pestanas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setSupportActionBar((Toolbar) findViewById(R.id.barra));

        pestanas = findViewById(R.id.pestanas);
        pestanas.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                mostrar(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        pestanas.addTab(pestanas.newTab().setText("Sesión"));
        pestanas.addTab(pestanas.newTab().setText("Planes"));
        pestanas.addTab(pestanas.newTab().setText("Exportar"));

        if (savedInstanceState != null) {
            TabLayout.Tab tab = pestanas.getTabAt(savedInstanceState.getInt(ESTADO_PESTANA, 0));
            if (tab != null) tab.select();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(ESTADO_PESTANA, pestanas.getSelectedTabPosition());
    }

    private void mostrar(int posicion) {
        Fragment f;
        switch (posicion) {
            case 1:
                f = TextoFragment.con("Planes");
                break;
            case 2:
                f = TextoFragment.con("Exportar");
                break;
            default:
                f = TextoFragment.con("Sesión");
        }
        getSupportFragmentManager().beginTransaction().replace(R.id.contenido, f).commit();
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
