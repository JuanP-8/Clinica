package vista;

import dao.CitaDAO;
import dao.MedicoDAO;
import dao.PacienteDAO;
import java.awt.Color;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import modelo.Cita;
import modelo.Opcion;

public class CitaPanel extends FormularioPanel {

    //ResolverStyle.STRICT rechaza horas invalidas como 24:00
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final Color COLOR_SOLO_LECTURA = new Color(241, 245, 249);

    private final JComboBox<Opcion> cmbPacientes = new JComboBox<>();
    private final JComboBox<Opcion> cmbMedicos = new JComboBox<>();
    private final SelectorFecha selFecha = new SelectorFecha(LocalDate.now());
    private final JTextField txtHora = new JTextField(22);
    // Toda cita nueva nace en estado Programada; los cambios de estado se gestionan en Actualizaciones
    private final JTextField txtEstado = new JTextField(Cita.ESTADO_PROGRAMADA);
    private final JTextField txtMotivo = new JTextField(22);

    private final PacienteDAO pacienteDAO = new PacienteDAO();
    private final MedicoDAO medicoDAO = new MedicoDAO();
    private final CitaDAO dao = new CitaDAO();

    public CitaPanel() {
        super("Registro de Citas");

        txtEstado.setEditable(false);
        txtEstado.setBackground(COLOR_SOLO_LECTURA);
        txtEstado.setForeground(COLOR_ETIQUETA);

        agregarFila("Paciente *:", cmbPacientes);
        agregarFila("Médico *:", cmbMedicos);
        agregarFila("Fecha *:", selFecha);
        agregarFila("Hora * (HH:mm):", txtHora);
        agregarFila("Estado inicial:", txtEstado);
        agregarFila("Motivo * (máx. 200):", txtMotivo);
        agregarBotones("Guardar Cita", this::guardar, this::limpiar);

        cargarPacientes();
        cargarMedicos();
    }

    //si la fecha quedo vacia pone la actual y refresca combos de pacientes y medicos
    @Override
    protected void alMostrar() {
        if (selFecha.getTexto().isEmpty()) {
            selFecha.setFecha(LocalDate.now());
        }
        cargarPacientes();
        cargarMedicos();
    }

    private void cargarPacientes() {
        cmbPacientes.removeAllItems();
        try {
            for (Opcion op : pacienteDAO.listar()) {
                cmbPacientes.addItem(op);
            }
            cmbPacientes.setSelectedIndex(-1);
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void cargarMedicos() {
        cmbMedicos.removeAllItems();
        try {
            for (Opcion op : medicoDAO.listar()) {
                cmbMedicos.addItem(op);
            }
            cmbMedicos.setSelectedIndex(-1);
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void guardar() {
        String fechaTexto = selFecha.getTexto();
        String horaTexto = txtHora.getText().trim();
        String motivo = txtMotivo.getText().trim();

        if (fechaTexto.isEmpty() || horaTexto.isEmpty() || motivo.isEmpty()) {
            advertir("Fecha, Hora y Motivo son obligatorios.");
            return;
        }
        if (motivo.length() > 200) {
            advertir("El motivo excede la longitud máxima permitida (200 caracteres).");
            return;
        }

        LocalDate fecha;
        try {
            fecha = selFecha.getFecha();
        } catch (DateTimeParseException ex) {
            advertir("Fecha inválida. Use el calendario o el formato AAAA-MM-DD (ej. 2026-10-25).");
            return;
        }

        LocalTime hora;
        try {
            hora = LocalTime.parse(horaTexto, FORMATO_HORA);
        } catch (DateTimeParseException ex) {
            advertir("Formato de hora inválido. Ingrese la hora en formato HH:mm (ej. 10:30).");
            return;
        }

        // Toda cita nueva nace en Programada, por lo que no puede agendarse en fecha u hora pasada
        if (fecha.isBefore(LocalDate.now())) {
            advertir("La fecha de una cita nueva no puede ser anterior a hoy.");
            return;
        }
        if (fecha.isEqual(LocalDate.now()) && hora.isBefore(LocalTime.now())) {
            advertir("La hora ingresada ya pasó. No se puede agendar una cita en un horario anterior al actual.");
            return;
        }

        if (cmbPacientes.getSelectedItem() == null) {
            advertir("Seleccione un paciente. Si no hay ninguno, regístrelo primero en el módulo Pacientes.");
            return;
        }
        if (cmbMedicos.getSelectedItem() == null) {
            advertir("Seleccione un médico. Si no hay ninguno, regístrelo primero en el módulo Médicos.");
            return;
        }

        Opcion pacienteSeleccionado = (Opcion) cmbPacientes.getSelectedItem();
        Opcion medicoSeleccionado = (Opcion) cmbMedicos.getSelectedItem();

        // Valida traslape tanto para el medico como para el paciente antes de insertar
        try {
            if (dao.existeCita(medicoSeleccionado.id(), fecha, hora)) {
                advertir("El médico ya tiene una cita en esa fecha y hora.");
                return;
            }
            if (dao.existeCitaPaciente(pacienteSeleccionado.id(), fecha, hora)) {
                advertir("El paciente ya tiene otra cita en esa fecha y hora.");
                return;
            }

            int idGenerado = dao.insertar(new Cita(
                    fecha, hora, Cita.ESTADO_PROGRAMADA, motivo,
                    pacienteSeleccionado.id(), medicoSeleccionado.id()));
            informar("Cita registrada correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void limpiar() {
        selFecha.setFecha(LocalDate.now());
        txtHora.setText("");
        txtMotivo.setText("");
        cmbPacientes.setSelectedIndex(-1);
        cmbMedicos.setSelectedIndex(-1);
        cmbPacientes.requestFocus();
    }
}
