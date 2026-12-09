package vista;

import dao.PacienteDAO;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.swing.JTextField;
import modelo.Paciente;

public class PacientePanel extends FormularioPanel {

    private final JTextField txtNombre = new JTextField(22);
    private final JTextField txtApellidos = new JTextField(22);
    private final JTextField txtFechaNacimiento = new JTextField(22);
    private final JTextField txtTelefono = new JTextField(22);
    private final JTextField txtEmail = new JTextField(22);
    private final PacienteDAO dao = new PacienteDAO();

    public PacientePanel() {
        super("Registro de Pacientes");

        agregarFila("Nombre * (máx. 50):", txtNombre);
        agregarFila("Apellidos * (máx. 50):", txtApellidos);
        agregarFila("Fecha Nacimiento * (AAAA-MM-DD):", txtFechaNacimiento);
        agregarFila("Teléfono * (máx. 15):", txtTelefono);
        agregarFila("Email (opcional, máx. 100):", txtEmail);
        agregarBotones("Guardar Paciente", this::guardar, this::limpiar);
    }

    private void guardar() {
        String nombre = txtNombre.getText().trim();
        String apellidos = txtApellidos.getText().trim();
        String fechaTexto = txtFechaNacimiento.getText().trim();
        String telefono = txtTelefono.getText().trim();
        String email = txtEmail.getText().trim();

        if (nombre.isEmpty() || apellidos.isEmpty() || fechaTexto.isEmpty() || telefono.isEmpty()) {
            advertir("Nombre, Apellidos, Fecha de Nacimiento y Teléfono son obligatorios.");
            return;
        }
        //revisa longitudes maximas exactas de la tabla Pacientes en SQL
        if (nombre.length() > 50 || apellidos.length() > 50 || telefono.length() > 15 || email.length() > 100) {
            advertir("Uno o más campos exceden la longitud máxima permitida.");
            return;
        }
        //solo acepta numeros y guiones para el telefono
        if (!telefono.matches("[0-9-]+")) {
            advertir("El teléfono solo puede contener dígitos y guiones.");
            return;
        }

        //LocalDate.parse usa formato ISO estricto y rechaza fechas inexistentes (ej. 30 de feb)
        LocalDate fechaNac;
        try {
            fechaNac = LocalDate.parse(fechaTexto);
        } catch (DateTimeParseException ex) {
            advertir("Fecha inválida. Use el formato AAAA-MM-DD con una fecha real del calendario (ej. 1995-12-31).");
            return;
        }

        //misma regla que SQL Server: ni fecha futura ni anterior a 1900
        if (fechaNac.isAfter(LocalDate.now()) || fechaNac.isBefore(LocalDate.of(1900, 1, 1))) {
            advertir("La fecha de nacimiento no puede ser futura ni anterior al año 1900.");
            return;
        }

        //envia el record Paciente al DAO y limpia campos al guardar
        try {
            int idGenerado = dao.insertar(new Paciente(nombre, apellidos, fechaNac, telefono, email));
            informar("Paciente registrado correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void limpiar() {
        txtNombre.setText("");
        txtApellidos.setText("");
        txtFechaNacimiento.setText("");
        txtTelefono.setText("");
        txtEmail.setText("");
        txtNombre.requestFocus();
    }
}