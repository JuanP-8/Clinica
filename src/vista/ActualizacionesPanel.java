package vista;

import dao.ActualizacionDAO;
import dao.EspecialidadDAO;
import dao.MedicoDAO;
import dao.PacienteDAO;
import dao.ServicioMedicoDAO;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import modelo.Cita;
import modelo.DetalleAtencion;
import modelo.Especialidad;
import modelo.Medico;
import modelo.Opcion;
import modelo.Paciente;
import modelo.ResultadoTabla;
import modelo.ServicioMedico;

public class ActualizacionesPanel extends JPanel {

    //misma hora estricta y tope monetario que en los paneles de registro
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final BigDecimal LIMITE_MONTO = new BigDecimal("100000000");

    private final JTabbedPane pestanas = new JTabbedPane();
    private final ActualizacionDAO dao = new ActualizacionDAO();
    private final PacienteDAO pacienteDAO = new PacienteDAO();
    private final MedicoDAO medicoDAO = new MedicoDAO();
    private final EspecialidadDAO especialidadDAO = new EspecialidadDAO();
    private final ServicioMedicoDAO servicioDAO = new ServicioMedicoDAO();

    public ActualizacionesPanel(boolean esAdministrador) {
        setLayout(new BorderLayout());
        setBackground(FormularioPanel.COLOR_FONDO);

        JLabel titulo = new JLabel("Actualización de Registros");
        titulo.setFont(FormularioPanel.FUENTE_TITULO);
        titulo.setForeground(FormularioPanel.COLOR_PRIMARIO);
        titulo.setBorder(BorderFactory.createEmptyBorder(20, 25, 5, 25));
        add(titulo, BorderLayout.NORTH);

        pestanas.setFont(FormularioPanel.FUENTE_BOTON);

        pestanas.addTab("Pacientes", new ActualizacionBasePanel() {
            @Override
            protected ResultadoTabla consultar() throws SQLException {
                return dao.listarPacientes();
            }

            @Override
            protected boolean editar(int id) throws SQLException {
                return editarPaciente(id);
            }
        });

        pestanas.addTab("Citas", new ActualizacionBasePanel() {
            @Override
            protected ResultadoTabla consultar() throws SQLException {
                return dao.listarCitas();
            }

            @Override
            protected boolean editar(int id) throws SQLException {
                return editarCita(id);
            }
        });

        //recepcion solo puede editar Pacientes y Citas; las 4 pestanas restantes son exclusivas del DBA
        if (esAdministrador) {
            pestanas.addTab("Detalles de Atención", new ActualizacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarDetalles();
                }

                @Override
                protected boolean editar(int id) throws SQLException {
                    return editarDetalle(id);
                }
            });

            pestanas.addTab("Médicos", new ActualizacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarMedicos();
                }

