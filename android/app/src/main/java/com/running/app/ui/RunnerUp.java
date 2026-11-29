package com.running.app.ui;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import com.running.app.logica.NuevasDeRunnerUp;
import com.running.app.logica.NuevasDeRunnerUp.Archivo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Lectura de la carpeta de RunnerUp con el Storage Access Framework (sin dependencias nuevas). Llamar fuera del hilo de la UI. */
final class RunnerUp {

    private RunnerUp() {}

    /** Un archivo de la carpeta con el URI para leerlo. */
    record Hallado(Archivo archivo, Uri uri) {}

    /** Los hijos directos de la carpeta elegida; vacío si no se puede listar. */
    static List<Hallado> listar(ContentResolver cr, Uri arbol) {
        List<Hallado> res = new ArrayList<>();
        Uri raiz = DocumentsContract.buildChildDocumentsUriUsingTree(arbol, DocumentsContract.getTreeDocumentId(arbol));
        String[] columnas = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        try (Cursor c = cr.query(raiz, columnas, null, null, null)) {
            if (c == null) return res;
            while (c.moveToNext()) {
                Uri uri = DocumentsContract.buildDocumentUriUsingTree(arbol, c.getString(0));
                res.add(new Hallado(new Archivo(c.getString(1), c.getLong(2)), uri));
            }
        } catch (RuntimeException e) {
            // carpeta borrada o permiso retirado: se trata como vacía
        }
        return res;
    }

    /** Las claves de todos los .tcx que hay ahora en la carpeta. */
    static List<String> claves(ContentResolver cr, Uri arbol) {
        List<Archivo> archivos = new ArrayList<>();
        for (Hallado h : listar(cr, arbol)) archivos.add(h.archivo());
        return NuevasDeRunnerUp.nuevas(archivos, Set.of());
    }
}
