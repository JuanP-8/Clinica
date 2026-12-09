package vista;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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

//plantilla base con tabla y edicion compartida por las pestanas de ActualizacionesPanel
public abstract class ActualizacionBasePanel extends JPanel {

    private static final Locale MEXICO = Locale.of("es", "MX");

    //modelo de solo lectura; getColumnClass permite ordenamiento numerico correcto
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

    protected ActualizacionBasePanel() {
        setLayout(new BorderLayout(0, 8));
        setBackground(FormularioPanel.COLOR_FONDO);
        setBorder(BorderFactory.createEmptyBorder(15, 20, 10, 20));

        JPanel panelBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        panelBotones.setBackground(FormularioPanel.COLOR_FONDO);

        JButton btnRefrescar = new JButton("Refrescar");
        estilarBoton(btnRefrescar, FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO);
        btnRefrescar.addActionListener(e -> alMostrar());

        JButton btnEditar = new JButton("Editar seleccionado");
        estilarBoton(btnEditar, FormularioPanel.COLOR_ACENTO, Color.WHITE);
        btnEditar.addActionListener(e -> editarSeleccionado());

        panelBotones.add(btnRefrescar);
        panelBotones.add(btnEditar);

        configurarTabla();

        lblResumen.setFont(FormularioPanel.FUENTE_CAMPO);
        lblResumen.setForeground(FormularioPanel.COLOR_ETIQUETA);

        add(panelBotones, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(lblResumen, BorderLayout.SOUTH);
    }

    //metodos que implementa cada pestana para listar y abrir su dialogo de edicion
    protected abstract ResultadoTabla consultar() throws SQLException;

    protected abstract boolean editar(int id) throws SQLException;

    //recarga todos los registros de la pestana al mostrarla o pulsar Refrescar
    public void alMostrar() {
        try {
            ResultadoTabla resultado = consultar();
            modeloTabla.setDataVector(resultado.filas().toArray(new Object[0][]), resultado.columnas());
            ajustarColumnas();
            lblResumen.setText(resultado.filas().size() + " registro(s) encontrado(s). "
                    + "Seleccione uno y pulse \"Editar seleccionado\" (o haga doble clic).");
        } catch (SQLException ex) {
            lblResumen.setText("Error al cargar datos");
            mostrarErrorSql(this, ex);
        }
    }

    private void editarSeleccionado() {
        int filaVista = tabla.getSelectedRow();
        if (filaVista == -1) {
            JOptionPane.showMessageDialog(this, "Seleccione un registro de la tabla.", "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        //convierte indice visible al del modelo por si la tabla esta ordenada y lee ID en columna 0
        int filaModelo = tabla.convertRowIndexToModel(filaVista);
        int id = Integer.parseInt(modeloTabla.getValueAt(filaModelo, 0).toString());

        try {
            //solo vuelve a consultar si se guardaron cambios o si el registro ya no existia
            if (editar(id)) {
                alMostrar();
            }
        } catch (SQLException ex) {
            mostrarErrorSql(this, ex);
        }
    }

    //traduce codigos SQL de duplicados (2627/2601), restricciones (547) y permisos (229/230)
    public static void mostrarErrorSql(Component padre, SQLException ex) {
        String mensaje = switch (ex.getErrorCode()) {
            case 2627, 2601 -> "Ya existe otro registro con ese valor (dato duplicado).";
            case 547 -> "Los datos violan una regla de validación o de integridad referencial.";
            case 229, 230 -> "No tiene permisos suficientes para modificar este registro con su usuario actual.";
            default -> "Error de base de datos: " + ex.getMessage();
        };
        JOptionPane.showMessageDialog(padre, mensaje, "Error SQL", JOptionPane.ERROR_MESSAGE);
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

        //permite abrir la edicion directamente haciendo doble clic sobre la fila
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tabla.rowAtPoint(e.getPoint()) != -1) {
                    editarSeleccionado();
                }
            }
        });
    }

    //calcula ancho optimo por columna (tope 300px) y activa scroll horizontal si rebasa 1.25x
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
