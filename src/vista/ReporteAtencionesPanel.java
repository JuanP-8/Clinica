package vista;

import dao.ReporteDAO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.Callable;
import javax.swing.JTextField;
import modelo.ResultadoTabla;

public class ReporteAtencionesPanel extends ReporteBasePanel {

    private static final int COLUMNA_SUBTOTAL = 5; //indice de la columna Subtotal que devuelve ReporteDAO.atenciones

    private final JTextField txtDesde = new JTextField();
    private final JTextField txtHasta = new JTextField();
    private final JTextField txtPaciente = new JTextField();

    private final ReporteDAO dao = new ReporteDAO();

    public ReporteAtencionesPanel() {
        agregarFiltro("Desde (AAAA-MM-DD):", txtDesde);
        agregarFiltro("Hasta (AAAA-MM-DD):", txtHasta);
        agregarFiltro("Paciente (nombre):", txtPaciente);
    }

    //prepara filtros y regresa la consulta como Callable para correrla en SwingWorker
    @Override
    protected Callable<ResultadoTabla> prepararConsulta() {
        LocalDate desde = leerFecha(txtDesde, "Desde");
        LocalDate hasta = leerFecha(txtHasta, "Hasta");
        validarRango(desde, hasta);
        String paciente = textoONulo(txtPaciente);

        return () -> dao.atenciones(desde, hasta, paciente);
    }

    //acumula la columna Subtotal con BigDecimal para mostrar total de ingresos al pie y en el PDF
    @Override
    protected String resumen(ResultadoTabla resultado) {
        BigDecimal total = BigDecimal.ZERO;
        if (resultado != null && resultado.filas() != null) {
            for (Object[] fila : resultado.filas()) {
                if (fila != null && fila.length > COLUMNA_SUBTOTAL && fila[COLUMNA_SUBTOTAL] != null) {
                    Object val = fila[COLUMNA_SUBTOTAL];
                    if (val instanceof BigDecimal bd) {
                        total = total.add(bd);
                    } else if (val instanceof Number num) {
                        total = total.add(BigDecimal.valueOf(num.doubleValue()));
                    }
                }
            }
        }
        int count = (resultado != null && resultado.filas() != null) ? resultado.filas().size() : 0;
        return String.format(Locale.of("es", "MX"),
                "%d servicio(s) registrado(s) - Total: $%,.2f", count, total);
    }

    @Override
    protected String tituloReporte() {
        return "Historial de Atenciones";
    }

    @Override
    protected void limpiarFiltros() {
        txtDesde.setText("");
        txtHasta.setText("");
        txtPaciente.setText("");
    }
}
