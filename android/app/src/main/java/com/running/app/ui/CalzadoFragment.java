package com.running.app.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.running.app.App;
import com.running.app.R;
import com.running.app.datos.RegistroIlegibleException;
import com.running.app.logica.OpcionesZapatilla;
import com.running.app.logica.OpcionesZapatilla.TarjetaDatos;
import com.running.registro.PlanArchivo;

import java.util.List;

/** Pestaña Calzado: una tarjeta por zapatilla del plan activo, con los km al día. */
public class CalzadoFragment extends Fragment {

    private LinearLayout lista;
    private TextView vacio;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor, @Nullable Bundle estado) {
        View v = inflater.inflate(R.layout.fragment_calzado, contenedor, false);
        lista = v.findViewById(R.id.lista_calzado);
        vacio = v.findViewById(R.id.sin_calzado);
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        dibujar();
    }

    private void dibujar() {
        lista.removeAllViews();
        Long activo = App.almacen().activo();
        PlanArchivo plan = activo == null ? null : App.almacen().plan(activo);
        List<TarjetaDatos> tarjetas = List.of();
        if (plan != null) {
            try {
                tarjetas = OpcionesZapatilla.tarjetas(plan, App.almacen().registro(plan.cicloId()));
            } catch (RegistroIlegibleException e) {
                Dialogos.aviso(requireContext(), "No se pudo leer el registro", e.getMessage());
            }
        }
        vacio.setVisibility(tarjetas.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (TarjetaDatos t : tarjetas) lista.addView(tarjeta(inflater, t));
    }

    private View tarjeta(LayoutInflater inflater, TarjetaDatos t) {
        View v = inflater.inflate(R.layout.item_zapatilla, lista, false);
        ImageView foto = v.findViewById(R.id.foto);
        Bitmap bmp = t.foto() == null ? null : decodificar(t.foto());
        if (bmp != null) {
            foto.setImageBitmap(bmp);
            foto.setContentDescription("Foto de " + t.titulo());
        } else {
            foto.setImageResource(R.drawable.ic_calzado);
            foto.setScaleType(ImageView.ScaleType.CENTER);
            foto.setContentDescription("Sin foto de " + t.titulo());
        }
        ((TextView) v.findViewById(R.id.km)).setText(t.km());

        SpannableStringBuilder nombre = new SpannableStringBuilder(t.titulo());
        nombre.setSpan(new StyleSpan(Typeface.BOLD), 0, nombre.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (!t.usos().isEmpty()) {
            nombre.append(" - ");
            int desde = nombre.length();
            nombre.append(t.usos());
            nombre.setSpan(new StyleSpan(Typeface.ITALIC), desde, nombre.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        ((TextView) v.findViewById(R.id.nombre)).setText(nombre);

        View anillo = v.findViewById(R.id.anillo);
        if (t.porcentaje() == null) {
            anillo.setVisibility(View.GONE);
            v.findViewById(R.id.jubilada).setVisibility(View.VISIBLE);
            v.setContentDescription(t.titulo() + ", " + t.km() + ", jubilada");
        } else {
            CircularProgressIndicator progreso = v.findViewById(R.id.progreso);
            progreso.setProgress(t.porcentaje());
            progreso.setContentDescription(t.porcentaje() + " % de desgaste");
            ((TextView) v.findViewById(R.id.porcentaje)).setText(t.porcentaje() + " %");
            v.setContentDescription(t.titulo() + ", " + t.km() + ", " + t.porcentaje() + " %");
        }
        return v;
    }

    /** Decodifica la foto achicada: la vista es de 120 dp, no hace falta el tamaño completo. */
    private Bitmap decodificar(byte[] foto) {
        BitmapFactory.Options medida = new BitmapFactory.Options();
        medida.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(foto, 0, foto.length, medida);
        int objetivo = Math.round(120 * getResources().getDisplayMetrics().density);
        BitmapFactory.Options op = new BitmapFactory.Options();
        op.inSampleSize = 1;
        while (medida.outWidth / (op.inSampleSize * 2) >= objetivo && medida.outHeight / (op.inSampleSize * 2) >= objetivo) {
            op.inSampleSize *= 2;
        }
        return BitmapFactory.decodeByteArray(foto, 0, foto.length, op);
    }
}
