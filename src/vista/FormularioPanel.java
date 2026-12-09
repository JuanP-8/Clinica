package vista;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

public abstract class FormularioPanel extends JPanel {

    public static final Color COLOR_PRIMARIO = new Color(15, 23, 42); //azul marino
    public static final Color COLOR_ACENTO = new Color(2, 132, 199); //azul acento
    public static final Color COLOR_FONDO = Color.WHITE; //fondo blanco
    public static final Color COLOR_ETIQUETA = new Color(51, 65, 85); //gris oscuro para etiquetas
    public static final Color COLOR_BOTON_SECUNDARIO = new Color(226, 232, 240); //gris claro para botones secundarios

    //fuentes compartidas en toda la aplicacion
    public static final Font FUENTE_TITULO = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font FUENTE_SUBTITULO = new Font("Segoe UI", Font.BOLD, 16);
    public static final Font FUENTE_BOTON = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FUENTE_CAMPO = new Font("Segoe UI", Font.PLAIN, 14);

    private final GridBagConstraints gbc = new GridBagConstraints();
    private int filaActual = 0; //lleva el renglon siguiente donde se agregara cada campo

    protected FormularioPanel(String titulo) {
        setBackground(COLOR_FONDO);
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(30, 40, 30, 40));

        //cada vez que CardLayout muestra este modulo llama alMostrar() para refrescar combos
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                alMostrar();
            }
        });

        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = filaActual++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(0, 8, 20, 8);

        JLabel lblTitulo = new JLabel(titulo);
        lblTitulo.setFont(FUENTE_TITULO);
        lblTitulo.setForeground(COLOR_PRIMARIO);
        add(lblTitulo, gbc);

        gbc.gridwidth = 1;
        gbc.insets = new Insets(8, 8, 8, 8);
    }

    //metodo gancho opcional que sobrescriben los paneles con combos dependientes de BD
    protected void alMostrar() {}

    //agrega una fila con etiqueta en columna 0 y campo en columna 1
    protected void agregarFila(String etiqueta, JComponent campo) {
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(FUENTE_CAMPO);
        lbl.setForeground(COLOR_ETIQUETA);

        campo.setFont(FUENTE_CAMPO);
        campo.setPreferredSize(new Dimension(260, 34));

        gbc.gridx = 0;
        gbc.gridy = filaActual;
        gbc.weightx = 0;
        add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        add(campo, gbc);

        filaActual++;
    }

    //coloca botones Limpiar y Guardar al final recibiendo metodos Runnable (this::guardar, this::limpiar)
    protected void agregarBotones(String textoGuardar, Runnable alGuardar, Runnable alLimpiar) {
        JPanel pnlBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        pnlBotones.setBackground(COLOR_FONDO);

        JButton btnLimpiar = crearBoton("Limpiar", COLOR_BOTON_SECUNDARIO, COLOR_PRIMARIO);
        JButton btnGuardar = crearBoton(textoGuardar, COLOR_ACENTO, COLOR_FONDO);

        btnLimpiar.addActionListener(e -> alLimpiar.run());
        btnGuardar.addActionListener(e -> alGuardar.run());

        pnlBotones.add(btnLimpiar);
        pnlBotones.add(btnGuardar);

        gbc.gridx = 0;
        gbc.gridy = filaActual++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(20, 8, 0, 8);
        add(pnlBotones, gbc);
    }

    private JButton crearBoton(String texto, Color fondo, Color letra) {
        JButton btn = new JButton(texto);
        btn.setFont(FUENTE_BOTON);
        btn.setBackground(fondo);
        btn.setForeground(letra);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setPreferredSize(new Dimension(160, 38));
        return btn;
    }

    protected void advertir(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Validación", JOptionPane.WARNING_MESSAGE);
    }

    protected void informar(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Éxito", JOptionPane.INFORMATION_MESSAGE);
    }

    //traduce los codigos de error de SQL Server a mensajes claros para el usuario
    protected void mostrarError(SQLException ex) {
        int codigo = ex.getErrorCode();
        String mensaje = switch (codigo) {
            case 2627, 2601 -> "Ya existe un registro con ese valor duplicado."; //UNIQUE o llave primaria repetida
            case 547 -> "El registro viola una regla de validación o integridad referencial del sistema."; //CHECK o FK
            case 229, 230 -> "No tiene permisos suficientes para realizar esta operación con su usuario actual."; //permiso denegado
            default -> "Error de base de datos: " + ex.getMessage();
        };
        JOptionPane.showMessageDialog(this, mensaje, "Error SQL", JOptionPane.ERROR_MESSAGE);
    }
}