                @Override
                protected boolean editar(int id) throws SQLException {
                    return editarMedico(id);
                }
            });

            pestanas.addTab("Especialidades", new ActualizacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarEspecialidades();
                }

                @Override
                protected boolean editar(int id) throws SQLException {
                    return editarEspecialidad(id);
                }
            });

            pestanas.addTab("Servicios Médicos", new ActualizacionBasePanel() {
                @Override
                protected ResultadoTabla consultar() throws SQLException {
                    return dao.listarServicios();
                }

                @Override
                protected boolean editar(int id) throws SQLException {
                    return editarServicio(id);
                }
            });
        }

        add(pestanas, BorderLayout.CENTER);

        //cada vez que entra al modulo o cambia de pestana recarga la tabla visible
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
        if (actual instanceof ActualizacionBasePanel panel) {
            panel.alMostrar();
        }
    }

    //abre dialogo para editar paciente y aplica las mismas validaciones que PacientePanel
    private boolean editarPaciente(int id) throws SQLException {
        //si vuelve null es porque otro usuario borro el registro antes de abrirlo
        Paciente actual = dao.obtenerPaciente(id);
        if (actual == null) {
            return registroInexistente();
        }

        EdicionDialog d = new EdicionDialog(this, "Editar paciente (ID " + id + ")");
        JTextField txtNombre = new JTextField(actual.nombre());
        JTextField txtApellidos = new JTextField(actual.apellidos());
        SelectorFecha selFecha = new SelectorFecha(actual.fechaNacimiento());
        JTextField txtTelefono = new JTextField(actual.telefono());
        JTextField txtEmail = new JTextField(actual.email() == null ? "" : actual.email());

        d.agregarFila("Nombre * (máx. 50):", txtNombre);
        d.agregarFila("Apellidos * (máx. 50):", txtApellidos);
        d.agregarFila("Fecha Nacimiento *:", selFecha);
        d.agregarFila("Teléfono * (máx. 15):", txtTelefono);
        d.agregarFila("Email (opcional, máx. 100):", txtEmail);

        return d.mostrar(() -> {
            String nombre = txtNombre.getText().trim();
            String apellidos = txtApellidos.getText().trim();
            String fechaTexto = selFecha.getTexto();
            String telefono = txtTelefono.getText().trim();
            String email = txtEmail.getText().trim();

            if (nombre.isEmpty() || apellidos.isEmpty() || fechaTexto.isEmpty() || telefono.isEmpty()) {
                d.advertir("Nombre, Apellidos, Fecha de Nacimiento y Teléfono son obligatorios.");
                return false;
            }
            if (nombre.length() > 50 || apellidos.length() > 50 || telefono.length() > 15 || email.length() > 100) {
                d.advertir("Uno o más campos exceden la longitud máxima permitida.");
                return false;
            }
            if (!telefono.matches("[0-9-]+")) {
                d.advertir("El teléfono solo puede contener dígitos y guiones.");
                return false;
            }

            LocalDate fechaNac;
            try {
                fechaNac = selFecha.getFecha();
            } catch (DateTimeParseException ex) {
                d.advertir("Fecha inválida. Use el calendario o el formato AAAA-MM-DD (ej. 1995-12-31).");
                return false;
            }
            if (fechaNac.isAfter(LocalDate.now()) || fechaNac.isBefore(LocalDate.of(1900, 1, 1))) {
                d.advertir("La fecha de nacimiento no puede ser futura ni anterior al año 1900.");
                return false;
            }

            try {
                int filas = dao.actualizarPaciente(id, new Paciente(nombre, apellidos, fechaNac, telefono, email));
                return resultado(d, filas, "El paciente ya no existe; no se actualizó nada.");
            } catch (SQLException ex) {
                ActualizacionBasePanel.mostrarErrorSql(d, ex);
                return false;
            }
        });
    }

    //bloquea citas Finalizada y valida horario y traslapes antes de actualizar
    private boolean editarCita(int id) throws SQLException {
        Cita actual = dao.obtenerCita(id);
        if (actual == null) {
            return registroInexistente();
        }
        //las citas en estado Finalizada ya no pueden modificarse
        if (Cita.ESTADO_FINALIZADA.equals(actual.estado())) {
            JOptionPane.showMessageDialog(this, "Las citas en estado Finalizada no se pueden modificar.",
                    "Aviso", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        List<Opcion> pacientes = pacienteDAO.listar();
        List<Opcion> medicos = medicoDAO.listar();

        EdicionDialog d = new EdicionDialog(this, "Editar cita (ID " + id + ")");
        JComboBox<Opcion> cmbPaciente = new JComboBox<>(pacientes.toArray(new Opcion[0]));
        JComboBox<Opcion> cmbMedico = new JComboBox<>(medicos.toArray(new Opcion[0]));
        SelectorFecha selFecha = new SelectorFecha(actual.fecha());
        JTextField txtHora = new JTextField(actual.hora().format(FORMATO_HORA));
        // Evita ofrecer Finalizada si la cita actual esta Cancelada o No Asistio
        JComboBox<String> cmbEstado = new JComboBox<>(Cita.estadosPermitidosDesde(actual.estado()));
        JTextField txtMotivo = new JTextField(actual.motivo());

        //posiciona los combos con los valores actuales de la cita
        seleccionar(cmbPaciente, actual.idPaciente());
        seleccionar(cmbMedico, actual.idMedico());
        cmbEstado.setSelectedItem(actual.estado());

        d.agregarFila("Paciente *:", cmbPaciente);
        d.agregarFila("Médico *:", cmbMedico);
        d.agregarFila("Fecha *:", selFecha);
        d.agregarFila("Hora * (HH:mm):", txtHora);
        d.agregarFila("Estado *:", cmbEstado);
        d.agregarFila("Motivo * (máx. 200):", txtMotivo);

        return d.mostrar(() -> {
            String fechaTexto = selFecha.getTexto();
            String horaTexto = txtHora.getText().trim();
            String motivo = txtMotivo.getText().trim();

            if (fechaTexto.isEmpty() || horaTexto.isEmpty() || motivo.isEmpty()) {
                d.advertir("Fecha, Hora y Motivo son obligatorios.");
                return false;
            }
            if (motivo.length() > 200) {
                d.advertir("El motivo excede la longitud máxima permitida (200 caracteres).");
                return false;
            }

            LocalDate fecha;
            try {
                fecha = selFecha.getFecha();
            } catch (DateTimeParseException ex) {
                d.advertir("Fecha inválida. Use el calendario o el formato AAAA-MM-DD (ej. 2026-12-01).");
                return false;
            }

            LocalTime hora;
            try {
                hora = LocalTime.parse(horaTexto, FORMATO_HORA);
            } catch (DateTimeParseException ex) {
                d.advertir("Formato de hora inválido. Ingrese la hora en formato HH:mm (ej. 10:30).");
                return false;
            }

            if (cmbPaciente.getSelectedItem() == null || cmbMedico.getSelectedItem() == null) {
                d.advertir("Seleccione un paciente y un médico.");
                return false;
            }

            String estado = (String) cmbEstado.getSelectedItem();

            // Si intenta marcar como Finalizada: valida estado de origen, fecha no futura y pide confirmacion
            if (Cita.ESTADO_FINALIZADA.equals(estado)) {
                if (!Cita.esEstadoActivo(actual.estado())) {
                    d.advertir("No se puede marcar como Finalizada una cita Cancelada o en estado No Asistió.");
                    return false;
                }
                if (!Cita.puedeFinalizarse(actual.estado(), fecha, LocalDate.now())) {
                    d.advertir("No se puede marcar como Finalizada una cita con fecha futura.");
                    return false;
                }
                int opcion = JOptionPane.showConfirmDialog(
                        d,
                        "Al marcar la cita como Finalizada ya no podrá modificarse ni agregarle detalles de atención.\n¿Desea continuar?",
                        "Confirmar finalización",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE);
                if (opcion != JOptionPane.YES_OPTION) {
                    return false;
                }
            }

            // La regla "no en el pasado" solo se exige si el usuario cambió fecha, hora o estado;
            // así se puede corregir, por ejemplo, el motivo de una cita que ya venció.
            boolean cambioAgenda = !fecha.equals(actual.fecha()) || !hora.equals(actual.hora())
                    || !estado.equals(actual.estado());
            if (cambioAgenda && Cita.esEstadoActivo(estado)) {
                if (fecha.isBefore(LocalDate.now())) {
                    d.advertir("La fecha de una cita en estado Programada, Confirmada, En Espera o En Consulta no puede ser anterior a hoy.");
                    return false;
                }
                if (fecha.isEqual(LocalDate.now()) && hora.isBefore(LocalTime.now())) {
                    d.advertir("La hora ingresada ya pasó. No se puede asignar una cita en estado Programada, Confirmada, En Espera o En Consulta en un horario anterior al actual.");
                    return false;
                }
            }

            Opcion paciente = (Opcion) cmbPaciente.getSelectedItem();
            Opcion medico = (Opcion) cmbMedico.getSelectedItem();

            //verifica conflictos de horario de medico y paciente excluyendo esta cita cuando esta activa
            try {
                boolean activa = Cita.ocupaHorario(estado);
                if (activa && dao.existeConflictoDeHorario(id, medico.id(), fecha, hora)) {
                    d.advertir("El médico ya tiene otra cita en esa fecha y hora.");
                    return false;
                }
                if (activa && dao.existeConflictoPaciente(id, paciente.id(), fecha, hora)) {
                    d.advertir("El paciente ya tiene otra cita en esa fecha y hora.");
                    return false;
                }
                int filas = dao.actualizarCita(id, new Cita(fecha, hora, estado, motivo, paciente.id(), medico.id()));
                return resultado(d, filas,
                        "No se actualizó la cita. Es posible que ya no exista o que haya sido marcada como Finalizada.");
            } catch (SQLException ex) {
                ActualizacionBasePanel.mostrarErrorSql(d, ex);
                return false;
            }
        });
    }

    //edita servicio o subtotal mientras la cita padre no este Finalizada
    private boolean editarDetalle(int id) throws SQLException {
        DetalleAtencion actual = dao.obtenerDetalle(id);
        if (actual == null) {
            return registroInexistente();
        }
        //bloquea cambios si la cita asociada ya se finalizo
        if ("Finalizada".equals(dao.estadoDeCita(actual.idCita()))) {
            JOptionPane.showMessageDialog(this,
                    "Los detalles de una cita Finalizada no se pueden modificar.",
                    "Aviso", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        Map<Opcion, BigDecimal> servicios = servicioDAO.listarConCosto();
        Map<Integer, BigDecimal> costos = new HashMap<>();
        servicios.forEach((op, costo) -> costos.put(op.id(), costo));

        EdicionDialog d = new EdicionDialog(this, "Editar detalle de atención (ID " + id + ")");
        //la cita del detalle se muestra solo de lectura y no se puede reasignar
        JTextField txtCita = new JTextField("Cita " + actual.idCita());
        txtCita.setEditable(false);
        JComboBox<Opcion> cmbServicio = new JComboBox<>(servicios.keySet().toArray(new Opcion[0]));
        JTextField txtSubtotal = new JTextField(actual.subtotal().toPlainString());
        seleccionar(cmbServicio, actual.idServicio());

        // Al cambiar de servicio se sugiere su costo base (el usuario puede modificarlo).
        cmbServicio.addActionListener(e -> {
            if (cmbServicio.getSelectedItem() instanceof Opcion op && costos.get(op.id()) != null) {
                txtSubtotal.setText(costos.get(op.id()).toPlainString());
            }
        });

        d.agregarFila("Cita (no editable):", txtCita);
        d.agregarFila("Servicio Médico *:", cmbServicio);
        d.agregarFila("Subtotal * (ej. 500.00):", txtSubtotal);

        return d.mostrar(() -> {
            if (cmbServicio.getSelectedItem() == null) {
                d.advertir("Seleccione un servicio médico.");
                return false;
            }
            BigDecimal subtotal = leerMonto(d, txtSubtotal.getText().trim(), "subtotal");
            if (subtotal == null) {
                return false;
            }
            Opcion servicio = (Opcion) cmbServicio.getSelectedItem();

            try {
                int filas = dao.actualizarDetalle(id, new DetalleAtencion(subtotal, actual.idCita(), servicio.id()));
                return resultado(d, filas,
                        "No se actualizó el detalle. Es posible que ya no exista o que su cita esté Finalizada.");
            } catch (SQLException ex) {
                ActualizacionBasePanel.mostrarErrorSql(d, ex);
                return false;
            }
        });
    }

    //carga medico y especialidades para editar nombre, cedula o especialidad
    private boolean editarMedico(int id) throws SQLException {
        Medico actual = dao.obtenerMedico(id);
        if (actual == null) {
            return registroInexistente();
        }

        List<Opcion> especialidades = especialidadDAO.listar();

        EdicionDialog d = new EdicionDialog(this, "Editar médico (ID " + id + ")");
        JTextField txtNombre = new JTextField(actual.nombreCompleto());
        JTextField txtCedula = new JTextField(actual.cedulaProfesional());
        JComboBox<Opcion> cmbEspecialidad = new JComboBox<>(especialidades.toArray(new Opcion[0]));
        seleccionar(cmbEspecialidad, actual.idEspecialidad());

        d.agregarFila("Nombre Completo * (máx. 100):", txtNombre);
        d.agregarFila("Cédula Profesional * (máx. 20):", txtCedula);
        d.agregarFila("Especialidad *:", cmbEspecialidad);

        return d.mostrar(() -> {
            String nombre = txtNombre.getText().trim();
            String cedula = txtCedula.getText().trim();

            if (nombre.isEmpty() || cedula.isEmpty()) {
                d.advertir("Nombre completo y Cédula profesional son obligatorios.");
                return false;
            }
            if (nombre.length() > 100 || cedula.length() > 20) {
                d.advertir("Uno o más campos exceden la longitud máxima permitida.");
                return false;
            }
            if (!cedula.matches("[a-zA-Z0-9]+")) {
                d.advertir("La cédula profesional solo puede contener letras y números.");
                return false;
            }
            if (cmbEspecialidad.getSelectedItem() == null) {
                d.advertir("Seleccione una especialidad.");
                return false;
            }
            Opcion especialidad = (Opcion) cmbEspecialidad.getSelectedItem();

            try {
                int filas = dao.actualizarMedico(id, new Medico(nombre, cedula, especialidad.id()));
                return resultado(d, filas, "El médico ya no existe; no se actualizó nada.");
            } catch (SQLException ex) {
                ActualizacionBasePanel.mostrarErrorSql(d, ex);
                return false;
            }
        });
    }

    //edita el nombre de la especialidad validando que no quede vacio ni pase de 100 caracteres
    private boolean editarEspecialidad(int id) throws SQLException {
        Especialidad actual = dao.obtenerEspecialidad(id);
        if (actual == null) {
            return registroInexistente();
        }

        EdicionDialog d = new EdicionDialog(this, "Editar especialidad (ID " + id + ")");
        JTextField txtNombre = new JTextField(actual.nombreEspecialidad());
        d.agregarFila("Nombre Especialidad * (máx. 100):", txtNombre);

        return d.mostrar(() -> {
            String nombre = txtNombre.getText().trim();
            if (nombre.isEmpty()) {
                d.advertir("El nombre de la especialidad es obligatorio.");
                return false;
            }
            if (nombre.length() > 100) {
                d.advertir("El nombre de la especialidad excede la longitud máxima permitida (100 caracteres).");
                return false;
            }
            try {
                int filas = dao.actualizarEspecialidad(id, new Especialidad(nombre));
                return resultado(d, filas, "La especialidad ya no existe; no se actualizó nada.");
            } catch (SQLException ex) {
                ActualizacionBasePanel.mostrarErrorSql(d, ex);
                return false;
            }
        });
    }

    //edita descripcion y costo base del servicio validado con BigDecimal
    private boolean editarServicio(int id) throws SQLException {
        ServicioMedico actual = dao.obtenerServicio(id);
        if (actual == null) {
            return registroInexistente();
        }

        EdicionDialog d = new EdicionDialog(this, "Editar servicio médico (ID " + id + ")");
        JTextField txtDescripcion = new JTextField(actual.descripcion());
        JTextField txtCosto = new JTextField(actual.costoBase().toPlainString());
        d.agregarFila("Descripción * (máx. 100):", txtDescripcion);
        d.agregarFila("Costo Base * (ej. 500.00):", txtCosto);

        return d.mostrar(() -> {
            String descripcion = txtDescripcion.getText().trim();
            if (descripcion.isEmpty() || txtCosto.getText().trim().isEmpty()) {
                d.advertir("Descripción y Costo Base son obligatorios.");
                return false;
            }
            if (descripcion.length() > 100) {
                d.advertir("La descripción excede la longitud máxima permitida (100 caracteres).");
                return false;
            }
            BigDecimal costo = leerMonto(d, txtCosto.getText().trim(), "costo base");
            if (costo == null) {
                return false;
            }
            try {
                int filas = dao.actualizarServicio(id, new ServicioMedico(descripcion, costo));
                return resultado(d, filas, "El servicio ya no existe; no se actualizó nada.");
            } catch (SQLException ex) {
                ActualizacionBasePanel.mostrarErrorSql(d, ex);
                return false;
            }
        });
    }

    //auxiliares compartidos para montos, mensajes y seleccion por id
    private BigDecimal leerMonto(EdicionDialog d, String texto, String nombreCampo) {
        if (texto.isEmpty()) {
            d.advertir("El " + nombreCampo + " es obligatorio.");
            return null;
        }
        BigDecimal monto;
        try {
            monto = new BigDecimal(texto);
        } catch (NumberFormatException ex) {
            d.advertir("El " + nombreCampo + " debe ser un valor numérico válido.");
            return null;
        }
        if (monto.compareTo(BigDecimal.ZERO) <= 0) {
            d.advertir("El " + nombreCampo + " debe ser mayor a cero.");
            return null;
        }
        if (monto.scale() > 2) {
            d.advertir("El " + nombreCampo + " solo puede tener hasta 2 decimales.");
            return null;
        }
        if (monto.compareTo(LIMITE_MONTO) >= 0) {
            d.advertir("El " + nombreCampo + " debe ser menor a 100,000,000.");
            return null;
        }
        return monto;
    }

    private boolean resultado(EdicionDialog d, int filasAfectadas, String mensajeSinEfecto) {
        if (filasAfectadas == 0) {
            d.advertir(mensajeSinEfecto);
            return false;
        }
        d.informar("Registro actualizado correctamente.");
        return true;
    }

    private boolean registroInexistente() {
        JOptionPane.showMessageDialog(this, "El registro ya no existe. Se actualizará la lista.",
                "Aviso", JOptionPane.WARNING_MESSAGE);
        return true; // true => la pestaña vuelve a consultar y quita la fila obsoleta
    }

    //busca por id en el combo para seleccionar el elemento actual
    private void seleccionar(JComboBox<Opcion> combo, int id) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).id() == id) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        combo.setSelectedIndex(-1);
    }
}
