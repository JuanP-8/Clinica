package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import modelo.ResultadoTabla;

public class EliminacionDAO {

    //consultar pacientes
    public ResultadoTabla listarPacientes() throws SQLException {
        //igual as [] para identificar nombre encabezado, 23=formato fecha=aaaa-mm-dd=10 varchar
        String sql = """
            SELECT IdPaciente AS [ID],
                   Nombre AS [Nombre],
                   Apellidos AS [Apellidos],
                   CONVERT(VARCHAR(10), FechaNacimiento, 23) AS [Fecha Nacimiento],
                   Telefono AS [Teléfono],
                   ISNULL(Email, '') AS [Email]
            FROM Pacientes
            ORDER BY IdPaciente
            """; //ordenado por id
        return consultar(sql);
    }

    //consultar citas, 3 tablas
    public ResultadoTabla listarCitas() throws SQLException {
        String sql = """
            SELECT c.IdCita AS [ID],
                   CONVERT(VARCHAR(10), c.Fecha, 23) AS [Fecha],
                   CONVERT(VARCHAR(5), c.Hora, 108) AS [Hora],
                   c.Estado AS [Estado],
                   p.Nombre + ' ' + p.Apellidos AS [Paciente],
                   m.NombreCompleto AS [Médico],
                   c.Motivo AS [Motivo]
            FROM Citas c
            INNER JOIN Pacientes p ON c.IdPaciente = p.IdPaciente
            INNER JOIN Medicos m ON c.IdMedico = m.IdMedico
            ORDER BY c.IdCita
            """;//ordenado por id
        return consultar(sql);
    }

    public ResultadoTabla listarDetalles() throws SQLException {
        String sql = """
            SELECT d.IdDetalle AS [ID],
                   d.IdCita AS [ID Cita],
                   c.Estado AS [Estado Cita],
                   s.Descripcion AS [Servicio],
                   d.Subtotal AS [Subtotal]
            FROM DetallesAtencion d
            INNER JOIN Citas c ON d.IdCita = c.IdCita
            INNER JOIN ServiciosMedicos s ON d.IdServicio = s.IdServicio
            ORDER BY d.IdDetalle
            """;
        return consultar(sql);
    }

    public ResultadoTabla listarMedicos() throws SQLException {
        String sql = """
            SELECT m.IdMedico AS [ID],
                   m.NombreCompleto AS [Nombre Completo],
                   m.CedulaProfesional AS [Cédula],
                   e.NombreEspecialidad AS [Especialidad]
            FROM Medicos m
            INNER JOIN Especialidades e ON m.IdEspecialidad = e.IdEspecialidad
            ORDER BY m.IdMedico
            """;
        return consultar(sql);
    }

    public ResultadoTabla listarEspecialidades() throws SQLException {
        String sql = """
            SELECT IdEspecialidad AS [ID],
                   NombreEspecialidad AS [Especialidad]
            FROM Especialidades
            ORDER BY IdEspecialidad
            """;
        return consultar(sql);
    }

    public ResultadoTabla listarServicios() throws SQLException {
        String sql = """
            SELECT IdServicio AS [ID],
                   Descripcion AS [Descripción],
                   CostoBase AS [Costo Base]
            FROM ServiciosMedicos
            ORDER BY IdServicio
            """;
        return consultar(sql);
    }

    //metodos eliminacion  todos reciben id
    public int eliminarPaciente(int id) throws SQLException {
        return ejecutarEliminacion("DELETE FROM Pacientes WHERE IdPaciente = ?", id);
    }

    public int eliminarCita(int id) throws SQLException {
        //solo permite eliminar citas en estado progrmada
        return ejecutarEliminacion("DELETE FROM Citas WHERE IdCita = ? AND Estado = 'Programada'", id);
    }

    public int eliminarDetalle(int id) throws SQLException {
        //busca el detalle especifico
        //and exists , subconsulta busca al menos 1 fila verdadera para borrar, si regresa 0 (falso no permite borrado)
        return ejecutarEliminacion(
                "DELETE FROM DetallesAtencion WHERE IdDetalle = ? AND EXISTS (SELECT 1 FROM Citas c WHERE c.IdCita = DetallesAtencion.IdCita AND c.Estado = 'Programada')",
                id);
    }

    public int eliminarMedico(int id) throws SQLException {
        return ejecutarEliminacion("DELETE FROM Medicos WHERE IdMedico = ?", id);
    }

    public int eliminarEspecialidad(int id) throws SQLException {
        return ejecutarEliminacion("DELETE FROM Especialidades WHERE IdEspecialidad = ?", id);
    }

    public int eliminarServicio(int id) throws SQLException {
        return ejecutarEliminacion("DELETE FROM ServiciosMedicos WHERE IdServicio = ?", id);
    }

    //auxiliar para ejecutar Eliminacion
    private int ejecutarEliminacion(String sql, int id) throws SQLException {
        try (Connection con = Conexion.obtener()) {
            //inicia transaccion
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, id);//coloca el id recibido en ?
                int filas = ps.executeUpdate();
                con.commit();
                return filas;//devuelve filas eliminadas
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    //auxiliar para ejecutar las consultas
    private ResultadoTabla consultar(String sql) throws SQLException {
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            //obtiene el numero de columnas
            ResultSetMetaData meta = rs.getMetaData();
            int n = meta.getColumnCount();

            String[] columnas = new String[n];
            for (int i = 0; i < n; i++) {
                //agrega los encabezados a cada columna
                columnas[i] = meta.getColumnLabel(i + 1);
            }

            List<Object[]> filas = new ArrayList<>();
            while (rs.next()) {
                //lee cada fila 
                Object[] fila = new Object[n];
                for (int i = 0; i < n; i++) {
                    //copia cada celda
                    fila[i] = rs.getObject(i + 1);
                }
                //agrega cada fila
                filas.add(fila);
            }
            //regresa la tabla con encabezados y renglones
            return new ResultadoTabla(columnas, filas);
        }
    }
}
