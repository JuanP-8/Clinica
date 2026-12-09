package vista;

import dao.MedicoDAO;
import dao.ReporteDAO;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.concurrent.Callable;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import modelo.Opcion;
import modelo.ResultadoTabla;

public class ReporteCitasPanel extends ReporteBasePanel {

    private static final String TODOS_LOS_ESTADOS = "Todos los estados";
    private static final Opcion TODOS_LOS_MEDICOS = new Opcion(0, "Todos los médicos"); //id 0 indica sin filtro de medico
    private static final String[] ESTADOS = {
        TODOS_LOS_ESTADOS, "Programada", "Confirmada", "En Espera", "En Consulta", "Finalizada", "Cancelada", "No Asistió"
    };

    private final JTextField txtDesde = new JTextField();
    private final JTextField txtHasta = new JTextField();
    private final JComboBox<String> cmbEstado = new JComboBox<>(ESTADOS);
    private final JComboBox<Opcion> cmbMedico = new JComboBox<>();

    private final MedicoDAO medicoDAO = new MedicoDAO();
    private final ReporteDAO dao = new ReporteDAO();

    public ReporteCitasPanel() {
        cmbMedico.addItem(TODOS_LOS_MEDICOS);

        agregarFiltro("Desde (AAAA-MM-DD):", txtDesde);
        agregarFiltro("Hasta (AAAA-MM-DD):", txtHasta);
        agregarFiltro("Estado:", cmbEstado);
        agregarFiltro("Médico:", cmbMedico);
    }

    //limpia filtros, actualiza lista de medicos desde BD y recarga la tabla
    @Override
    protected void alMostrar() {
        limpiarFiltros();
        recargarMedicos();
        buscar();
    }

    //recarga el combo de medicos y conserva el elegido si se llama fuera de alMostrar()
    private void recargarMedicos() {
        Opcion previo = (Opcion) cmbMedico.getSelectedItem();
        cmbMedico.removeAllItems();
        cmbMedico.addItem(TODOS_LOS_MEDICOS);
        try {
            for (Opcion op : medicoDAO.listar()) {
                cmbMedico.addItem(op);
            }
        } catch (SQLException ex) {
            // Si falla (conexión o permisos), buscar() mostrará el error al consultar.
        }
        restaurarMedico(previo);
    }

    //busca por id y no por equals para mantener la seleccion aunque cambie el nombre del medico
    private void restaurarMedico(Opcion previo) {
        if (previo != null) {
            for (int i = 0; i < cmbMedico.getItemCount(); i++) {
                if (cmbMedico.getItemAt(i).id() == previo.id()) {
                    cmbMedico.setSelectedIndex(i);
                    return;
                }
            }
        }
        cmbMedico.setSelectedItem(TODOS_LOS_MEDICOS);
    }

    //indice 0 o id 0 equivalen a "todos" y se mandan como null para no filtrar en SQL
    @Override
    protected Callable<ResultadoTabla> prepararConsulta() {
        LocalDate desde = leerFecha(txtDesde, "Desde");
        LocalDate hasta = leerFecha(txtHasta, "Hasta");
        validarRango(desde, hasta);

        String estado = cmbEstado.getSelectedIndex() <= 0 ? null : (String) cmbEstado.getSelectedItem();
        Opcion medico = (Opcion) cmbMedico.getSelectedItem();
        Integer idMedico = (medico == null || medico.id() == 0) ? null : medico.id();

        return () -> dao.agendaCitas(desde, hasta, estado, idMedico);
    }

    @Override
    protected void limpiarFiltros() {
        txtDesde.setText("");
        txtHasta.setText("");
        cmbEstado.setSelectedIndex(0);
        cmbMedico.setSelectedItem(TODOS_LOS_MEDICOS);
    }

    @Override
    protected String tituloReporte() {
        return "Agenda de Citas";
    }
}
