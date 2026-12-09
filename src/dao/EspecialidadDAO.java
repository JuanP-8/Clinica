package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import modelo.Especialidad;
import modelo.Opcion;

public class EspecialidadDAO {

    public int insertar(Especialidad e) throws SQLException {
        String sql = "INSERT INTO Especialidades (NombreEspecialidad) VALUES (?)";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            //inicia transaccion
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, e.nombreEspecialidad());
                ps.executeUpdate();
                int id;
                try (ResultSet rs = ps.getGeneratedKeys()) { //lee el Id generado 
           //mueve el cursor del resultRet, regresa true si existe registro y lo guarda , false si viene vacio y asigna 0      
                    id = rs.next() ? rs.getInt(1) : 0;
                   //condicion  ? valorSiverdadero : valorSiFalso
                }
                con.commit();
                return id;//deveuelve el id para mostrar con JOptionpanes
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                //restaura el autocommit por defecto true
                con.setAutoCommit(true);
            }
        }
    }
    //lista para comboBox de registro de medicos o actualizacionesPanel
    public List<Opcion> listar() throws SQLException {
        //consulta ordenada alfabeticamente
        String sql = "SELECT IdEspecialidad, NombreEspecialidad FROM Especialidades ORDER BY NombreEspecialidad";
        //lista para guardar cada opcion para JCombobox
        List<Opcion> lista = new ArrayList<>();
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                //avanza fila por fila mientras haya registros 
                lista.add(new Opcion(rs.getInt("IdEspecialidad"), rs.getString("NombreEspecialidad")));
            }
        }
        return lista;
    }
}
