package vista;

import dao.Conexion;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

public class PrincipalFrame extends JFrame {

    private final CardLayout cardLayout = new CardLayout(); //cambia de modulo en la misma ventana sin abrir nuevas
    private final JPanel contenedorCentral = new JPanel(cardLayout);
    private final Map<String, JButton> botonesMenu = new LinkedHashMap<>(); //mantiene orden del menu y resalta el boton activo

    public PrincipalFrame() {
        setTitle("Sistema Clínico");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1080, 680);
        setMinimumSize(new Dimension(960, 620));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(FormularioPanel.COLOR_PRIMARIO);
        sidebar.setPreferredSize(new Dimension(240, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(16, 15, 20, 15));

        JPanel pnlMenu = new JPanel(new GridLayout(0, 1, 0, 8));
        pnlMenu.setBackground(FormularioPanel.COLOR_PRIMARIO);

        contenedorCentral.setBackground(FormularioPanel.COLOR_FONDO);

        //evita NullPointerException si usuario viene null antes de normalizar a minusculas
        String usuarioActual = Conexion.getUsuario();
        cargarModulosPermitidos(pnlMenu, usuarioActual == null ? "" : usuarioActual.toLowerCase());

        JPanel envoltorioMenu = new JPanel(new BorderLayout());
        envoltorioMenu.setBackground(FormularioPanel.COLOR_PRIMARIO);
        envoltorioMenu.add(pnlMenu, BorderLayout.NORTH);
        sidebar.add(envoltorioMenu, BorderLayout.CENTER);

        //distribucion fija: barra arriba, menu lateral izquierdo y panel del modulo al centro
        add(crearBarraSuperior(), BorderLayout.NORTH);
        add(sidebar, BorderLayout.WEST);
        add(contenedorCentral, BorderLayout.CENTER);
    }

