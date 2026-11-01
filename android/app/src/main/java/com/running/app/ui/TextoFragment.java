package com.running.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.running.app.R;

/** Pestaña con un solo texto: marca el lugar de una pantalla que todavía no está. */
public class TextoFragment extends Fragment {

    private static final String ARG_TEXTO = "texto";

    static TextoFragment con(String texto) {
        TextoFragment f = new TextoFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TEXTO, texto);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor, @Nullable Bundle estado) {
        TextView t = new TextView(requireContext());
        int p = Math.round(16 * getResources().getDisplayMetrics().density);
        t.setPadding(p, p, p, p);
        t.setTextSize(16);
        t.setTextColor(requireContext().getColor(R.color.texto));
        t.setText(requireArguments().getString(ARG_TEXTO));
        return t;
    }
}
