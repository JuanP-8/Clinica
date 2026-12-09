package vista;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Vector;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import modelo.ResultadoTabla;
import pdf.ReportePDF;

public abstract class ReporteBasePanel extends JPanel {

    private static final Locale MEXICO = Locale.of("es", "MX"); //formato de pesos mexicanos en tabla

    private final JPanel panelFiltros = new JPanel(new GridBagLayout());
    private final GridBagConstraints gbc = new GridBagConstraints();
    private int totalFiltros = 0;

    private final JButton btnBuscar = new JButton("Buscar");
    private final JButton btnLimpiar = new JButton("Limpiar");
    private final JButton btnPDF = new JButton("Exportar PDF");
    private final JLabel lblResumen = new JLabel(" ");

    private ResultadoTabla ultimoResultado; //ultimo resultado valido disponible para exportar a PDF
    private SwingWorker<ResultadoTabla, Void> consultaActiva; //referencia a la consulta en curso para poder cancelarla
    private long secuenciaBusqueda = 0; //evita que una consulta lenta pise resultados mas recientes

    private final DefaultTableModel modeloTabla = new DefaultTableModel() {
        //desactiva la edicion directa de las celdas en reportes
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }

        // Necesario para que el orden por columna sea numérico y no alfabético.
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

    protected ReporteBasePanel() {
        setLayout(new BorderLayout(0, 8));
        setBackground(FormularioPanel.COLOR_FONDO);
        setBorder(BorderFactory.createEmptyBorder(15, 20, 10, 20));

        panelFiltros.setBackground(FormularioPanel.COLOR_FONDO);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 6, 4, 6);

        JPanel panelBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        panelBotones.setBackground(FormularioPanel.COLOR_FONDO);
        estilarBoton(btnLimpiar, FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO);
        estilarBoton(btnBuscar, FormularioPanel.COLOR_ACENTO, FormularioPanel.COLOR_FONDO);
        estilarBoton(btnPDF, FormularioPanel.COLOR_PRIMARIO, FormularioPanel.COLOR_FONDO);

        panelBotones.add(btnLimpiar);
        panelBotones.add(btnBuscar);
        panelBotones.add(btnPDF);

        btnBuscar.addActionListener(e -> buscar());
        btnLimpiar.addActionListener(e -> {
            limpiarFiltros();
            buscar();
        });
        btnPDF.addActionListener(e -> exportarPDF());

        JPanel norte = new JPanel(new BorderLayout());
        norte.setBackground(FormularioPanel.COLOR_FONDO);
        norte.add(panelFiltros, BorderLayout.CENTER);
        norte.add(panelBotones, BorderLayout.SOUTH);

        configurarTabla();

        lblResumen.setFont(FormularioPanel.FUENTE_CAMPO);
        lblResumen.setForeground(FormularioPanel.COLOR_ETIQUETA);

        add(norte, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(lblResumen, BorderLayout.SOUTH);
    }

    //metodos que define cada reporte especifico
    protected abstract Callable<ResultadoTabla> prepararConsulta();

    protected abstract void limpiarFiltros();

    protected String resumen(ResultadoTabla resultado) {
        return resultado.filas().size() + " registro(s) encontrado(s)";
    }

    protected String tituloReporte() {
        return "Reporte de Consultas";
    }

    //al entrar o cambiar de pestana limpia filtros silenciosamente para mostrar todos los registros al dia
    protected void alMostrar() {
        limpiarFiltros();
        buscar();
    }

    //auxiliares compartidos para acomodar filtros y validarlos en las subclases
    protected void agregarFiltro(String etiqueta, JComponent campo) {
        //acomoda los filtros en rejilla de 2 pares por renglon (etiqueta + campo)
        int fila = totalFiltros / 2;
        int columna = (totalFiltros % 2) * 2;

        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(FormularioPanel.FUENTE_CAMPO);
        lbl.setForeground(FormularioPanel.COLOR_ETIQUETA);

        campo.setFont(FormularioPanel.FUENTE_CAMPO);
        campo.setPreferredSize(new Dimension(160, 30));
        campo.setMinimumSize(new Dimension(100, 30));

        gbc.gridy = fila;
        gbc.gridx = columna;
        gbc.weightx = 0;
        panelFiltros.add(lbl, gbc);

        gbc.gridx = columna + 1;
        gbc.weightx = 1;
        panelFiltros.add(campo, gbc);

        totalFiltros++;
    }

