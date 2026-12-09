package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import modelo.Cita;

public class CitaDAO {

    public int insertar(Cita c) throws SQLException {

        // CAST AS TIME , convierte el string q recibe de la hora al dato TIME de sql
        String sql = "INSERT INTO Citas (Fecha, Hora, Estado, Motivo, IdPaciente, IdMedico) VALUES (?, CAST(? AS TIME), ?, ?, ?, ?)";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setDate(1, Date.valueOf(c.fecha()));//Date.valueOf, convierte localDate al java.sql.date
                ps.setString(2, c.hora().toString()); //convierte el localtime a string 
                ps.setString(3, c.estado());
                ps.setString(4, c.motivo());
                ps.setInt(5, c.idPaciente());
                ps.setInt(6, c.idMedico());

                ps.executeUpdate();
                int id;
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    //mismo metodo para ids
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

    // consulta booleana para verificar si un doctor tiene una cita misma hora y dia, true ocupado, false libre
    public boolean existeCita(int idMedico, LocalDate fecha, LocalTime hora) throws SQLException {
        String sql = "SELECT 1 FROM Citas WHERE IdMedico = ? AND Fecha = ? AND Hora = CAST(? AS TIME) AND Estado <> 'Cancelada' AND Estado <> 'No Asistió'";
        return existeHorario(sql, idMedico, fecha, hora);
    }

    //consulta booleana para verificar si un paciente tiene una cita misma hora y dia, true ocupado , false libre
    public boolean existeCitaPaciente(int idPaciente, LocalDate fecha, LocalTime hora) throws SQLException {
        String sql = "SELECT 1 FROM Citas WHERE IdPaciente = ? AND Fecha = ? AND Hora = CAST(? AS TIME) AND Estado <> 'Cancelada' AND Estado <> 'No Asistió'";
        return existeHorario(sql, idPaciente, fecha, hora);
    }

    //auxiliar para consultas existeCita
    private boolean existeHorario(String sql, int id, LocalDate fecha, LocalTime hora) throws SQLException {
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.setDate(2, Date.valueOf(fecha));
            ps.setString(3, hora.toString());

            try (ResultSet rs = ps.executeQuery()) {
                //si viene con 1 el horario esta ocupado ,si regresa vacio esta libre
                return rs.next();
            }
        }
    }
}
