package vista;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

public class ReportesPanel extends JPanel {

    //agrupa los tres reportes en pestanas dentro del mismo modulo
    private final JTabbedPane pestanas = new JTabbedPane();

    public ReportesPanel() {
        setLayout(new BorderLayout());
        setBackground(FormularioPanel.COLOR_FONDO);

        JLabel titulo = new JLabel("Consultas y Reportes");
        titulo.setFont(FormularioPanel.FUENTE_TITULO);
        titulo.setForeground(FormularioPanel.COLOR_PRIMARIO);
        titulo.setBorder(BorderFactory.createEmptyBorder(20, 25, 5, 25));
        add(titulo, BorderLayout.NORTH);

        pestanas.setFont(FormularioPanel.FUENTE_BOTON);
        pestanas.addTab("Agenda de Citas", new ReporteCitasPanel());
        pestanas.addTab("Historial de Atenciones", new ReporteAtencionesPanel());
        pestanas.addTab("Directorio de Pacientes", new ReportePacientesPanel());
        add(pestanas, BorderLayout.CENTER);

        // Cada vez que se cambia de pestaña, o se entra al módulo, se actualiza el reporte visible.
        pestanas.addChangeListener(e -> refrescarPestanaActual());
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                refrescarPestanaActual();
            }
        });
    }

    //refresca solo la pestana que esta visible actualmente
    private void refrescarPestanaActual() {
        Component actual = pestanas.getSelectedComponent();
        if (actual instanceof ReporteBasePanel reporte) {
            reporte.alMostrar();
        }
    }
}
