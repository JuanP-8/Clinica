package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import modelo.Medico;
import modelo.Opcion;

public class MedicoDAO {

    public int insertar(Medico m) throws SQLException {
        String sql = "INSERT INTO Medicos (NombreCompleto, CedulaProfesional, IdEspecialidad) VALUES (?, ?, ?)";
        try (Connection con = Conexion.obtener()) {
            //inicia transaccion
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                //recibe record Medico, y accede a sus atributos
                ps.setString(1, m.nombreCompleto());
                ps.setString(2, m.cedulaProfesional());
                ps.setInt(3, m.idEspecialidad());

                ps.executeUpdate();
                int id;
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    //mismo metodo para obtener ids
                    id = rs.next() ? rs.getInt(1) : 0;
                }
                con.commit();
                return id;
            } catch (SQLException ex) {
                //si datos repetidos , error y rollback
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    //lista para comboBox de medicos en citas
    public List<Opcion> listar() throws SQLException {
        //consulta para obtener datos del medico y su especialidad
        //con INNER JOIN para tabla Medicos y Especialidades, """ tres comillas para textBlock para no concatenar strings 
        String sql = """
            SELECT m.IdMedico, m.NombreCompleto, e.NombreEspecialidad
            FROM Medicos m
            INNER JOIN Especialidades e ON m.IdEspecialidad = e.IdEspecialidad
            ORDER BY m.NombreCompleto
            """;
        List<Opcion> lista = new ArrayList<>();
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                //formato como muestra el nombre del doc, con su especialidad
                int id = rs.getInt("IdMedico");
                String texto = rs.getString("NombreCompleto") + " - " + rs.getString("NombreEspecialidad");
                lista.add(new Opcion(id, texto));
            }
        }
        return lista;
    }
}
