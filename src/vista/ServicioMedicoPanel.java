package vista;

import dao.ServicioMedicoDAO;
import java.math.BigDecimal;
import java.sql.SQLException;
import javax.swing.JTextField;
import modelo.ServicioMedico;

public class ServicioMedicoPanel extends FormularioPanel {

    private final JTextField txtDescripcion = new JTextField(22);
    private final JTextField txtCostoBase = new JTextField(22);
    private final ServicioMedicoDAO dao = new ServicioMedicoDAO();

    public ServicioMedicoPanel() {
        super("Registro de Servicios Médicos");

        agregarFila("Descripción * (máx. 100):", txtDescripcion);
        agregarFila("Costo Base * (ej. 500.00):", txtCostoBase);
        agregarBotones("Guardar Servicio", this::guardar, this::limpiar);
    }

    private void guardar() {
        String descripcion = txtDescripcion.getText().trim();
        String costoTexto = txtCostoBase.getText().trim();

        if (descripcion.isEmpty() || costoTexto.isEmpty()) {
            advertir("Descripción y Costo Base son obligatorios.");
            return;
        }
        if (descripcion.length() > 100) {
            advertir("La descripción excede la longitud máxima permitida (100 caracteres).");
            return;
        }

        //usa BigDecimal para dinero exacto acorde a DECIMAL(10,2) de SQL Server
        BigDecimal costo;
        try {
            costo = new BigDecimal(costoTexto);
        } catch (NumberFormatException ex) {
            advertir("El costo base debe ser un valor numérico válido.");
            return;
        }

        //valida positivo, hasta 2 decimales y menor a 100 millones
        if (costo.compareTo(BigDecimal.ZERO) <= 0) {
            advertir("El costo base debe ser mayor a cero.");
            return;
        }
        if (costo.scale() > 2) {
            advertir("El costo base solo puede tener hasta 2 decimales.");
            return;
        }
        if (costo.compareTo(new BigDecimal("100000000")) >= 0) {
            advertir("El costo base debe ser menor a 100,000,000.");
            return;
        }

        try {
            int idGenerado = dao.insertar(new ServicioMedico(descripcion, costo));
            informar("Servicio médico registrado correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void limpiar() {
        txtDescripcion.setText("");
        txtCostoBase.setText("");
        txtDescripcion.requestFocus();
    }
}