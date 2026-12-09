package vista;

import dao.DetalleAtencionDAO;
import dao.ServicioMedicoDAO;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import modelo.DetalleAtencion;
import modelo.Opcion;

public class DetalleAtencionPanel extends FormularioPanel {

    private final JComboBox<Opcion> cmbCitas = new JComboBox<>();
    private final JComboBox<Opcion> cmbServicios = new JComboBox<>();
    private final JTextField txtSubtotal = new JTextField(22);
    //guarda idServicio -> costoBase para autocompletar el subtotal al elegir servicio
    private final Map<Integer, BigDecimal> costosPorServicio = new HashMap<>();

    private final DetalleAtencionDAO dao = new DetalleAtencionDAO();
    private final ServicioMedicoDAO servicioMedicoDAO = new ServicioMedicoDAO();

    public DetalleAtencionPanel() {
        super("Registro de Detalles de Atención");

        agregarFila("Cita *:", cmbCitas);
        agregarFila("Servicio Médico *:", cmbServicios);
        agregarFila("Subtotal * (ej. 500.00):", txtSubtotal);
        agregarBotones("Guardar Detalle", this::guardar, this::limpiar);

        //al elegir un servicio sugiere su costo base en txtSubtotal (editable por el usuario)
        cmbServicios.addActionListener(e -> {
            Object seleccionado = cmbServicios.getSelectedItem();
            if (seleccionado instanceof Opcion op) {
                BigDecimal costo = costosPorServicio.get(op.id());
                if (costo != null) {
                    txtSubtotal.setText(costo.toPlainString());
                }
            }
        });

        cargarCitas();
        cargarServicios();
    }

    //recarga citas activas, servicios y limpia cualquier subtotal que haya quedado escrito
    @Override
    protected void alMostrar() {
        cargarCitas();
        cargarServicios();
        txtSubtotal.setText("");
    }

    private void cargarCitas() {
        cmbCitas.removeAllItems();
        try {
            for (Opcion op : dao.listarCitas()) {
                cmbCitas.addItem(op);
            }
            cmbCitas.setSelectedIndex(-1);
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void cargarServicios() {
        cmbServicios.removeAllItems();
        costosPorServicio.clear();
        try {
            Map<Opcion, BigDecimal> servicios = servicioMedicoDAO.listarConCosto();
            for (Map.Entry<Opcion, BigDecimal> entry : servicios.entrySet()) {
                //llena el mapa antes de addItem para que el listener no encuentre null en el indice 0
                costosPorServicio.put(entry.getKey().id(), entry.getValue());
                cmbServicios.addItem(entry.getKey());
            }
            //deja sin seleccion y vacia el subtotal sugerido por el listener al poblar
            cmbServicios.setSelectedIndex(-1);
            txtSubtotal.setText("");
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void guardar() {
        if (cmbCitas.getSelectedItem() == null) {
            advertir("Seleccione una cita. Si no hay ninguna, regístrela primero en el módulo Citas.");
            return;
        }
        if (cmbServicios.getSelectedItem() == null) {
            advertir("Seleccione un servicio. Si no hay ninguno, regístrelo primero en el módulo Servicios Médicos.");
            return;
        }

        String subtotalTexto = txtSubtotal.getText().trim();
        if (subtotalTexto.isEmpty()) {
            advertir("El subtotal es obligatorio.");
            return;
        }

        BigDecimal subtotal;
        try {
            subtotal = new BigDecimal(subtotalTexto);
        } catch (NumberFormatException ex) {
            advertir("El subtotal debe ser un valor numérico válido.");
            return;
        }

        //mismas reglas DECIMAL(10,2): positivo, hasta 2 decimales y menor a 100 millones
        if (subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            advertir("El subtotal debe ser mayor a cero.");
            return;
        }
        if (subtotal.scale() > 2) {
            advertir("El subtotal solo puede tener hasta 2 decimales.");
            return;
        }
        if (subtotal.compareTo(new BigDecimal("100000000")) >= 0) {
            advertir("El subtotal debe ser menor a 100,000,000.");
            return;
        }

        Opcion citaSeleccionada = (Opcion) cmbCitas.getSelectedItem();
        Opcion servicioSeleccionado = (Opcion) cmbServicios.getSelectedItem();

        try {
            int idGenerado = dao.insertar(new DetalleAtencion(subtotal, citaSeleccionada.id(), servicioSeleccionado.id()));
            informar("Detalle de atención registrado correctamente con ID: " + idGenerado);
            limpiar();
        } catch (SQLException ex) {
            mostrarError(ex);
        }
    }

    private void limpiar() {
        cmbCitas.setSelectedIndex(-1);
        cmbServicios.setSelectedIndex(-1);
        txtSubtotal.setText("");
        cmbCitas.requestFocus();
    }
}
