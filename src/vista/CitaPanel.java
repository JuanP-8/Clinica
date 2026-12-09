package vista;

import dao.CitaDAO;
import dao.MedicoDAO;
import dao.PacienteDAO;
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
    //estados permitidos por el CHECK de la tabla Citas
    private static final String[] ESTADOS = {
        "Programada", "Confirmada", "En Espera", "En Consulta", "Finalizada", "Cancelada", "No Asistió"
    };

    private final JComboBox<Opcion> cmbPacientes = new JComboBox<>();
    private final JComboBox<Opcion> cmbMedicos = new JComboBox<>();
    private final JTextField txtFecha = new JTextField(22);
    private final JTextField txtHora = new JTextField(22);
    private final JComboBox<String> cmbEstado = new JComboBox<>(ESTADOS);
    private final JTextField txtMotivo = new JTextField(22);

    private final PacienteDAO pacienteDAO = new PacienteDAO();
    private final MedicoDAO medicoDAO = new MedicoDAO();
    private final CitaDAO dao = new CitaDAO();

    public CitaPanel() {
        super("Registro de Citas");

        agregarFila("Paciente *:", cmbPacientes);
        agregarFila("Médico *:", cmbMedicos);
        agregarFila("Fecha * (AAAA-MM-DD):", txtFecha);
        agregarFila("Hora * (HH:mm):", txtHora);
        agregarFila("Estado *:", cmbEstado);
        agregarFila("Motivo * (máx. 200):", txtMotivo);
        agregarBotones("Guardar Cita", this::guardar, this::limpiar);

        txtFecha.setText(LocalDate.now().toString());

        cargarPacientes();
        cargarMedicos();
    }

    //si la fecha quedo vacia pone la actual y refresca combos de pacientes y medicos
    @Override
    protected void alMostrar() {
        if (txtFecha.getText().trim().isEmpty()) {
            txtFecha.setText(LocalDate.now().toString());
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
        String fechaTexto = txtFecha.getText().trim();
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
            fecha = LocalDate.parse(fechaTexto);
        } catch (DateTimeParseException ex) {
            advertir("Fecha inválida. Use el formato AAAA-MM-DD con una fecha real del calendario (ej. 2026-10-25).");
            return;
        }

        LocalTime hora;
        try {
            hora = LocalTime.parse(horaTexto, FORMATO_HORA);
        } catch (DateTimeParseException ex) {
            advertir("Formato de hora inválido. Ingrese la hora en formato HH:mm (ej. 10:30).");
            return;
        }

        //los 4 estados activos operativos no pueden registrarse en fecha u hora ya pasada
        String estado = (String) cmbEstado.getSelectedItem();
        if (requiereHorarioNoPasado(estado)) {
            if (fecha.isBefore(LocalDate.now())) {
                advertir("La fecha de una cita en estado Programada, Confirmada, En Espera o En Consulta no puede ser anterior a hoy.");
                return;
            }
            if (fecha.isEqual(LocalDate.now()) && hora.isBefore(LocalTime.now())) {
                advertir("La hora ingresada ya pasó. No se puede asignar una cita en estado Programada, Confirmada, En Espera o En Consulta en un horario anterior al actual.");
                return;
            }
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
        //Cancelada y No Asistio no bloquean ni validan choques de horario
        boolean activa = !"Cancelada".equals(estado) && !"No Asistió".equals(estado);

        //valida traslape tanto para el medico como para el paciente antes de insertar
        try {
            if (activa && dao.existeCita(medicoSeleccionado.id(), fecha, hora)) {
                advertir("El médico ya tiene una cita en esa fecha y hora.");
                return;
            }
            if (activa && dao.existeCitaPaciente(pacienteSeleccionado.id(), fecha, hora)) {
                advertir("El paciente ya tiene otra cita en esa fecha y hora.");
                return;
            }

            int idGenerado = dao.insertar(new Cita(fecha, hora, estado, motivo, pacienteSeleccionado.id(), medicoSeleccionado.id()));
            informar("Cita registrada correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    //estados que exigen fecha y hora igual o posterior al momento actual
    private static boolean requiereHorarioNoPasado(String estado) {
        return "Programada".equals(estado)
                || "Confirmada".equals(estado)
                || "En Espera".equals(estado)
                || "En Consulta".equals(estado);
    }

    private void limpiar() {
        txtFecha.setText(LocalDate.now().toString());
        txtHora.setText("");
        txtMotivo.setText("");
        cmbPacientes.setSelectedIndex(-1);
        cmbMedicos.setSelectedIndex(-1);
        cmbEstado.setSelectedItem("Programada");
        cmbPacientes.requestFocus();
    }
}
