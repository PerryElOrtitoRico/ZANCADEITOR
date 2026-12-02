package com.running.app.ui;

import android.graphics.Color;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.running.app.grabacion.PuntosTcx;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** El recorrido de una salida grabada sobre un mapa de OpenStreetMap (los mapas se bajan y quedan en caché). */
public class RecorridoActivity extends AppCompatActivity {

    /** Ruta absoluta del TCX grabado. */
    public static final String EXTRA_ARCHIVO = "archivo";

    private MapView mapa;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        List<GeoPoint> puntos = new ArrayList<>();
        try {
            byte[] tcx = Files.readAllBytes(new File(getIntent().getStringExtra(EXTRA_ARCHIVO)).toPath());
            for (double[] p : PuntosTcx.leer(tcx)) puntos.add(new GeoPoint(p[0], p[1]));
        } catch (IOException | RuntimeException e) {
            Dialogos.aviso(this, "No se pudo leer el recorrido", String.valueOf(e.getMessage()));
        }
        if (puntos.isEmpty()) {
            finish();
            return;
        }
        IConfigurationProvider c = Configuration.getInstance();
        // La política de uso de los mapas de OpenStreetMap pide identificar la app
        c.setUserAgentValue(getPackageName());
        c.setOsmdroidBasePath(new File(getCacheDir(), "osmdroid"));
        c.setOsmdroidTileCache(new File(getCacheDir(), "osmdroid/mapas"));

        mapa = new MapView(this);
        mapa.setTileSource(TileSourceFactory.MAPNIK);
        mapa.setMultiTouchControls(true);
        Polyline linea = new Polyline(mapa);
        linea.setPoints(puntos);
        linea.getOutlinePaint().setColor(Color.rgb(220, 60, 30));
        linea.getOutlinePaint().setStrokeWidth(10f);
        mapa.getOverlays().add(linea);
        mapa.getOverlays().add(marcador(puntos.get(0), "Largada"));
        mapa.getOverlays().add(marcador(puntos.get(puntos.size() - 1), "Llegada"));
        setContentView(mapa);
        BoundingBox caja = BoundingBox.fromGeoPointsSafe(puntos);
        // Hay que esperar a que el mapa tenga tamaño para encuadrar el recorrido
        mapa.addOnFirstLayoutListener((v, l, t, r, b) -> mapa.zoomToBoundingBox(caja.increaseByScale(1.2f), false));
    }

    private Marker marcador(GeoPoint p, String titulo) {
        Marker m = new Marker(mapa);
        m.setPosition(p);
        m.setTitle(titulo);
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        return m;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapa != null) mapa.onResume();
    }

    @Override
    protected void onPause() {
        if (mapa != null) mapa.onPause();
        super.onPause();
    }
}
