package vista;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Vector;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import modelo.ResultadoTabla;

//plantilla base con tabla y confirmacion compartida por las pestanas de EliminacionesPanel
public abstract class EliminacionBasePanel extends JPanel {

    private static final Locale MEXICO = Locale.of("es", "MX");
    private static final Color COLOR_ELIMINAR = new Color(220, 38, 38); //rojo para boton destructivo

    //tabla de solo lectura; getColumnClass permite ordenar columnas numericas bien
    private final DefaultTableModel modeloTabla = new DefaultTableModel() {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columna) {
            for (Object fila : getDataVector()) {
                Object valor = ((Vector<?>) fila).get(columna);
                if (valor != null) {
                    return valor.getClass();
                }
            }
            return Object.class;
        }
    };

    private final JTable tabla = new JTable(modeloTabla);
    private final JScrollPane scroll = new JScrollPane(tabla);
    private final JLabel lblResumen = new JLabel(" ");

    protected EliminacionBasePanel() {
        setLayout(new BorderLayout(0, 8));
        setBackground(FormularioPanel.COLOR_FONDO);
        setBorder(BorderFactory.createEmptyBorder(15, 20, 10, 20));

        JPanel panelBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        panelBotones.setBackground(FormularioPanel.COLOR_FONDO);

        JButton btnActualizar = new JButton("Actualizar");
        estilarBoton(btnActualizar, FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO);
        btnActualizar.addActionListener(e -> alMostrar());

        JButton btnEliminar = new JButton("Eliminar seleccionado");
        estilarBoton(btnEliminar, COLOR_ELIMINAR, Color.WHITE);
        btnEliminar.addActionListener(e -> eliminarSeleccionado());

        panelBotones.add(btnActualizar);
        panelBotones.add(btnEliminar);

        configurarTabla();

        lblResumen.setFont(FormularioPanel.FUENTE_CAMPO);
        lblResumen.setForeground(FormularioPanel.COLOR_ETIQUETA);

        add(panelBotones, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(lblResumen, BorderLayout.SOUTH);
    }

    //ganchos que define o sobrescribe cada pestana segun las reglas de su tabla
    protected abstract ResultadoTabla consultar() throws SQLException;

    protected abstract int borrar(int id) throws SQLException;

    protected String mensajeSinEfecto() {
        return "No se eliminó ningún registro. Es posible que ya no exista.";
    }

    protected String mensajeRestriccion() {
        return "No se puede eliminar el registro porque tiene información relacionada.";
    }

    protected String advertenciaCascada() {
        return "";
    }

    //recarga los registros al mostrar la pestana o al pulsar Actualizar
    public void alMostrar() {
        try {
            ResultadoTabla resultado = consultar();
            modeloTabla.setDataVector(resultado.filas().toArray(new Object[0][]), resultado.columnas());
            ajustarColumnas();
            lblResumen.setText(resultado.filas().size() + " registro(s) encontrado(s)");
        } catch (SQLException ex) {
            lblResumen.setText("Error al cargar datos");
            mostrarError(ex, false);
        }
    }

    private void eliminarSeleccionado() {
        int filaVista = tabla.getSelectedRow();
        if (filaVista == -1) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro de la tabla.", "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }

        //convierte fila visual a indice real del modelo y obtiene el ID de la columna 0
        int filaModelo = tabla.convertRowIndexToModel(filaVista);
        Object valorId = modeloTabla.getValueAt(filaModelo, 0);
        int id = Integer.parseInt(valorId.toString());

        //arma el mensaje de confirmacion y agrega aviso extra si hay borrado en cascada
        String mensajeConfirmacion = "¿Está seguro de eliminar el registro con ID " + id + "?\nEsta acción no se puede deshacer.";
        String advertencia = advertenciaCascada();
        if (advertencia != null && !advertencia.isBlank()) {
            mensajeConfirmacion += "\n" + advertencia;
        }

        //deja Cancelar como opcion predeterminada para evitar eliminaciones accidentales
        Object[] opciones = {"Eliminar", "Cancelar"};
        int confirmacion = JOptionPane.showOptionDialog(
                this,
                mensajeConfirmacion,
                "Confirmar Eliminación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opciones,
                opciones[1]);

        if (confirmacion != 0) {
            return;
        }

        try {
            int filasAfectadas = borrar(id);
            //si devuelve 0 significa que no cumplio la condicion del DELETE (ej. cita no Programada)
            if (filasAfectadas == 0) {
                JOptionPane.showMessageDialog(this, mensajeSinEfecto(), "Aviso", JOptionPane.WARNING_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Registro eliminado correctamente.", "Éxito", JOptionPane.INFORMATION_MESSAGE);
            }
            alMostrar();
        } catch (SQLException ex) {
            mostrarError(ex, true);
        }
    }

    //547 indica registro hijo por FK; 229/230 diferencia permiso denegado al consultar o eliminar
    private void mostrarError(SQLException ex, boolean esEliminacion) {
        int codigo = ex.getErrorCode();
        String mensaje;
        if (codigo == 547) {
            mensaje = mensajeRestriccion();
        } else if (codigo == 229 || codigo == 230) {
            mensaje = esEliminacion
                    ? "No tiene permisos suficientes para eliminar este registro con su usuario actual."
                    : "No tiene permisos suficientes para consultar este registro con su usuario actual.";
        } else {
            mensaje = "Error de base de datos: " + ex.getMessage();
        }
        JOptionPane.showMessageDialog(this, mensaje, "Error SQL", JOptionPane.ERROR_MESSAGE);
    }

    private void configurarTabla() {
        tabla.setFont(FormularioPanel.FUENTE_CAMPO);
        tabla.setRowHeight(26);
        tabla.setFillsViewportHeight(true);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setAutoCreateRowSorter(true);
        tabla.setSelectionBackground(FormularioPanel.COLOR_ACENTO);
        tabla.setSelectionForeground(FormularioPanel.COLOR_FONDO);
        tabla.setGridColor(FormularioPanel.COLOR_BOTON_SECUNDARIO);

        tabla.getTableHeader().setFont(FormularioPanel.FUENTE_BOTON);
        tabla.getTableHeader().setBackground(FormularioPanel.COLOR_PRIMARIO);
        tabla.getTableHeader().setForeground(FormularioPanel.COLOR_FONDO);
        tabla.getTableHeader().setReorderingAllowed(false);
        scroll.setColumnHeaderView(tabla.getTableHeader());

        tabla.setDefaultRenderer(BigDecimal.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object valor) {
                setText(valor == null ? "" : String.format(MEXICO, "$%,.2f", valor));
                setHorizontalAlignment(SwingConstants.RIGHT);
            }
        });
    }

    private void ajustarColumnas() {
        int total = 0;
        for (int c = 0; c < tabla.getColumnCount(); c++) {
            TableColumn columna = tabla.getColumnModel().getColumn(c);
            Component encabezado = tabla.getTableHeader().getDefaultRenderer()
                    .getTableCellRendererComponent(tabla, columna.getHeaderValue(), false, false, -1, c);
            int ancho = encabezado.getPreferredSize().width;

            for (int f = 0; f < tabla.getRowCount(); f++) {
                Component celda = tabla.prepareRenderer(tabla.getCellRenderer(f, c), f, c);
                ancho = Math.max(ancho, celda.getPreferredSize().width);
            }

            ancho = Math.min(ancho + 16, 300);
            columna.setPreferredWidth(ancho);
            total += ancho;
        }

        int visible = scroll.getViewport().getWidth();
        boolean caben = visible == 0 || total <= visible * 1.25;
        tabla.setAutoResizeMode(caben ? JTable.AUTO_RESIZE_ALL_COLUMNS : JTable.AUTO_RESIZE_OFF);
    }

    private void estilarBoton(JButton btn, Color fondo, Color letra) {
        btn.setFont(FormularioPanel.FUENTE_BOTON);
        btn.setBackground(fondo);
        btn.setForeground(letra);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setPreferredSize(new Dimension(170, 34));
    }
}
