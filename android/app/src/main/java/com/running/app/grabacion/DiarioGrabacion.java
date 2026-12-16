package com.running.app.grabacion;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

/**
 * La grabación en curso escrita punto a punto en disco, para no perderla si Android cierra la app a mitad. Primera
 * línea {@code S,<ciclo>,<sesión o ->[,B]} (B: vueltas por bloque); después {@code P,ms,lat,lon,altura,precisión,fc}
 * (vacío lo que falta), {@code PAUSA}, {@code SEGUIR}, {@code V,0|1} (vuelta cortada por la guía; 1 si la que sigue es
 * descanso) y {@code Z,<id>} (la zapatilla elegida; {@code Z,} si se eligió «Sin zapatilla»; sin línea Z no se preguntó). Una línea cortada al final (la app murió escribiéndola) se ignora.
 */
public final class DiarioGrabacion {

    /**
     * Lo rearmado de un diario: {@code cicloId} -1 y {@code idSesion} null si no había. {@code zapatillaElegida} false si
     * no se preguntó la zapatilla (diario de antes o plan sin calzado); true con {@code idZapatilla} null es «Sin zapatilla».
     */
    public record Rearmado(long cicloId, String idSesion, Recorrido recorrido, boolean zapatillaElegida,
                           String idZapatilla) {}

    private final File archivo;
    private BufferedWriter salida;

    public DiarioGrabacion(File archivo) {
        this.archivo = archivo;
    }

    public boolean existe() {
        return archivo.isFile() && archivo.length() > 0;
    }

    /** Empieza un diario nuevo (pisa el anterior). */
    /** {@code zapatillaElegida}: se mostró el desplegable ({@code idZapatilla} null ahí es «Sin zapatilla»). */
    public void empezar(long cicloId, String idSesion, boolean porBloques, boolean zapatillaElegida, String idZapatilla)
            throws IOException {
        cerrar();
        salida = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(archivo, false), StandardCharsets.UTF_8));
        escribir("S," + cicloId + "," + (idSesion == null ? "-" : idSesion) + (porBloques ? ",B" : ""));
        if (zapatillaElegida) escribir("Z," + (idZapatilla == null ? "" : idZapatilla));
    }

    /** Sigue escribiendo en un diario existente (después de rearmarlo). */
    public void continuar() throws IOException {
        cerrar();
        salida = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(archivo, true), StandardCharsets.UTF_8));
        escribir(""); // termina una posible línea cortada
    }

    public void punto(PuntoGps p) throws IOException {
        escribir(String.format(Locale.ROOT, "P,%d,%.7f,%.7f,%s,%.1f,%s", p.ms(), p.lat(), p.lon(),
                p.altura() == null ? "" : String.format(Locale.ROOT, "%.1f", p.altura()), p.precision(),
                p.fc() == null ? "" : p.fc().toString()));
    }

    public void vuelta(boolean descansoSiguiente) throws IOException {
        escribir("V," + (descansoSiguiente ? 1 : 0));
    }

    public void pausa() throws IOException {
        escribir("PAUSA");
    }

    public void seguir() throws IOException {
        escribir("SEGUIR");
    }

    private void escribir(String linea) throws IOException {
        if (salida == null) throw new IOException("El diario no está abierto.");
        salida.write(linea);
        salida.write('\n');
        salida.flush();
    }

    public void cerrar() {
        if (salida == null) return;
        try {
            salida.close();
        } catch (IOException ignorada) {
            // ya está todo escrito con flush
        }
        salida = null;
    }

    public void borrar() {
        cerrar();
        //noinspection ResultOfMethodCallIgnored
        archivo.delete();
    }

    public Rearmado leer() throws IOException {
        return rearmar(Files.readAllLines(archivo.toPath(), StandardCharsets.UTF_8));
    }

    static Rearmado rearmar(List<String> lineas) {
        long ciclo = -1;
        String sesion = null;
        boolean elegida = false;
        String zapatilla = null;
        Recorrido r = new Recorrido();
        for (String l : lineas) {
            String[] c = l.split(",", -1);
            try {
                if (c[0].equals("S") && (c.length == 3 || c.length == 4)) {
                    ciclo = Long.parseLong(c[1]);
                    sesion = c[2].equals("-") ? null : c[2];
                    if (c.length == 4 && c[3].equals("B")) r.cortarPorBloques();
                } else if (l.startsWith("Z,")) {
                    elegida = true;
                    zapatilla = l.length() > 2 ? l.substring(2) : null;
                } else if (l.equals("V,0") || l.equals("V,1")) {
                    r.cortarVuelta(l.equals("V,1"));
                } else if (c[0].equals("P") && c.length == 7) {
                    r.agregar(new PuntoGps(Long.parseLong(c[1]), Double.parseDouble(c[2]), Double.parseDouble(c[3]),
                            c[4].isEmpty() ? null : Double.parseDouble(c[4]), Float.parseFloat(c[5]),
                            c[6].isEmpty() ? null : Integer.parseInt(c[6])));
                } else if (l.equals("PAUSA")) {
                    r.pausar();
                } else if (l.equals("SEGUIR")) {
                    r.seguir();
                }
            } catch (NumberFormatException cortada) {
                // línea a medio escribir: se saltea
            }
        }
        return new Rearmado(ciclo, sesion, r, elegida, zapatilla);
    }
}
