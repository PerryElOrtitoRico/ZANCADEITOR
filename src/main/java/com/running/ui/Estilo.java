package com.running.ui;

import com.francos.ui.App;
import com.francos.ui.Paleta;
import com.francos.ui.TemaFrancOS;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Image;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.border.Border;

/**
 * Atajos al tema común de FrancOS ({@link TemaFrancOS}): los colores se leen en el modo instalado (claro u oscuro),
 * por eso son métodos y no constantes.
 */
final class Estilo {

    private Estilo() {}

    /** Instala el tema de FrancOS siguiendo el modo del sistema; llamar antes de crear cualquier componente. */
    static void instalar() {
        TemaFrancOS.instalar(App.ZANCADEITOR);
    }

    /** Texto secundario (aclaraciones, rótulos de campos). */
    static Color gris() {
        return TemaFrancOS.color(Paleta.Neutro.SECUNDARIO);
    }

    static Color texto() {
        return TemaFrancOS.color(Paleta.Neutro.TEXTO);
    }

    static Color contenido() {
        return TemaFrancOS.color(Paleta.Neutro.CONTENIDO);
    }

    static Color linea() {
        return TemaFrancOS.color(Paleta.Neutro.LINEA);
    }

    /** Verde vivo de ZANCADEITOR, para barras, líneas y marcas. */
    static Color acento() {
        return TemaFrancOS.acento().vivo();
    }

    /** Amarillo de FrancOS (el vivo de CALOREITOR), para el anillo de desgaste del calzado. */
    static Color amarillo() {
        return Paleta.vivo(App.CALOREITOR, TemaFrancOS.oscuro());
    }

    static Border bordeFino() {
        return BorderFactory.createLineBorder(linea(), 1);
    }

    /** Aspecto común de las tablas: filas de 24 px alternadas (lo pone el tema), solo líneas horizontales. */
    static void ajustarTabla(JTable t) {
        t.setRowHeight(24);
        t.setShowVerticalLines(false);
        t.setShowHorizontalLines(true);
        t.setIntercellSpacing(new Dimension(0, 1));
        t.setFillsViewportHeight(true);
        t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        t.getTableHeader().setReorderingAllowed(false);
    }

    /** El ícono de la ventana (mosaico verde con el recorrido), en todos los tamaños que haya en {@code /icono/}. */
    static List<Image> iconos() {
        List<Image> res = new ArrayList<>();
        for (int s : new int[]{16, 32, 48, 64, 128, 256}) {
            try (InputStream in = Estilo.class.getResourceAsStream("/icono/running-" + s + ".png")) {
                if (in != null) res.add(ImageIO.read(in));
            } catch (IOException e) {
                // sin ese tamaño: quedan los demás
            }
        }
        return res;
    }
}
