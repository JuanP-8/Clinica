package vista;

import dao.EspecialidadDAO;
import java.sql.SQLException;
import javax.swing.JTextField;
import modelo.Especialidad;

public class EspecialidadPanel extends FormularioPanel {

    private final JTextField txtNombreEspecialidad = new JTextField(22);
    private final EspecialidadDAO dao = new EspecialidadDAO();

    public EspecialidadPanel() {
        super("Registro de Especialidades");

        agregarFila("Nombre Especialidad * (máx. 100):", txtNombreEspecialidad);
        agregarBotones("Guardar Especialidad", this::guardar, this::limpiar);
    }

    //alta simple: valida campo obligatorio y tope de 100 caracteres antes de insertar
    private void guardar() {
        String nombre = txtNombreEspecialidad.getText().trim();

        if (nombre.isEmpty()) {
            advertir("El nombre de la especialidad es obligatorio.");
            return;
        }
        if (nombre.length() > 100) {
            advertir("El nombre de la especialidad excede la longitud máxima permitida (100 caracteres).");
            return;
        }

        try {
            int idGenerado = dao.insertar(new Especialidad(nombre));
            informar("Especialidad registrada correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void limpiar() {
        txtNombreEspecialidad.setText("");
        txtNombreEspecialidad.requestFocus();
    }
}