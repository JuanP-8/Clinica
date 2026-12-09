package vista;

import dao.EliminacionDAO;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import modelo.ResultadoTabla;

public class EliminacionesPanel extends JPanel {

    private final JTabbedPane pestanas = new JTabbedPane();
    private final EliminacionDAO dao = new EliminacionDAO();

    public EliminacionesPanel(boolean esAdministrador) {
        setLayout(new BorderLayout());
        setBackground(FormularioPanel.COLOR_FONDO);

        JLabel titulo = new JLabel("Eliminación de Registros");
        titulo.setFont(FormularioPanel.FUENTE_TITULO);
        titulo.setForeground(FormularioPanel.COLOR_PRIMARIO);
        titulo.setBorder(BorderFactory.createEmptyBorder(20, 25, 5, 25));
        add(titulo, BorderLayout.NORTH);

        pestanas.setFont(FormularioPanel.FUENTE_BOTON);

        pestanas.addTab("Pacientes", new EliminacionBasePanel() {
            @Override
            protected ResultadoTabla consultar() throws SQLException {
                return dao.listarPacientes();
            }

            @Override
            protected int borrar(int id) throws SQLException {
                return dao.eliminarPaciente(id);
            }

            @Override
            protected String mensajeRestriccion() {
                return "No se puede eliminar el paciente porque tiene citas registradas.";
            }
        });

        pestanas.addTab("Citas", new EliminacionBasePanel() {
            @Override
            protected ResultadoTabla consultar() throws SQLException {
                return dao.listarCitas();
            }

            @Override
            protected int borrar(int id) throws SQLException {
                return dao.eliminarCita(id);
            }

            //en BD Citas tiene ON DELETE CASCADE hacia DetallesAtencion y solo borra estado Programada
            @Override
            protected String advertenciaCascada() {
                return "Se eliminarán también todos los detalles de atención de esta cita.";
            }

            @Override
            protected String mensajeSinEfecto() {
                return "Solo se pueden eliminar citas en estado Programada.";
            }
        });

        //recepcion solo ve Pacientes y Citas; las demas pestanas son solo para el DBA
        if (esAdministrador) {
            pestanas.addTab("Detalles de Atención", new EliminacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarDetalles();
                }

                @Override
                protected int borrar(int id) throws SQLException {
                    return dao.eliminarDetalle(id);
                }

                //solo borra detalles cuya cita siga en estado Programada
                @Override
                protected String mensajeSinEfecto() {
                    return "Solo se pueden eliminar detalles de citas en estado Programada.";
                }
            });

            pestanas.addTab("Médicos", new EliminacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarMedicos();
                }

                @Override
                protected int borrar(int id) throws SQLException {
                    return dao.eliminarMedico(id);
                }

                @Override
                protected String mensajeRestriccion() {
                    return "No se puede eliminar el médico porque tiene citas registradas.";
                }
            });

            pestanas.addTab("Especialidades", new EliminacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarEspecialidades();
                }

                @Override
                protected int borrar(int id) throws SQLException {
                    return dao.eliminarEspecialidad(id);
                }

                @Override
                protected String mensajeRestriccion() {
                    return "No se puede eliminar la especialidad porque hay médicos con esa especialidad.";
                }
            });

            pestanas.addTab("Servicios Médicos", new EliminacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarServicios();
                }

                @Override
                protected int borrar(int id) throws SQLException {
                    return dao.eliminarServicio(id);
                }

                @Override
                protected String mensajeRestriccion() {
                    return "No se puede eliminar el servicio porque está registrado en detalles de atención.";
                }
            });
        }

        add(pestanas, BorderLayout.CENTER);

        //refresca automaticamente la pestana activa al entrar al modulo o cambiar de pestana
        pestanas.addChangeListener(e -> refrescarPestanaActual());
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                refrescarPestanaActual();
            }
        });
    }

    private void refrescarPestanaActual() {
        Component actual = pestanas.getSelectedComponent();
        if (actual instanceof EliminacionBasePanel panel) {
            panel.alMostrar();
        }
    }
}
