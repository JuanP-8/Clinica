package vista;

import dao.ReporteDAO;
import java.util.concurrent.Callable;
import javax.swing.JTextField;
import modelo.ResultadoTabla;

public class ReportePacientesPanel extends ReporteBasePanel {

    //filtra por nombre completo o telefono desde ReporteBasePanel
    private final JTextField txtBusqueda = new JTextField();
    private final ReporteDAO dao = new ReporteDAO();

    public ReportePacientesPanel() {
        agregarFiltro("Nombre o teléfono:", txtBusqueda);
    }

    //devuelve la consulta parametrizada para ejecutarla en segundo plano
    @Override
    protected Callable<ResultadoTabla> prepararConsulta() {
        String texto = textoONulo(txtBusqueda);
        return () -> dao.pacientes(texto);
    }

    @Override
    protected void limpiarFiltros() {
        txtBusqueda.setText("");
    }

    @Override
    protected String tituloReporte() {
        return "Directorio de Pacientes";
    }
}
