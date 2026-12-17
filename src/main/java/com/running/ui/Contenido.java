package com.running.ui;

import com.francos.ui.BarraHerramientas;
import com.francos.ui.BarraLateral;
import com.francos.ui.Glifo;
import com.running.model.Usuario;
import com.running.service.datos.CicloRepo;
import com.running.service.datos.CorredorRepo;
import com.running.service.datos.Database;
import com.running.service.datos.RegistroRepo;
import com.running.service.datos.TablasRepo;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import panel.cliente.ConexionPanel;
import panel.cliente.PanelCompartido;

/**
 * Todo lo de adentro de la ventana: barra lateral (Plan, Progreso, Macrociclo, Corredor, Calzado y Plantillas),
 * barra de herramientas con la acción principal y el aviso del Panel, las secciones y la barra de estado. Va aparte de
 * {@link VentanaPrincipal} para poder dibujarlo sin pantalla.
 */
final class Contenido extends JPanel {

    private final JLabel barraEstado = new JLabel(" ");
    private final BarraLateral lateral;
    private final Timer aviso;

    /** Con {@code usaPanel} en false (perfiles que no son el primero) no se toca el Panel. */
    Contenido(Database db, PanelCompartido panel, Usuario usuario, boolean usaPanel) {
        super(new BorderLayout());
        Color verde = Estilo.acento();
        lateral = new BarraLateral()
                .grupo("ENTRENAMIENTO")
                .seccion("Plan", Glifo.PLAN, verde)
                .seccion("Progreso", Glifo.PROGRESO, verde)
                .seccion("Macrociclo", Glifo.CALENDARIO, verde)
                .grupo("AJUSTES")
                .seccion("Corredor", Glifo.METAS, verde)
                .seccion("Calzado", Glifo.REGISTRO, verde)
                .seccion("Plantillas", Glifo.LIBRO, verde);
        Runnable irAPlan = () -> lateral.elegir("Plan");
        long u = usuario.id();
        PlanPanel plan = new PlanPanel(new CicloRepo(db, u), new CorredorRepo(db, u), new TablasRepo(db),
                new RegistroRepo(db, u), new com.running.service.datos.ZapatillaRepo(db, u), usaPanel ? panel : null,
                this::estado);
        CardLayout cartas = new CardLayout();
        JPanel centro = new JPanel(cartas);
        centro.add(plan, "Plan");
        centro.add(new ProgresoPanel(new CicloRepo(db, u), new CorredorRepo(db, u), new RegistroRepo(db, u), this::estado,
                irAPlan), "Progreso");
        centro.add(new MacrocicloPanel(new CicloRepo(db, u), this::estado, irAPlan), "Macrociclo");
        centro.add(new CorredorPanel(new CorredorRepo(db, u), this::estado), "Corredor");
        centro.add(new CalzadoPanel(new com.running.service.datos.ZapatillaRepo(db, u),
                new com.running.service.fotos.BuscadorFotos(), plan::reenviarPlanAlPanel, this::estado), "Calzado");
        centro.add(new PlantillasPanel(new TablasRepo(db), this::estado), "Plantillas");

        BarraHerramientas barra = new BarraHerramientas("Plan");
        barra.setAccion("Traer del celular", e -> plan.traerDelCelular());
        lateral.alElegir(nombre -> {
            cartas.show(centro, nombre);
            barra.setTitulo(nombre);
            barra.setExtra(null);
            if (nombre.equals("Plan")) barra.setAccion("Traer del celular", e -> plan.traerDelCelular());
            // Las secciones que muestran datos de otras vuelven a leerlos al abrirse
            for (Component c : centro.getComponents()) {
                if (c.isVisible() && c instanceof Recargable r) r.recargar();
            }
        });
        // shortcut: lee la cola del Panel cada 5 s en el hilo de Swing; si la cola crece mucho, pasarlo a un hilo aparte
        aviso = new Timer(5000, e -> {
            ConexionPanel c = panel.get();
            barra.setAviso(TextosProgreso.avisoPanel(c.activo(), c.pendientes()));
        });
        aviso.setInitialDelay(0);
        if (usaPanel) aviso.start();
        else barra.setAviso("Panel: solo el primer perfil");

        JPanel derecha = new JPanel(new BorderLayout());
        derecha.add(barra, BorderLayout.NORTH);
        derecha.add(centro, BorderLayout.CENTER);
        derecha.add(armarEstado(), BorderLayout.SOUTH);
        add(lateral, BorderLayout.WEST);
        add(derecha, BorderLayout.CENTER);
    }

    /** Elige una sección de la barra lateral por nombre. */
    void elegir(String seccion) {
        lateral.elegir(seccion);
    }

    /** Frena la lectura periódica de la cola del Panel. */
    void cerrar() {
        aviso.stop();
    }

    private JPanel armarEstado() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Estilo.linea()),
                BorderFactory.createEmptyBorder(4, 12, 4, 12)));
        barraEstado.setForeground(Estilo.gris());
        p.add(barraEstado, BorderLayout.CENTER);
        JLabel datos = new JLabel("Datos: " + Database.rutaPorDefecto());
        datos.setForeground(Estilo.gris());
        p.add(datos, BorderLayout.EAST);
        return p;
    }

    private void estado(String texto) {
        barraEstado.setText(texto);
    }
}