    private JPanel crearBarraSuperior() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(FormularioPanel.COLOR_PRIMARIO);
        barra.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 2, 0, FormularioPanel.COLOR_ACENTO),
                BorderFactory.createEmptyBorder(12, 24, 12, 24)
        ));

        JLabel lblTitulo = new JLabel("Clínica Médica");
        lblTitulo.setFont(FormularioPanel.FUENTE_SUBTITULO);
        lblTitulo.setForeground(FormularioPanel.COLOR_FONDO);

        JPanel panelSesion = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        panelSesion.setBackground(FormularioPanel.COLOR_PRIMARIO);

        String usuario = Conexion.getUsuario();
        JLabel lblSesion = new JLabel("Sesión activa: " + usuario + " (" + obtenerNombreRol(usuario) + ")");
        lblSesion.setFont(FormularioPanel.FUENTE_CAMPO);
        lblSesion.setForeground(FormularioPanel.COLOR_BOTON_SECUNDARIO);

        JButton btnSesion = new JButton("Sesión");
        btnSesion.setFont(FormularioPanel.FUENTE_BOTON);
        btnSesion.setBackground(FormularioPanel.COLOR_BOTON_SECUNDARIO);
        btnSesion.setForeground(FormularioPanel.COLOR_PRIMARIO);
        btnSesion.setFocusPainted(false);
        btnSesion.setBorderPainted(false);
        btnSesion.setOpaque(true);
        btnSesion.setPreferredSize(new Dimension(110, 32));

        JPopupMenu menu = crearMenuSesion();
        //calcula x para alinear el menu desplegable al borde derecho del boton Sesion
        btnSesion.addActionListener(e -> {
            int x = btnSesion.getWidth() - menu.getPreferredSize().width;
            menu.show(btnSesion, x, btnSesion.getHeight() + 4);
        });

        panelSesion.add(lblSesion);
        panelSesion.add(btnSesion);

        barra.add(lblTitulo, BorderLayout.WEST);
        barra.add(panelSesion, BorderLayout.EAST);
        return barra;
    }

    //arma el menu desplegable con opciones de sesion activa
    private JPopupMenu crearMenuSesion() {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem itemInfo = new JMenuItem("Información de sesión");
        itemInfo.setFont(FormularioPanel.FUENTE_CAMPO);
        itemInfo.addActionListener(e -> mostrarInfoSesion());

        JMenuItem itemProbar = new JMenuItem("Probar conexión");
        itemProbar.setFont(FormularioPanel.FUENTE_CAMPO);
        itemProbar.addActionListener(e -> probarConexion());

        JMenuItem itemCerrar = new JMenuItem("Cerrar sesión");
        itemCerrar.setFont(FormularioPanel.FUENTE_CAMPO);
        itemCerrar.addActionListener(e -> cerrarSesion());

        JMenuItem itemSalir = new JMenuItem("Salir");
        itemSalir.setFont(FormularioPanel.FUENTE_CAMPO);
        itemSalir.addActionListener(e -> salirSistema());

        menu.add(itemInfo);
        menu.add(itemProbar);
        menu.addSeparator();
        menu.add(itemCerrar);
        menu.add(itemSalir);
        return menu;
    }

    private void mostrarInfoSesion() {
        String usuario = Conexion.getUsuario();
        String mensaje = "Usuario SQL: " + usuario
                + "\nRol: " + obtenerNombreRol(usuario)
                + "\nBase de datos: " + Conexion.getBaseDatos()
                + "\nServidor: " + Conexion.getServidor();
        JOptionPane.showMessageDialog(this, mensaje, "Información de sesión", JOptionPane.INFORMATION_MESSAGE);
    }

    private void probarConexion() {
        //isValid(5) verifica que la conexion activa siga respondiendo en maximo 5 segundos
        try (Connection test = Conexion.obtener()) {
            if (!test.isValid(5)) {
                throw new SQLException("La conexión no respondió correctamente.");
            }
            JOptionPane.showMessageDialog(
                    this,
                    "Conexión activa con " + Conexion.getBaseDatos() + " en " + Conexion.getServidor() + ".",
                    "Probar conexión",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "No se pudo conectar con el servidor:\n" + ex.getMessage(),
                    "Error de conexión",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    //limpia credenciales en memoria, cierra esta ventana y vuelve a pedir login en Swing
    private void cerrarSesion() {
        Object[] opciones = {"Cerrar sesión", "Cancelar"};
        int confirmacion = JOptionPane.showOptionDialog(
                this,
                "¿Está seguro de cerrar la sesión actual?",
                "Cerrar sesión",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opciones,
                opciones[1]);
        if (confirmacion == 0) {
            Conexion.limpiarCredenciales();
            dispose();
            SwingUtilities.invokeLater(PrincipalFrame::iniciarAplicacion);
        }
    }

    //limpia credenciales antes de terminar toda la aplicacion
    private void salirSistema() {
        Object[] opciones = {"Salir", "Cancelar"};
        int confirmacion = JOptionPane.showOptionDialog(
                this,
                "¿Está seguro de salir del sistema?",
                "Salir",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                opciones,
                opciones[1]);
        if (confirmacion == 0) {
            Conexion.limpiarCredenciales();
            dispose();
            System.exit(0);
        }
    }

    //traduce el usuario SQL al nombre legible del rol para mostrarlo en barra y dialogo
    private String obtenerNombreRol(String usr) {
        if (usr == null) {
            return "Usuario";
        }
        return switch (usr.toLowerCase()) {
            case "dbaclinica" -> "Administrador";
            case "recepcionclinica" -> "Recepción";
            case "medicoturno" -> "Médico en turno";
            default -> "Usuario";
        };
    }

    //habilita en el sidebar solo los modulos permitidos para cada rol (dba, recepcion o medico)
    private void cargarModulosPermitidos(JPanel pnlMenu, String usr) {
        boolean esDba = usr.equals("dbaclinica");
        boolean esRecepcion = usr.equals("recepcionclinica");
        boolean esMedico = usr.equals("medicoturno");

        if (esDba || esRecepcion) {
            registrarModulo(pnlMenu, "Pacientes", new PacientePanel());
        }
        if (esDba) {
            registrarModulo(pnlMenu, "Especialidades", new EspecialidadPanel());
            registrarModulo(pnlMenu, "Servicios Médicos", new ServicioMedicoPanel());
            registrarModulo(pnlMenu, "Médicos", new MedicoPanel());

        }
        if (esDba || esRecepcion) {
            registrarModulo(pnlMenu, "Citas", new CitaPanel());
        }
        if (esDba || esMedico) {
            registrarModulo(pnlMenu, "Detalles Atención", new DetalleAtencionPanel());
        }
        if (esDba || esRecepcion) {
            registrarModulo(pnlMenu, "Reportes", new ReportesPanel());
        }
        if (esDba) {
            registrarModulo(pnlMenu, "Actualizaciones", new ActualizacionesPanel(true));
        } else if (esRecepcion) {
            registrarModulo(pnlMenu, "Actualizaciones", new ActualizacionesPanel(false));
        }
        if (esDba) {
            registrarModulo(pnlMenu, "Eliminaciones", new EliminacionesPanel(true));
        } else if (esRecepcion) {
            registrarModulo(pnlMenu, "Eliminaciones", new EliminacionesPanel(false));
        }

        //si entro un usuario SQL valido sin modulos asignados, impide usar el sistema
        if (botonesMenu.isEmpty()) {
            JOptionPane.showMessageDialog(null,
                    "El usuario '" + Conexion.getUsuario() + "' no cuenta con módulos asignados en este sistema.",
                    "Acceso Restringido", JOptionPane.WARNING_MESSAGE);
            System.exit(0);
        }

        //abre automaticamente la primera pantalla disponible para el rol
        botonesMenu.keySet().stream().findFirst().ifPresent(this::mostrarModulo);
    }

    //crea el boton del menu lateral y agrega su panel al CardLayout
    private void registrarModulo(JPanel pnlMenu, String nombre, JPanel panel) {
        JButton btn = new JButton(nombre);
        btn.setFont(FormularioPanel.FUENTE_BOTON);
        btn.setForeground(FormularioPanel.COLOR_FONDO);
        btn.setBackground(FormularioPanel.COLOR_PRIMARIO);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setPreferredSize(new Dimension(210, 42));
        btn.addActionListener(e -> mostrarModulo(nombre));

        botonesMenu.put(nombre, btn);
        pnlMenu.add(btn);
        contenedorCentral.add(panel, nombre);
    }

    //cambia la vista central y resalta en color acento el boton activo
    private void mostrarModulo(String nombre) {
        cardLayout.show(contenedorCentral, nombre);
        botonesMenu.forEach((clave, boton)
                -> boton.setBackground(clave.equals(nombre) ? FormularioPanel.COLOR_ACENTO : FormularioPanel.COLOR_PRIMARIO)
        );
    }

    private static boolean autenticar() {
        return new LoginDialog().mostrar();
    }

    //pide login primero; si cancela limpia credenciales y cierra la aplicacion
    private static void iniciarAplicacion() {
        if (autenticar()) {
            new PrincipalFrame().setVisible(true);
        } else {
            Conexion.limpiarCredenciales();
            System.exit(0);
        }
    }

    //arranca la interfaz grafica dentro del hilo de eventos (EDT) de Swing
    public static void main(String[] args) {
        SwingUtilities.invokeLater(PrincipalFrame::iniciarAplicacion);
    }
}
