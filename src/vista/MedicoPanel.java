package vista;

import dao.EspecialidadDAO;
import dao.MedicoDAO;
import java.sql.SQLException;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import modelo.Medico;
import modelo.Opcion;

public class MedicoPanel extends FormularioPanel {

    private final JTextField txtNombreCompleto = new JTextField(22);
    private final JTextField txtCedulaProfesional = new JTextField(22);
    private final JComboBox<Opcion> cmbEspecialidades = new JComboBox<>();
    private final EspecialidadDAO especialidadDAO = new EspecialidadDAO();
    private final MedicoDAO dao = new MedicoDAO();

    public MedicoPanel() {
        super("Registro de Médicos");

        agregarFila("Nombre Completo * (máx. 100):", txtNombreCompleto);
        agregarFila("Cédula Profesional * (máx. 20):", txtCedulaProfesional);
        agregarFila("Especialidad *:", cmbEspecialidades);
        agregarBotones("Guardar Médico", this::guardar, this::limpiar);

        cargarEspecialidades();
    }

    //recarga el combo al entrar al modulo por si se agrego o edito una especialidad
    @Override
    protected void alMostrar() {
        cargarEspecialidades();
    }

    //llena el combo y lo deja en -1 para obligar a elegir manualmente
    private void cargarEspecialidades() {
        cmbEspecialidades.removeAllItems();
        try {
            for (Opcion op : especialidadDAO.listar()) {
                cmbEspecialidades.addItem(op);
            }
            cmbEspecialidades.setSelectedIndex(-1);
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void guardar() {
        String nombre = txtNombreCompleto.getText().trim();
        String cedula = txtCedulaProfesional.getText().trim();

        if (nombre.isEmpty() || cedula.isEmpty()) {
            advertir("Nombre completo y Cédula profesional son obligatorios.");
            return;
        }
        if (nombre.length() > 100 || cedula.length() > 20) {
            advertir("Uno o más campos exceden la longitud máxima permitida.");
            return;
        }
        //permite solo letras y numeros en cedula profesional
        if (!cedula.matches("[a-zA-Z0-9]+")) {
            advertir("La cédula profesional solo puede contener letras y números.");
            return;
        }
        if (cmbEspecialidades.getSelectedItem() == null) {
            advertir("Seleccione una especialidad. Si no hay ninguna, regístrela primero en el módulo Especialidades.");
            return;
        }

        //extrae el id de la especialidad desde el record Opcion elegido
        Opcion especialidadSeleccionada = (Opcion) cmbEspecialidades.getSelectedItem();

        try {
            int idGenerado = dao.insertar(new Medico(nombre, cedula, especialidadSeleccionada.id()));
            informar("Médico registrado correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void limpiar() {
        txtNombreCompleto.setText("");
        txtCedulaProfesional.setText("");
        cmbEspecialidades.setSelectedIndex(-1);
        txtNombreCompleto.requestFocus();
    }
}