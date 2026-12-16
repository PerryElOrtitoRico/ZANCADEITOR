package com.running.ui;

import com.francos.ui.TemaFrancOS;
import com.running.model.Zapatilla;
import com.running.registro.UsoZapatilla;
import com.running.service.datos.ZapatillaRepo;
import com.running.service.fotos.BuscadorFotos;
import com.running.service.fotos.FotoZapatilla;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Alta y edición de una zapatilla, con la foto (buscada, por link o de un archivo). Guarda y borra él mismo. */
final class ZapatillaDialog extends JDialog {

    private static final long MAX_ARCHIVO = 50L * 1024 * 1024;

    private final ZapatillaRepo repo;
    private final BuscadorFotos buscador;
    private final Zapatilla original;
    private final JTextField marca = new JTextField(18);
    private final JTextField modelo = new JTextField(18);
    private final JTextField kmMaximos = new JTextField(6);
    private final JTextField kmPrevios = new JTextField("0", 6);
    private final Map<UsoZapatilla, JCheckBox> usos = new EnumMap<>(UsoZapatilla.class);
    private final JLabel vistaFoto = new JLabel("Sin foto", SwingConstants.CENTER);
    private final JLabel mensajeFoto = new JLabel(" ");
    private final JPanel candidatos = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
    private final List<JButton> botonesFoto = new ArrayList<>();
    private BufferedImage fotoNueva;
    private boolean cambio;
    private SwingWorker<Integer, BufferedImage> busqueda;

