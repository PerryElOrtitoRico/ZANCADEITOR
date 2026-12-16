package com.running.app.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import com.running.app.App;
import com.running.app.grabacion.EscritorTcx;
import com.running.app.grabacion.Recorrido;
import com.running.registro.SalidaRegistro;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;

/** Los TCX que graba la app: guardarlos, abrirlos en Cargar salida, encontrarlos desde una salida y compartirlos. */
final class Grabaciones {

    private Grabaciones() {}

    /** Escribe el TCX en {@code files/grabaciones/<ms del primer punto>.tcx} (a un temporal y después se renombra). */
    static File guardarTcx(Recorrido r) throws IOException {
        byte[] tcx = EscritorTcx.escribir(r);
        File carpeta = App.almacen().carpetaGrabaciones();
        File destino = new File(carpeta, r.marcas().get(0).punto().ms() + ".tcx");
        File temporal = new File(carpeta, destino.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temporal)) {
            out.write(tcx);
            out.getFD().sync();
        }
        if (!temporal.renameTo(destino)) throw new IOException("No se pudo guardar " + destino);
        return destino;
    }

    /**
     * Abre Cargar salida con el TCX grabado y, si hay, la sesión ya elegida. Si se eligió zapatilla (aunque sea «Sin
     * zapatilla», null) va siempre en el extra, para que no se preseleccione otra.
     */
    static Intent cargar(Context c, File tcx, String idSesion, boolean zapatillaElegida, String idZapatilla) {
        Intent i = new Intent(c, CargarSalidaActivity.class);
        i.setData(uri(c, tcx));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (idSesion != null) i.putExtra(CargarSalidaActivity.EXTRA_SESION, idSesion);
        if (zapatillaElegida) i.putExtra(CargarSalidaActivity.EXTRA_ZAPATILLA, idZapatilla);
        return i;
    }

    /** El TCX grabado de una salida (por el Id del TCX); null si no lo grabó esta app o ya no está. */
    static File de(SalidaRegistro s) {
        if (s.idActividad() == null) return null;
        try {
            File f = new File(App.almacen().carpetaGrabaciones(), Instant.parse(s.idActividad()).toEpochMilli() + ".tcx");
            return f.isFile() ? f : null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static void compartir(Context c, File tcx) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("application/vnd.garmin.tcx+xml");
        i.putExtra(Intent.EXTRA_STREAM, uri(c, tcx));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        c.startActivity(Intent.createChooser(i, "Compartir TCX"));
    }

    private static Uri uri(Context c, File f) {
        return FileProvider.getUriForFile(c, c.getPackageName() + ".archivos", f);
    }
}
