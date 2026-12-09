package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import modelo.Opcion;
import modelo.ServicioMedico;

public class ServicioMedicoDAO {

    public int insertar(ServicioMedico s) throws SQLException {
        String sql = "INSERT INTO ServiciosMedicos (Descripcion, CostoBase) VALUES (?, ?)";
        try (Connection con = Conexion.obtener()) {
            //inicia transaccion
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, s.descripcion());
                ps.setBigDecimal(2, s.costoBase());//bigDecimal para enviar precio exacto

                ps.executeUpdate();
                int id;
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    //mismo metodo de ids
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

    public List<Opcion> listar() throws SQLException {
        //llama al metodo listarConCosto, extrae el conjunto de claves del mapa , y lo convierte en arrayList
        return new ArrayList<>(listarConCosto().keySet());
    }

    public Map<Opcion, BigDecimal> listarConCosto() throws SQLException {
        //consulta serviciosMeds ordenados por descripcion
        String sql = "SELECT IdServicio, Descripcion, CostoBase FROM ServiciosMedicos ORDER BY Descripcion";
        //linkedHashmap para mantener el orden
        Map<Opcion, BigDecimal> mapa = new LinkedHashMap<>();
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                //se obtienen los datos y crea el texto
                int id = rs.getInt("IdServicio");
                BigDecimal costo = rs.getBigDecimal("CostoBase");
                String texto = rs.getString("Descripcion") + " ($" + costo + ")";
                //se guardan en el linkdedHashmap
                mapa.put(new Opcion(id, texto), costo);
            }
        }
        return mapa;
    }
}
