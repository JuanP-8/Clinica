package vista;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

// Campo de fecha reutilizable: permite escribir AAAA-MM-DD o elegir desde un calendario desplegable
public class SelectorFecha extends JPanel {

    private static final int ANIO_MINIMO = 1900;
    private static final int ANIO_MAXIMO = 2100;
    private static final Color COLOR_BORDE = new Color(203, 213, 225);
    private static final Color COLOR_HOVER = new Color(224, 242, 254);
    private static final Color COLOR_DIA_SEMANA = new Color(100, 116, 139);
    private static final Font FUENTE_CALENDARIO = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font FUENTE_CALENDARIO_BOLD = new Font("Segoe UI", Font.BOLD, 13);

    private static final String[] MESES = {
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    };
    private static final String[] DIAS_SEMANA = {"Lu", "Ma", "Mi", "Ju", "Vi", "Sa", "Do"};

    private final JTextField txtFecha = new JTextField();
    private final JButton btnCalendario = new JButton(new IconoCalendario());

    public SelectorFecha() {
        this(null);
    }

    public SelectorFecha(LocalDate fechaInicial) {
        setLayout(new BorderLayout(0, 0));
        setBackground(FormularioPanel.COLOR_FONDO);
        setBorder(BorderFactory.createLineBorder(COLOR_BORDE));

        txtFecha.setFont(FormularioPanel.FUENTE_CAMPO);
        txtFecha.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 6));
        txtFecha.setBackground(FormularioPanel.COLOR_FONDO);
        txtFecha.setToolTipText("Formato AAAA-MM-DD o use el botón de calendario");

        btnCalendario.setBackground(FormularioPanel.COLOR_BOTON_SECUNDARIO);
        btnCalendario.setFocusPainted(false);
        btnCalendario.setBorderPainted(false);
        btnCalendario.setOpaque(true);
        btnCalendario.setPreferredSize(new Dimension(36, 30));
        btnCalendario.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnCalendario.setToolTipText("Abrir calendario");
        btnCalendario.addActionListener(e -> abrirCalendario());

        add(txtFecha, BorderLayout.CENTER);
        add(btnCalendario, BorderLayout.EAST);

        if (fechaInicial != null) {
            setFecha(fechaInicial);
        }
    }

    public String getTexto() {
        return txtFecha.getText().trim();
    }

    // Devuelve null si esta vacio; si tiene texto valida formato ISO estricto AAAA-MM-DD
    public LocalDate getFecha() throws DateTimeParseException {
        String texto = getTexto();
        if (texto.isEmpty()) {
            return null;
        }
        return LocalDate.parse(texto);
    }

    public void setFecha(LocalDate fecha) {
        txtFecha.setText(fecha == null ? "" : fecha.toString());
    }

    public void limpiar() {
        txtFecha.setText("");
    }

    // Uso interno/pruebas para simular escritura manual en el campo de texto
    void setTexto(String texto) {
        txtFecha.setText(texto == null ? "" : texto);
    }

    @Override
    public void setFont(Font font) {
        super.setFont(font);
        if (txtFecha != null && font != null) {
            txtFecha.setFont(font);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (txtFecha != null) {
            txtFecha.setEnabled(enabled);
        }
        if (btnCalendario != null) {
            btnCalendario.setEnabled(enabled);
        }
    }

    private void abrirCalendario() {
        LocalDate seleccionada = leerFechaSegura();
        Window padre = SwingUtilities.getWindowAncestor(this);
        CalendarioDialog dialogo = new CalendarioDialog(padre, seleccionada);
        dialogo.posicionarDebajoDe(this);
        dialogo.setVisible(true);

        if (dialogo.confirmado) {
            setFecha(dialogo.fechaElegida);
        }
        txtFecha.requestFocusInWindow();
    }

    // Intenta leer la fecha escrita; si esta vacia o invalida abre en el mes actual
    private LocalDate leerFechaSegura() {
        try {
            return getFecha();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    // Dialogo ligero sin bordes que funciona igual sobre JFrame y sobre EdicionDialog modal
    private static class CalendarioDialog extends JDialog {

        private final LocalDate hoy = LocalDate.now();
        private final LocalDate fechaInicial;
        private YearMonth mesVisible;
        private LocalDate fechaElegida;
        private boolean confirmado = false;
        private boolean actualizandoControles = false;

        private final JComboBox<String> cmbMes = new JComboBox<>(MESES);
        private final JSpinner spnAnio;
        private final JPanel pnlDias = new JPanel(new GridLayout(6, 7, 3, 3));

        CalendarioDialog(Window padre, LocalDate fechaInicial) {
            super(padre, ModalityType.APPLICATION_MODAL);
            this.fechaInicial = fechaInicial;
            LocalDate base = fechaInicial != null ? fechaInicial : hoy;
            int anioBase = Math.max(ANIO_MINIMO, Math.min(ANIO_MAXIMO, base.getYear()));
            this.mesVisible = YearMonth.of(anioBase, base.getMonth());
            this.spnAnio = new JSpinner(new SpinnerNumberModel(anioBase, ANIO_MINIMO, ANIO_MAXIMO, 1));

            setUndecorated(true);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);

            JPanel raiz = new JPanel(new BorderLayout(0, 8));
            raiz.setBackground(FormularioPanel.COLOR_FONDO);
            raiz.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(FormularioPanel.COLOR_PRIMARIO, 1),
                    BorderFactory.createEmptyBorder(10, 10, 10, 10)
            ));

            raiz.add(crearEncabezado(), BorderLayout.NORTH);
            raiz.add(crearCentro(), BorderLayout.CENTER);
            raiz.add(crearPie(), BorderLayout.SOUTH);

            // Escape cierra el calendario sin modificar el campo
            getRootPane().registerKeyboardAction(
                    e -> dispose(),
                    KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                    JComponent.WHEN_IN_FOCUSED_WINDOW
            );

            setContentPane(raiz);
            sincronizarControles();
            refrescarDias();
            pack();
        }

        private JPanel crearEncabezado() {
            JPanel barra = new JPanel(new BorderLayout(6, 0));
            barra.setBackground(FormularioPanel.COLOR_PRIMARIO);
            barra.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

            JButton btnAnterior = crearBotonNav("<", "Mes anterior");
            JButton btnSiguiente = crearBotonNav(">", "Mes siguiente");
            JButton btnCerrar = crearBotonNav("×", "Cerrar");

            btnAnterior.addActionListener(e -> cambiarMes(-1));
            btnSiguiente.addActionListener(e -> cambiarMes(1));
            btnCerrar.addActionListener(e -> dispose());

            cmbMes.setFont(FUENTE_CALENDARIO_BOLD);
            cmbMes.setBackground(FormularioPanel.COLOR_FONDO);
            cmbMes.setFocusable(false);
            cmbMes.setPrototypeDisplayValue("Septiembre");
            cmbMes.addActionListener(e -> {
                if (!actualizandoControles) {
                    mesVisible = YearMonth.of((Integer) spnAnio.getValue(), cmbMes.getSelectedIndex() + 1);
                    refrescarDias();
                }
            });

            spnAnio.setFont(FUENTE_CALENDARIO_BOLD);
            spnAnio.setEditor(new JSpinner.NumberEditor(spnAnio, "#"));
            spnAnio.setPreferredSize(new Dimension(74, 26));
            spnAnio.addChangeListener(e -> {
                if (!actualizandoControles) {
                    mesVisible = YearMonth.of((Integer) spnAnio.getValue(), cmbMes.getSelectedIndex() + 1);
                    refrescarDias();
                }
            });

            JPanel centro = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
            centro.setOpaque(false);
            centro.add(cmbMes);
            centro.add(spnAnio);

            JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            derecha.setOpaque(false);
            derecha.add(btnSiguiente);
            derecha.add(btnCerrar);

            barra.add(btnAnterior, BorderLayout.WEST);
            barra.add(centro, BorderLayout.CENTER);
            barra.add(derecha, BorderLayout.EAST);
            return barra;
        }

        private JPanel crearCentro() {
            JPanel centro = new JPanel(new BorderLayout(0, 4));
            centro.setBackground(FormularioPanel.COLOR_FONDO);

            JPanel encabezadosDias = new JPanel(new GridLayout(1, 7, 3, 0));
            encabezadosDias.setBackground(FormularioPanel.COLOR_FONDO);
            for (String dia : DIAS_SEMANA) {
                JLabel lbl = new JLabel(dia, SwingConstants.CENTER);
                lbl.setFont(FUENTE_CALENDARIO_BOLD);
                lbl.setForeground(COLOR_DIA_SEMANA);
                lbl.setPreferredSize(new Dimension(38, 22));
                encabezadosDias.add(lbl);
            }

            pnlDias.setBackground(FormularioPanel.COLOR_FONDO);
            centro.add(encabezadosDias, BorderLayout.NORTH);
            centro.add(pnlDias, BorderLayout.CENTER);
            return centro;
        }

        private JPanel crearPie() {
            JPanel pie = new JPanel(new BorderLayout());
            pie.setBackground(FormularioPanel.COLOR_FONDO);
            pie.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, COLOR_BORDE));

            JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
            botones.setBackground(FormularioPanel.COLOR_FONDO);

            JButton btnLimpiar = crearBotonPie("Limpiar", FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO);
            JButton btnHoy = crearBotonPie("Hoy", FormularioPanel.COLOR_ACENTO, FormularioPanel.COLOR_FONDO);

            btnLimpiar.addActionListener(e -> {
                fechaElegida = null;
                confirmado = true;
                dispose();
            });
            btnHoy.addActionListener(e -> {
                fechaElegida = hoy;
                confirmado = true;
                dispose();
            });

            botones.add(btnLimpiar);
            botones.add(btnHoy);
            pie.add(botones, BorderLayout.EAST);
            return pie;
        }

        private void cambiarMes(int delta) {
            YearMonth nuevo = mesVisible.plusMonths(delta);
            if (nuevo.getYear() >= ANIO_MINIMO && nuevo.getYear() <= ANIO_MAXIMO) {
                mesVisible = nuevo;
                sincronizarControles();
                refrescarDias();
            }
        }

        private void sincronizarControles() {
            actualizandoControles = true;
            cmbMes.setSelectedIndex(mesVisible.getMonthValue() - 1);
            spnAnio.setValue(mesVisible.getYear());
            actualizandoControles = false;
        }

        private void refrescarDias() {
            pnlDias.removeAll();
            int offset = mesVisible.atDay(1).getDayOfWeek().getValue() - 1; // Lunes = 0
            int diasDelMes = mesVisible.lengthOfMonth();

            for (int i = 0; i < offset; i++) {
                pnlDias.add(new JLabel(""));
            }

            for (int dia = 1; dia <= diasDelMes; dia++) {
                LocalDate fecha = mesVisible.atDay(dia);
                pnlDias.add(crearBotonDia(fecha));
            }

            int restantes = 42 - (offset + diasDelMes);
            for (int i = 0; i < restantes; i++) {
                pnlDias.add(new JLabel(""));
            }

            pnlDias.revalidate();
            pnlDias.repaint();
        }

        private JButton crearBotonDia(LocalDate fecha) {
            boolean esSeleccionada = fecha.equals(fechaInicial);
            boolean esHoy = fecha.equals(hoy);

            JButton btn = new JButton(String.valueOf(fecha.getDayOfMonth()));
            btn.setFont(esSeleccionada || esHoy ? FUENTE_CALENDARIO_BOLD : FUENTE_CALENDARIO);
            btn.setFocusPainted(false);
            btn.setOpaque(true);
            btn.setMargin(new Insets(2, 2, 2, 2));
            btn.setPreferredSize(new Dimension(38, 30));
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            Color fondoBase = esSeleccionada ? FormularioPanel.COLOR_ACENTO : FormularioPanel.COLOR_FONDO;
            Color letraBase = esSeleccionada ? FormularioPanel.COLOR_FONDO : FormularioPanel.COLOR_PRIMARIO;
            btn.setBackground(fondoBase);
            btn.setForeground(letraBase);

            if (esHoy && !esSeleccionada) {
                btn.setBorder(BorderFactory.createLineBorder(FormularioPanel.COLOR_ACENTO, 1));
            } else {
                btn.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
            }

            if (!esSeleccionada) {
                btn.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        btn.setBackground(COLOR_HOVER);
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        btn.setBackground(fondoBase);
                    }
                });
            }

            btn.addActionListener(e -> {
                fechaElegida = fecha;
                confirmado = true;
                dispose();
            });
            return btn;
        }

        private JButton crearBotonNav(String texto, String tooltip) {
            JButton btn = new JButton(texto);
            btn.setFont(FUENTE_CALENDARIO_BOLD);
            btn.setForeground(FormularioPanel.COLOR_FONDO);
            btn.setBackground(FormularioPanel.COLOR_PRIMARIO);
            btn.setFocusPainted(false);
            btn.setBorderPainted(false);
            btn.setOpaque(true);
            btn.setMargin(new Insets(2, 7, 2, 7));
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.setToolTipText(tooltip);
            return btn;
        }

        private JButton crearBotonPie(String texto, Color fondo, Color letra) {
            JButton btn = new JButton(texto);
            btn.setFont(FUENTE_CALENDARIO_BOLD);
            btn.setBackground(fondo);
            btn.setForeground(letra);
            btn.setFocusPainted(false);
            btn.setBorderPainted(false);
            btn.setOpaque(true);
            btn.setMargin(new Insets(2, 10, 2, 10));
            btn.setPreferredSize(new Dimension(92, 30));
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return btn;
        }

        // Ubica el calendario justo debajo del campo, ajustando si se sale de la pantalla
        void posicionarDebajoDe(Component ancla) {
            Point ubicacion = ancla.getLocationOnScreen();
            Rectangle pantalla = ancla.getGraphicsConfiguration().getBounds();

            int x = ubicacion.x;
            int y = ubicacion.y + ancla.getHeight() + 2;

            if (x + getWidth() > pantalla.x + pantalla.width) {
                x = Math.max(pantalla.x, pantalla.x + pantalla.width - getWidth() - 8);
            }
            if (y + getHeight() > pantalla.y + pantalla.height) {
                y = Math.max(pantalla.y, ubicacion.y - getHeight() - 2);
            }
            setLocation(x, y);
        }
    }

    // Icono vectorial minimalista de calendario (evita emojis que fallan en fuentes de Windows)
    private static class IconoCalendario implements Icon {

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c.isEnabled() ? FormularioPanel.COLOR_PRIMARIO : COLOR_DIA_SEMANA);

            // Marco del calendario
            g2.drawRoundRect(x + 1, y + 3, 13, 12, 3, 3);
            // Franja superior y argollas
            g2.fillRect(x + 1, y + 3, 14, 4);
            g2.fillRect(x + 4, y + 1, 2, 3);
            g2.fillRect(x + 10, y + 1, 2, 3);
            // Puntos de dias
            g2.fillRect(x + 4, y + 9, 2, 2);
            g2.fillRect(x + 7, y + 9, 2, 2);
            g2.fillRect(x + 10, y + 9, 2, 2);
            g2.fillRect(x + 4, y + 12, 2, 2);
            g2.fillRect(x + 7, y + 12, 2, 2);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }
}