    /**
     * @param z la zapatilla a editar o null para una nueva
     * @param foto su foto guardada o null
     */
    ZapatillaDialog(Window padre, ZapatillaRepo repo, BuscadorFotos buscador, Zapatilla z, BufferedImage foto) {
        super(padre, z == null ? "Agregar zapatilla" : "Editar zapatilla", ModalityType.APPLICATION_MODAL);
        this.repo = repo;
        this.buscador = buscador;
        this.original = z;

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        fila(form, c, 0, "Marca", marca);
        fila(form, c, 1, "Modelo", modelo);
        JPanel cajas = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (UsoZapatilla u : UsoZapatilla.values()) {
            JCheckBox caja = new JCheckBox(u.texto());
            usos.put(u, caja);
            cajas.add(caja);
        }
        fila(form, c, 2, "Usos", cajas);
        fila(form, c, 3, "Km máximos", kmMaximos);
        fila(form, c, 4, "Km previos", kmPrevios);
        JLabel ayuda = new JLabel("Los que ya traía antes de cargarla.");
        ayuda.setForeground(Estilo.gris());
        c.gridx = 1;
        c.gridy = 5;
        form.add(ayuda, c);

        vistaFoto.setPreferredSize(new Dimension(TarjetaZapatilla.LADO_FOTO, TarjetaZapatilla.LADO_FOTO));
        vistaFoto.setForeground(Estilo.gris());
        vistaFoto.setBorder(BorderFactory.createDashedBorder(Estilo.linea(), 4, 3));
        if (foto != null) mostrarFoto(foto);
        JPanel botones = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        botones.add(boton("Buscar foto", this::buscarFoto));
        botones.add(boton("Pegar link…", this::pegarLink));
        botones.add(boton("Elegir archivo…", this::elegirArchivo));
        JPanel botonesArriba = new JPanel(new BorderLayout());
        botonesArriba.add(botones, BorderLayout.NORTH);
        mensajeFoto.setForeground(Estilo.gris());
        botonesArriba.add(mensajeFoto, BorderLayout.SOUTH);
        JPanel fotoPanel = new JPanel(new BorderLayout(12, 8));
        fotoPanel.setBorder(BorderFactory.createTitledBorder("Foto"));
        fotoPanel.add(vistaFoto, BorderLayout.WEST);
        fotoPanel.add(botonesArriba, BorderLayout.CENTER);
        fotoPanel.add(candidatos, BorderLayout.SOUTH);

        JPanel abajo = new JPanel(new BorderLayout());
        if (z != null) {
            JButton borrar = new JButton("Borrar");
            borrar.addActionListener(e -> borrar());
            abajo.add(borrar, BorderLayout.WEST);
        }
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton cancelar = new JButton("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JButton guardar = TemaFrancOS.botonPrincipal("Guardar");
        guardar.addActionListener(e -> guardar());
        derecha.add(cancelar);
        derecha.add(guardar);
        abajo.add(derecha, BorderLayout.EAST);

        JPanel todo = new JPanel(new BorderLayout(0, 12));
        todo.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        todo.add(form, BorderLayout.NORTH);
        todo.add(fotoPanel, BorderLayout.CENTER);
        todo.add(abajo, BorderLayout.SOUTH);
        setContentPane(todo);
        getRootPane().setDefaultButton(guardar);
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        if (z != null) {
            marca.setText(z.marca());
            modelo.setText(z.modelo());
            z.usos().forEach(u -> usos.get(u).setSelected(true));
            kmMaximos.setText(km(z.kmMaximos()));
            kmPrevios.setText(km(z.kmPrevios()));
        }
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(padre);
    }

    @Override
    public void dispose() {
        if (busqueda != null) busqueda.cancel(true);
        super.dispose();
    }

    /** Verdadero si se guardó o se borró la zapatilla. */
    boolean cambio() {
        return cambio;
    }

    // ---- guardar y borrar ----------------------------------------------------------------------------------

    private void guardar() {
        double max;
        double previos;
        try {
            max = numero(kmMaximos.getText(), "Los km máximos");
            previos = kmPrevios.getText().isBlank() ? 0 : numero(kmPrevios.getText(), "Los km previos");
        } catch (IllegalArgumentException e) {
            Avisos.error(this, "No se pudo guardar", e);
            return;
        }
        List<UsoZapatilla> elegidos = usos.entrySet().stream().filter(e -> e.getValue().isSelected())
                .map(Map.Entry::getKey).toList();
        Zapatilla guardada;
        try {
            guardada = repo.guardar(new Zapatilla(original == null ? null : original.id(), marca.getText(),
                    modelo.getText(), elegidos, max, previos));
        } catch (SQLException | IllegalArgumentException e) {
            Avisos.error(this, "No se pudo guardar", e);
            return;
        }
        cambio = true;
        if (fotoNueva != null) {
            try {
                FotoZapatilla.guardar(fotoNueva, archivoFoto(guardada.id()));
            } catch (IOException e) {
                Avisos.error(this, "La zapatilla se guardó, pero la foto no", e);
            }
        }
        dispose();
    }

    private void borrar() {
        if (!Avisos.confirmar(this, "Borrar zapatilla", "¿Borrar " + original.marca() + " " + original.modelo()
                + "? Las salidas que la usaron dejan de contarle km.")) return;
        try {
            repo.borrar(original.id());
        } catch (SQLException e) {
            Avisos.error(this, "No se pudo borrar", e);
            return;
        }
        cambio = true;
        try {
            Files.deleteIfExists(archivoFoto(original.id()));
        } catch (IOException e) {
            Avisos.error(this, "La zapatilla se borró, pero quedó su foto", e);
        }
        dispose();
    }

    private Path archivoFoto(String id) {
        return repo.carpetaFotos().resolve(id + ".jpg");
    }

    // ---- foto ----------------------------------------------------------------------------------------------

    private void buscarFoto() {
        if (marca.getText().isBlank() || modelo.getText().isBlank()) {
            mensajeFoto.setText("Escribí la marca y el modelo para buscar.");
            return;
        }
        String m = marca.getText().strip();
        String mo = modelo.getText().strip();
        candidatos.removeAll();
        ocupado(true, "Buscando fotos…");
        busqueda = new SwingWorker<Integer, BufferedImage>() {
            @Override
            protected Integer doInBackground() {
                int encontradas = 0;
                for (URI u : buscador.buscar(m, mo)) {
                    if (isCancelled()) break;
                    // solo la copia achicada: no guardar en memoria las originales de hasta 6000 px
                    Optional<BufferedImage> img = buscador.bajar(u).flatMap(ZapatillaDialog::leerSinError)
                            .map(i -> FotoZapatilla.achicar(i, FotoZapatilla.LADO_GUARDADO));
                    if (img.isPresent()) {
                        encontradas++;
                        publish(img.get());
                    }
                }
                return encontradas;
            }

            @Override
            protected void process(List<BufferedImage> imagenes) {
                for (BufferedImage img : imagenes) {
                    JButton b = new JButton(new ImageIcon(TarjetaZapatilla.escalar(img, 80)));
                    b.setToolTipText("Usar esta foto");
                    b.getAccessibleContext().setAccessibleName("Foto encontrada " + (candidatos.getComponentCount() + 1));
                    b.addActionListener(e -> elegir(img));
                    candidatos.add(b);
                }
                refrescar();
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                int n;
                try {
                    n = get();
                } catch (InterruptedException | ExecutionException e) {
                    n = 0;
                }
                ocupado(false, n == 0 ? "No se encontraron fotos. Probá con «Pegar link…» o «Elegir archivo…»."
                        : "Hacé clic en la foto que quieras usar.");
            }
        };
        busqueda.execute();
    }

    private void pegarLink() {
        String texto = JOptionPane.showInputDialog(this, "Link de la imagen (https):", "Pegar link",
                JOptionPane.PLAIN_MESSAGE);
        if (texto == null || texto.isBlank()) return;
        URI uri;
        try {
            uri = URI.create(texto.strip());
        } catch (IllegalArgumentException e) {
            mensajeFoto.setText("Ese link no es válido.");
            return;
        }
        ocupado(true, "Bajando la imagen…");
        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws IOException {
                byte[] datos = buscador.bajar(uri).orElseThrow(() -> new IOException(
                        "No se pudo bajar la imagen de ese link (tiene que ser https y una imagen de hasta 5 MB)."));
                return FotoZapatilla.leer(datos);
            }

            @Override
            protected void done() {
                ocupado(false, " ");
                try {
                    elegir(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    mensajeFoto.setText(e.getCause().getMessage());
                }
            }
        }.execute();
    }

    private void elegirArchivo() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Imágenes (jpg, png, gif, bmp)", "jpg", "jpeg", "png", "gif",
                "bmp"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path archivo = fc.getSelectedFile().toPath();
        try {
            if (Files.size(archivo) > MAX_ARCHIVO) throw new IOException("El archivo pesa más de 50 MB.");
            elegir(FotoZapatilla.leer(Files.readAllBytes(archivo)));
        } catch (IOException e) {
            mensajeFoto.setText(e.getMessage());
        }
    }

