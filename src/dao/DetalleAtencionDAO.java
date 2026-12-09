package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import modelo.DetalleAtencion;
import modelo.Opcion;

public class DetalleAtencionDAO {

    public int insertar(DetalleAtencion d) throws SQLException {
        //consulta para verificar estado
        String sqlEstado = "SELECT Estado FROM Citas WHERE IdCita = ?";
        //insert si pasa el estado
        String sql = "INSERT INTO DetallesAtencion (Subtotal, IdCita, IdServicio) VALUES (?, ?, ?)";
        try (Connection con = Conexion.obtener()) {
            //inicia transaccion
            con.setAutoCommit(false);
            try {
                try (PreparedStatement psEstado = con.prepareStatement(sqlEstado)) {
                    psEstado.setInt(1, d.idCita());
                    try (ResultSet rsEstado = psEstado.executeQuery()) {
                        //si la cita no existe, error
                        if (!rsEstado.next()) {
                            throw new SQLException("La cita seleccionada no existe.");
                        }
                        String estado = rsEstado.getString(1);
                        //o si su estado es finalizada,cancelada o no asistio, error
                        if ("Finalizada".equals(estado) || "Cancelada".equals(estado) || "No Asistió".equals(estado)) {
                            throw new SQLException("No se pueden agregar detalles a una cita finalizada, cancelada o no asistida.");
                        }
                    }
                }
                //solo si paso el filtro , ejecuta el insert
                try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setBigDecimal(1, d.subtotal());
                    ps.setInt(2, d.idCita());
                    ps.setInt(3, d.idServicio());

                    ps.executeUpdate();
                    int id;
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        //metodo ids
                        id = rs.next() ? rs.getInt(1) : 0;
                    }
                    con.commit();
                    return id;
                }
            } catch (SQLException ex) {
                con.rollback();// si algo fallo 
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public List<Opcion> listarCitas() throws SQLException {
        //consulta de bloque """, lista citas activas con nombres pacientes
        //c.Fecha, 23) 23=estilo ISO estandar = aaaa-mm-dd ,por eso 10 caracteres
        //c.Hora, 108=estilo hora militar = hh:mm:ss 8 caracteres, se omiten los segundos, 5 caracteres
        // se usa CONVERT para q sql regresa la hora formateada para mostrar 
        String sql = """
            SELECT c.IdCita,
                   c.Estado,
                   CONVERT(VARCHAR(10), c.Fecha, 23) AS FechaStr,
                   CONVERT(VARCHAR(5), c.Hora, 108) AS HoraStr,
                   p.Apellidos,
                   p.Nombre
            FROM Citas c
            INNER JOIN Pacientes p ON c.IdPaciente = p.IdPaciente
            WHERE c.Estado <> 'Finalizada' AND c.Estado <> 'Cancelada' AND c.Estado <> 'No Asistió'
            ORDER BY c.Fecha DESC, c.Hora DESC
            """;
        //ordenados por fechas de citas mas recientes a mas antiguas
        List<Opcion> lista = new ArrayList<>();
        try (Connection con = Conexion.obtener(); PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            //recorre cita por cita y lee sus datos
            while (rs.next()) {
                int id = rs.getInt("IdCita");
                String estado = rs.getString("Estado");
                String texto = "Cita " + id + " [" + estado + "] - " + rs.getString("FechaStr") + " "
                        + rs.getString("HoraStr") + " - " + rs.getString("Apellidos") + ", " + rs.getString("Nombre");
                lista.add(new Opcion(id, texto)); //agrega los datos a la lista
            }
        }
        return lista;
    }
}