    //si el campo esta vacio regresa null para no filtrar; si trae texto valida fecha real AAAA-MM-DD
    protected LocalDate leerFecha(SelectorFecha campo, String nombre) {
        try {
            return campo.getFecha();
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("La fecha '" + nombre
                    + "' no es válida. Use el calendario o el formato AAAA-MM-DD (ej. 2026-10-25).");
        }
    }

    //si el campo esta vacio regresa null para no filtrar; si trae texto valida fecha real AAAA-MM-DD
    protected LocalDate leerFecha(JTextField campo, String nombre) {
        String texto = campo.getText().trim();
        if (texto.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("La fecha '" + nombre
                    + "' no es válida. Use el formato AAAA-MM-DD (ej. 2026-10-25).");
        }
    }

    //impide rangos de fechas invertidos donde Desde sea mayor que Hasta
    protected void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha 'Desde' no puede ser posterior a la fecha 'Hasta'.");
        }
    }

    //convierte texto vacio o puros espacios en null para omitir ese filtro en SQL
    protected String textoONulo(JTextField campo) {
        String texto = campo.getText().trim();
        return texto.isEmpty() ? null : texto;
    }

    protected void advertir(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Validación", JOptionPane.WARNING_MESSAGE);
    }

    //ejecucion asincrona de consultas y exportacion a PDF
    protected final void buscar() {
        Callable<ResultadoTabla> consulta = prepararSeguro();
        if (consulta == null) {
            return;
        }

        //si ya habia una consulta corriendo la cancela para que no pise la nueva
        if (consultaActiva != null && !consultaActiva.isDone()) {
            consultaActiva.cancel(true);
        }
        long idConsulta = ++secuenciaBusqueda;

        //bloquea botones mientras consulta en segundo plano
        btnBuscar.setEnabled(false);
        btnLimpiar.setEnabled(false);
        btnPDF.setEnabled(false);
        lblResumen.setText("Consultando...");

        SwingWorker<ResultadoTabla, Void> worker = new SwingWorker<>() {
            //corre la consulta SQL fuera del hilo de interfaz (EDT) para no congelar la ventana
            @Override
            protected ResultadoTabla doInBackground() throws Exception {
                return consulta.call();
            }

            @Override
            protected void done() {
                //ignora el resultado si la busqueda fue cancelada o ya hay una mas reciente
                if (isCancelled() || idConsulta != secuenciaBusqueda) {
                    return;
                }
                btnBuscar.setEnabled(true);
                btnLimpiar.setEnabled(true);
                btnPDF.setEnabled(true);
                try {
                    ResultadoTabla resultado = get();
                    ultimoResultado = resultado;
                    modeloTabla.setDataVector(resultado.filas().toArray(new Object[0][]), resultado.columnas());
                    ajustarColumnas();
                    lblResumen.setText(resumen(resultado));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ex) {
                    //vacia tambien la tabla al fallar para no dejar filas viejas sin ultimoResultado
                    ultimoResultado = null;
                    modeloTabla.setRowCount(0);
                    lblResumen.setText(" ");
                    mostrarError(ex.getCause());
                }
            }
        };
        consultaActiva = worker;
        worker.execute();
    }

    private Callable<ResultadoTabla> prepararSeguro() {
        try {
            return prepararConsulta();
        } catch (IllegalArgumentException ex) {
            advertir(ex.getMessage());
            return null;
        }
    }

    private void exportarPDF() {
        if (ultimoResultado == null || ultimoResultado.filas().isEmpty()) {
            advertir("Primero realice una búsqueda con resultados para generar el PDF.");
            return;
        }

        //abre el selector en Descargas; si no existe usa la carpeta personal del usuario
        Path descargas = Paths.get(System.getProperty("user.home"), "Downloads");
        File carpetaInicial = Files.isDirectory(descargas)
                ? descargas.toFile()
                : new File(System.getProperty("user.home"));

        JFileChooser selector = new JFileChooser(carpetaInicial);
        selector.setDialogTitle("Guardar reporte PDF");
        String nombreSugerido = tituloReporte().trim().replaceAll("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_-]+", "_") + ".pdf";
        selector.setSelectedFile(new File(carpetaInicial, nombreSugerido));
        selector.setFileFilter(new FileNameExtensionFilter("Archivos PDF (*.pdf)", "pdf"));

        int opcion = selector.showSaveDialog(this);
        if (opcion != JFileChooser.APPROVE_OPTION) {
            return;
        }

        //agrega la extension .pdf si el usuario escribio solo el nombre
        File archivo = selector.getSelectedFile();
        if (!archivo.getName().toLowerCase().endsWith(".pdf")) {
            archivo = new File(archivo.getAbsolutePath() + ".pdf");
        }

        //pide confirmacion antes de sobrescribir un archivo existente, dejando Cancelar por defecto
        if (archivo.exists()) {
            Object[] opciones = {"Reemplazar", "Cancelar"};
            int confirmacion = JOptionPane.showOptionDialog(
                    this,
                    "El archivo \"" + archivo.getName() + "\" ya existe.\n¿Desea reemplazarlo?",
                    "Confirmar reemplazo",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE,
                    null,
                    opciones,
                    opciones[1]);
            if (confirmacion != 0) {
                return;
            }
        }

        try {
            ReportePDF.generar(
                    archivo.getAbsolutePath(),
                    tituloReporte(),
                    ultimoResultado,
                    resumen(ultimoResultado));

            int abrir = JOptionPane.showConfirmDialog(
                    this,
                    "El PDF se generó correctamente en:\n"
                    + archivo.getAbsolutePath()
                    + "\n\n¿Desea abrir el archivo ahora?",
                    "Reporte generado",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.INFORMATION_MESSAGE);

            if (abrir == JOptionPane.YES_OPTION && Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().open(archivo);
                } catch (Exception exAbrir) {
                    // Si el sistema no puede abrir el visor de PDF, se ignora silenciosamente.
                }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "No se pudo generar el PDF:\n" + (ex.getMessage() != null ? ex.getMessage() : ex.toString()),
                    "Error al generar PDF",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    //traduce errores SQL en la consulta; 229 y 230 indican permiso denegado
    private void mostrarError(Throwable causa) {
        String mensaje;
        if (causa instanceof SQLException sql && (sql.getErrorCode() == 229 || sql.getErrorCode() == 230)) {
            mensaje = "El usuario actual no tiene permiso para consultar este reporte.";
        } else {
            mensaje = "Error de base de datos: " + causa.getMessage();
        }
        JOptionPane.showMessageDialog(this, mensaje, "Error SQL", JOptionPane.ERROR_MESSAGE);
    }

    //configuracion visual y de formato de la JTable
    private void configurarTabla() {
        tabla.setFont(FormularioPanel.FUENTE_CAMPO);
        tabla.setRowHeight(26);
        tabla.setFillsViewportHeight(true);
        tabla.setAutoCreateRowSorter(true);
        tabla.setSelectionBackground(FormularioPanel.COLOR_ACENTO);
        tabla.setSelectionForeground(FormularioPanel.COLOR_FONDO);
        tabla.setGridColor(FormularioPanel.COLOR_BOTON_SECUNDARIO);

        tabla.getTableHeader().setFont(FormularioPanel.FUENTE_BOTON);
        tabla.getTableHeader().setBackground(FormularioPanel.COLOR_PRIMARIO);
        tabla.getTableHeader().setForeground(FormularioPanel.COLOR_FONDO);
        tabla.getTableHeader().setReorderingAllowed(false);
        scroll.setColumnHeaderView(tabla.getTableHeader());

        // Los montos (BigDecimal) se muestran como moneda y alineados a la derecha.
        tabla.setDefaultRenderer(BigDecimal.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object valor) {
                setText(valor == null ? "" : String.format(MEXICO, "$%,.2f", valor));
                setHorizontalAlignment(SwingConstants.RIGHT);
            }
        });
    }

    //calcula el ancho de cada columna segun encabezado y datos (tope de 300px)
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
        // Si el contenido pasa poco del ancho disponible, se comprimen las columnas; si pasa mucho, hay barra horizontal.
        boolean caben = visible == 0 || total <= visible * 1.25;
        tabla.setAutoResizeMode(caben ? JTable.AUTO_RESIZE_ALL_COLUMNS : JTable.AUTO_RESIZE_OFF);
    }

    private void estilarBoton(JButton btn, java.awt.Color fondo, java.awt.Color letra) {
        btn.setFont(FormularioPanel.FUENTE_BOTON);
        btn.setBackground(fondo);
        btn.setForeground(letra);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setPreferredSize(new Dimension(130, 34));
    }
}