    private void elegir(BufferedImage img) {
        fotoNueva = img;
        mostrarFoto(img);
        mensajeFoto.setText("Se guarda al tocar «Guardar».");
    }

    private void mostrarFoto(BufferedImage img) {
        vistaFoto.setText(null);
        vistaFoto.setIcon(new ImageIcon(TarjetaZapatilla.escalar(img, TarjetaZapatilla.LADO_FOTO)));
    }

    private static Optional<BufferedImage> leerSinError(byte[] datos) {
        try {
            return Optional.of(FotoZapatilla.leer(datos));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private void ocupado(boolean si, String texto) {
        botonesFoto.forEach(b -> b.setEnabled(!si));
        mensajeFoto.setText(texto);
        refrescar();
    }

    private void refrescar() {
        candidatos.revalidate();
        candidatos.repaint();
        if (isDisplayable()) pack();
    }

    // ---- armado --------------------------------------------------------------------------------------------

    private JButton boton(String texto, Runnable accion) {
        JButton b = new JButton(texto);
        b.addActionListener(e -> accion.run());
        botonesFoto.add(b);
        return b;
    }

    private static void fila(JPanel form, GridBagConstraints c, int y, String rotulo, JComponent campo) {
        c.gridx = 0;
        c.gridy = y;
        JLabel l = new JLabel(rotulo);
        l.setLabelFor(campo);
        form.add(l, c);
        c.gridx = 1;
        form.add(campo, c);
    }

    private static double numero(String texto, String nombre) {
        try {
            double d = Double.parseDouble(texto.strip().replace(',', '.'));
            if (Double.isFinite(d)) return d;
        } catch (NumberFormatException e) {
            // cae al aviso de abajo
        }
        throw new IllegalArgumentException(nombre + " tienen que ser un número.");
    }

    private static String km(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
