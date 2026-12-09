package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import modelo.Opcion;
import modelo.Paciente;

public class PacienteDAO {

    public int insertar(Paciente p) throws SQLException {
        String sql = "INSERT INTO Pacientes (Nombre, Apellidos, FechaNacimiento, Telefono, Email) VALUES (?, ?, ?, ?, ?)";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                //se usa el metodo accesor de cada atributo del record, como un getter
                ps.setString(1, p.nombre());
                ps.setString(2, p.apellidos());
                ps.setDate(3, Date.valueOf(p.fechaNacimiento()));//convierte la fechaNac al tipo .sql.Date
                ps.setString(4, p.telefono());
                //si se dejo email vacio o espacios, se envia un NULL real a sql, para no guardar cads vacias
                ps.setString(5, p.email() == null || p.email().isBlank() ? null : p.email());

                ps.executeUpdate();
                int id;
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    //mismo metodo para devolver ids buscando en el resultset y comparando
                    id = rs.next() ? rs.getInt(1) : 0;
                }
                con.commit();
                return id;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    //listar pacientes para combo registro de cita mostrar paciente con datos
    public List<Opcion> listar() throws SQLException {
        //consulta ordena por apellidos
        String sql = "SELECT IdPaciente, Nombre, Apellidos FROM Pacientes ORDER BY Apellidos, Nombre";
        List<Opcion> lista = new ArrayList<>();
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                //construye la etiqueta del combo con formato
                int id = rs.getInt("IdPaciente");
                String texto = rs.getString("Apellidos") + ", " + rs.getString("Nombre") + " (ID " + id + ")";
                lista.add(new Opcion(id, texto));
            }
        }
        return lista;
    }
}
