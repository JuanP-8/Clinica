package dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class Conexion {
    
    private static final String SERVIDOR_DEFAULT = "localhost:1433"; //servidor y puerto SQL Server por defecto
    private static final String BASE_DATOS = "ClinicaDb";   //constante fija nombre del proyecto
    private static String servidor = SERVIDOR_DEFAULT;  //variable que arranca en local , pero cambia cuando hay conexion
    private static String usuario; 
    private static String contrasena;

    public static void configurarServidor(String srv) {
        //si llega null o solo espacios , vuelve al valor por defecto
        if (srv == null || srv.trim().isEmpty()) {
            servidor = SERVIDOR_DEFAULT; 
        } else {
            //si llega un server valido , quita espacios
            servidor = srv.trim();
        }
    }

    public static void configurarCredenciales(String usr, String pass) {
        //se guardan usr y contraseña en memoria
        usuario = usr;
        contrasena = pass;
    }

    public static void limpiarCredenciales() {
        //al cerrar sesion se ponen en null
        usuario = null;
        contrasena = null;
    }

    //getters para principalFrame y loginDialog
    public static String getUsuario() {
        return usuario;
    }
    public static String getServidor() {
        return servidor;
    }
    public static String getBaseDatos() {
        return BASE_DATOS;
    }
    
    
    private static String construirUrl(String srv) {
        return "jdbc:sqlserver://" + srv
                + ";databaseName=" + BASE_DATOS
                + ";encrypt=true;trustServerCertificate=true;loginTimeout=15;"; //logintimeout por si no responde el ip 
    }

    public static void probarConexion(String srv, String usr, String pass) throws SQLException {
        String srvEfectivo = (srv == null || srv.trim().isEmpty()) ? SERVIDOR_DEFAULT : srv.trim();
        //prueba la conexion sin tocar las variables estaticas
        try (Connection test = DriverManager.getConnection(construirUrl(srvEfectivo), usr, pass)) {
            // si no responde lanza excepcion
            if (!test.isValid(5)) {
                throw new SQLException("La conexión no respondió correctamente.");
            }
        }
    }

    //abre y devuelve una connection nueva usando el srvr,usr, y contra activos
    public static Connection obtener() throws SQLException {
        return DriverManager.getConnection(construirUrl(servidor), usuario, contrasena);
    }
}