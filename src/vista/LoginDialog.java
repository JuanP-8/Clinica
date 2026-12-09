package vista;

import dao.Conexion;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.sql.SQLException;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class LoginDialog extends JDialog {

    //acepta host, IPv4 o IPv6 entre corchetes, con instancia (\nombre) o puerto (:puerto) opcionales
    private static final Pattern PATRON_SERVIDOR = Pattern.compile(
            "^(?:[a-zA-Z0-9](?:[a-zA-Z0-9.-]*[a-zA-Z0-9])?|\\[[0-9a-fA-F:]*:[0-9a-fA-F:]*\\])(?:\\\\[a-zA-Z0-9_$-]+|:[0-9]{1,5})?$"
    );

    //carga por defecto el ultimo servidor usado en Conexion
    private final JTextField txtServidor = new JTextField(Conexion.getServidor());
    private final JComboBox<String> cmbUsuario = new JComboBox<>(
            new String[]{"DbaClinica", "RecepcionClinica", "MedicoTurno"}
    );
    private final JPasswordField txtPass = new JPasswordField();
    private final JButton btnVer = crearBoton("Ver", FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO, 90);
    private final JButton btnCancelar = crearBoton("Cancelar", FormularioPanel.COLOR_BOTON_SECUNDARIO, FormularioPanel.COLOR_PRIMARIO, 125);
    private final JButton btnIngresar = crearBoton("Ingresar", FormularioPanel.COLOR_ACENTO, FormularioPanel.COLOR_FONDO, 135);
    private final char echoOriginal = txtPass.getEchoChar(); //guarda el caracter oculto para alternar ver/ocultar
    private boolean autenticado = false; //confirma al llamador si el login tuvo exito

    public LoginDialog() {
        setTitle("Acceso a ClinicaDb");
        setModal(true); //bloquea el inicio hasta autenticarse o cancelar
        setResizable(false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel encabezado = new JPanel(new GridLayout(0, 1, 0, 4));
        encabezado.setBackground(FormularioPanel.COLOR_PRIMARIO);
        encabezado.setBorder(BorderFactory.createEmptyBorder(24, 32, 22, 32));

        JLabel lblTitulo = new JLabel("Clínica Médica");
        lblTitulo.setFont(FormularioPanel.FUENTE_TITULO);
        lblTitulo.setForeground(FormularioPanel.COLOR_FONDO);

        JLabel lblSubtitulo = new JLabel("Inicio de sesión · ClinicaDb");
        lblSubtitulo.setFont(FormularioPanel.FUENTE_CAMPO);
        lblSubtitulo.setForeground(FormularioPanel.COLOR_BOTON_SECUNDARIO);

        encabezado.add(lblTitulo);
        encabezado.add(lblSubtitulo);

        JPanel cuerpo = new JPanel(new GridBagLayout());
        cuerpo.setBackground(FormularioPanel.COLOR_FONDO);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(24, 32, 16, 32));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        JLabel lblServidor = new JLabel("Servidor SQL");
        lblServidor.setFont(FormularioPanel.FUENTE_CAMPO);
        lblServidor.setForeground(FormularioPanel.COLOR_ETIQUETA);

        txtServidor.setFont(FormularioPanel.FUENTE_CAMPO);
        txtServidor.setPreferredSize(new Dimension(380, 38));

        JLabel lblUsuario = new JLabel("Usuario SQL");
        lblUsuario.setFont(FormularioPanel.FUENTE_CAMPO);
        lblUsuario.setForeground(FormularioPanel.COLOR_ETIQUETA);

        cmbUsuario.setEditable(true);
        cmbUsuario.setSelectedItem("DbaClinica");
        cmbUsuario.setFont(FormularioPanel.FUENTE_CAMPO);
        cmbUsuario.setBackground(FormularioPanel.COLOR_FONDO);
        cmbUsuario.setPreferredSize(new Dimension(380, 38));

        JLabel lblPass = new JLabel("Contraseña");
        lblPass.setFont(FormularioPanel.FUENTE_CAMPO);
        lblPass.setForeground(FormularioPanel.COLOR_ETIQUETA);

        txtPass.setFont(FormularioPanel.FUENTE_CAMPO);
        txtPass.setPreferredSize(new Dimension(282, 38));

        btnVer.addActionListener(e -> alternarVisibilidad());

        JPanel panelPass = new JPanel(new BorderLayout(8, 0));
        panelPass.setBackground(FormularioPanel.COLOR_FONDO);
        panelPass.setPreferredSize(new Dimension(380, 38));
        panelPass.add(txtPass, BorderLayout.CENTER);
        panelPass.add(btnVer, BorderLayout.EAST);

        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 6, 0);
        cuerpo.add(lblServidor, gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 18, 0);
        cuerpo.add(txtServidor, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 6, 0);
        cuerpo.add(lblUsuario, gbc);

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 18, 0);
        cuerpo.add(cmbUsuario, gbc);

        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 6, 0);
        cuerpo.add(lblPass, gbc);

        gbc.gridy = 5;
        gbc.insets = new Insets(0, 0, 0, 0);
        cuerpo.add(panelPass, gbc);

        btnCancelar.addActionListener(e -> dispose());
        btnIngresar.addActionListener(e -> intentarIngresar());

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        botones.setBackground(FormularioPanel.COLOR_FONDO);
        botones.setBorder(BorderFactory.createEmptyBorder(8, 22, 24, 22));
        botones.add(btnCancelar);
        botones.add(btnIngresar);

        getContentPane().setBackground(FormularioPanel.COLOR_FONDO);
        getContentPane().add(encabezado, BorderLayout.NORTH);
        getContentPane().add(cuerpo, BorderLayout.CENTER);
        getContentPane().add(botones, BorderLayout.SOUTH);
        //permite enviar el login presionando Enter
        getRootPane().setDefaultButton(btnIngresar);

        //al abrir el dialogo enfoca directo la contraseña
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                txtPass.requestFocusInWindow();
            }
        });

        pack();
        setLocationRelativeTo(null);
    }

    //muestra el dialogo modal y regresa true solo si conecto
    public boolean mostrar() {
        autenticado = false;
        setVisible(true);
        return autenticado;
    }

    //muestra u oculta los caracteres de la contraseña
    private void alternarVisibilidad() {
        boolean visible = txtPass.getEchoChar() == 0;
        txtPass.setEchoChar(visible ? echoOriginal : (char) 0);
        btnVer.setText(visible ? "Ver" : "Ocultar");
    }

    private void intentarIngresar() {
        //valida servidor y usuario antes de intentar abrir conexion en SQL Server
        String servidor = txtServidor.getText().trim();
        if (servidor.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Ingrese el servidor SQL.", "Validación", JOptionPane.WARNING_MESSAGE);
            SwingUtilities.invokeLater(() -> {
                txtServidor.requestFocusInWindow();
                txtServidor.selectAll();
            });
            return;
        }
        if (!esServidorValido(servidor)) {
            JOptionPane.showMessageDialog(
                    this,
                    "Servidor SQL inválido. Use host o IP, con instancia (\\nombre) o puerto (:puerto) opcionales.",
                    "Validación",
                    JOptionPane.WARNING_MESSAGE);
            SwingUtilities.invokeLater(() -> {
                txtServidor.requestFocusInWindow();
                txtServidor.selectAll();
            });
            return;
        }
        Object item = cmbUsuario.getEditor().getItem();
        String usuario = item == null ? "" : item.toString().trim();
        if (usuario.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Ingrese el usuario SQL.", "Validación", JOptionPane.WARNING_MESSAGE);
            SwingUtilities.invokeLater(() -> {
                cmbUsuario.getEditor().getEditorComponent().requestFocusInWindow();
                cmbUsuario.getEditor().selectAll();
            });
            return;
        }
        String password = new String(txtPass.getPassword());
        //prueba primero con datos locales; solo si conecta los guarda en Conexion
        try {
            Conexion.probarConexion(servidor, usuario, password);
            Conexion.configurarServidor(servidor);
            Conexion.configurarCredenciales(usuario, password);
            autenticado = true;
            dispose();
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this,
                    "Credenciales inválidas o servidor no disponible:\n" + ex.getMessage(),
                    "Error de Autenticación", JOptionPane.ERROR_MESSAGE);
            SwingUtilities.invokeLater(() -> {
                txtPass.requestFocusInWindow();
                txtPass.selectAll();
            });
        }
    }

    //evita puntos seguidos y valida que el puerto opcional este en el rango 1..65535
    private static boolean esServidorValido(String servidor) {
        if (servidor.contains("..") || !PATRON_SERVIDOR.matcher(servidor).matches()) {
            return false;
        }
        int inicioPuerto = servidor.lastIndexOf(':');
        int cierreCorchete = servidor.lastIndexOf(']');
        if (inicioPuerto > cierreCorchete) {
            int puerto = Integer.parseInt(servidor.substring(inicioPuerto + 1));
            return puerto >= 1 && puerto <= 65535;
        }
        return true;
    }

    private JButton crearBoton(String texto, Color fondo, Color letra, int ancho) {
        JButton btn = new JButton(texto);
        btn.setFont(FormularioPanel.FUENTE_BOTON);
        btn.setBackground(fondo);
        btn.setForeground(letra);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setPreferredSize(new Dimension(ancho, 38));
        return btn;
    }
}