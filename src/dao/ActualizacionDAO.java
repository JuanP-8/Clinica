package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import modelo.Cita;
import modelo.DetalleAtencion;
import modelo.Especialidad;
import modelo.Medico;
import modelo.Paciente;
import modelo.ResultadoTabla;
import modelo.ServicioMedico;

public class ActualizacionDAO {

    //functional interface pq es el unico metodo abstracto
    @FunctionalInterface
    private interface Lector<T> {
        //para leer resultsets y devuelve objeto de tipo T=type
        T leer(ResultSet rs) throws SQLException;
    }
    //se implemento asi para poder lanzar sqlexception
    // rs -> new , para llamar (lambda)

    private final EliminacionDAO listados = new EliminacionDAO();

    // Listados
    //usa mismas listas de clase eliminacion

    public ResultadoTabla listarPacientes() throws SQLException {
        return listados.listarPacientes();
    }

    public ResultadoTabla listarCitas() throws SQLException {
        return listados.listarCitas();
    }

    public ResultadoTabla listarDetalles() throws SQLException {
        return listados.listarDetalles();
    }

    public ResultadoTabla listarMedicos() throws SQLException {
        return listados.listarMedicos();
    }

    public ResultadoTabla listarEspecialidades() throws SQLException {
        return listados.listarEspecialidades();
    }

    public ResultadoTabla listarServicios() throws SQLException {
        return listados.listarServicios();
    }

    //consultas por id 
    // proceso de consultas , se llama a obtener-> rs.next verifica si id existe en la bdd,
    // si existe ejecuta lector.leer(rs) que corre la lambda 
    // si no existe devuelve null

    public Paciente obtenerPaciente(int id) throws SQLException {
        return obtener("SELECT Nombre, Apellidos, FechaNacimiento, Telefono, Email FROM Pacientes WHERE IdPaciente = ?",
                id,
                rs -> new Paciente(rs.getString(1), rs.getString(2), rs.getDate(3).toLocalDate(),
                        rs.getString(4), rs.getString(5)));
    }

    //mismo formato de horas 108(formato militar) = hh:mm:ss = usando 5 varchar para ignorar segundos
    public Cita obtenerCita(int id) throws SQLException {
        return obtener("""
                SELECT Fecha, CONVERT(VARCHAR(5), Hora, 108), Estado, Motivo, IdPaciente, IdMedico
                FROM Citas WHERE IdCita = ?
                """,
                id,
                rs -> new Cita(rs.getDate(1).toLocalDate(), LocalTime.parse(rs.getString(2)), rs.getString(3),
                        rs.getString(4), rs.getInt(5), rs.getInt(6)));
    }

    public DetalleAtencion obtenerDetalle(int id) throws SQLException {
        return obtener("SELECT Subtotal, IdCita, IdServicio FROM DetallesAtencion WHERE IdDetalle = ?",
                id,
                rs -> new DetalleAtencion(rs.getBigDecimal(1), rs.getInt(2), rs.getInt(3)));
    }

    public Medico obtenerMedico(int id) throws SQLException {
        return obtener("SELECT NombreCompleto, CedulaProfesional, IdEspecialidad FROM Medicos WHERE IdMedico = ?",
                id,
                rs -> new Medico(rs.getString(1), rs.getString(2), rs.getInt(3)));
    }

    public Especialidad obtenerEspecialidad(int id) throws SQLException {
        return obtener("SELECT NombreEspecialidad FROM Especialidades WHERE IdEspecialidad = ?",
                id,
                rs -> new Especialidad(rs.getString(1)));
    }

    public ServicioMedico obtenerServicio(int id) throws SQLException {
        return obtener("SELECT Descripcion, CostoBase FROM ServiciosMedicos WHERE IdServicio = ?",
                id,
                rs -> new ServicioMedico(rs.getString(1), rs.getBigDecimal(2)));
    }

    //devuelve texto del estado , para vericifar estado cita
    public String estadoDeCita(int idCita) throws SQLException {
        return obtener("SELECT Estado FROM Citas WHERE IdCita = ?", idCita, rs -> rs.getString(1));
    }

    // Validaciones

    public boolean existeConflictoDeHorario(int idCitaActual, int idMedico, LocalDate fecha, LocalTime hora)
            throws SQLException {
        String sql = """
                SELECT 1 FROM Citas
                WHERE IdCita <> ? AND IdMedico = ? AND Fecha = ? AND Hora = CAST(? AS TIME)
                  AND Estado <> 'Cancelada' AND Estado <> 'No Asistió'
                """;
        return existeConflicto(sql, idCitaActual, idMedico, fecha, hora);
    }

    public boolean existeConflictoPaciente(int idCitaActual, int idPaciente, LocalDate fecha, LocalTime hora)
            throws SQLException {
        String sql = """
                SELECT 1 FROM Citas
                WHERE IdCita <> ? AND IdPaciente = ? AND Fecha = ? AND Hora = CAST(? AS TIME)
                  AND Estado <> 'Cancelada' AND Estado <> 'No Asistió'
                """;
        return existeConflicto(sql, idCitaActual, idPaciente, fecha, hora);
    }

    //metodo booleano= true si hay choque con otra cita ,false si esta libre
    private boolean existeConflicto(String sql, int idCitaActual, int idEntidad, LocalDate fecha, LocalTime hora)
            throws SQLException {
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idCitaActual);
            ps.setInt(2, idEntidad);
            ps.setDate(3, Date.valueOf(fecha));
            ps.setString(4, hora.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Actualización
    //todas con transacciones

    public int actualizarPaciente(int id, Paciente p) throws SQLException {
        String sql = "UPDATE Pacientes SET Nombre = ?, Apellidos = ?, FechaNacimiento = ?, Telefono = ?, Email = ? "
                + "WHERE IdPaciente = ?";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, p.nombre());
                ps.setString(2, p.apellidos());
                ps.setDate(3, Date.valueOf(p.fechaNacimiento()));
                ps.setString(4, p.telefono());
                //si el correo viene en null o vacio ,isblank->true y guarda un verdadero null en sql
                ps.setString(5, p.email() == null || p.email().isBlank() ? null : p.email());
                ps.setInt(6, id);
                int filas = ps.executeUpdate();
                con.commit();
                return filas;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public int actualizarCita(int id, Cita c) throws SQLException {
        String sql = """
                UPDATE Citas
                SET Fecha = ?, Hora = CAST(? AS TIME), Estado = ?, Motivo = ?, IdPaciente = ?, IdMedico = ?
                WHERE IdCita = ? AND Estado <> 'Finalizada'
                """;// y que el estado sea diferente de finalizada , sino bloquea actualizacion
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setDate(1, Date.valueOf(c.fecha()));
                ps.setString(2, c.hora().toString());
                ps.setString(3, c.estado());
                ps.setString(4, c.motivo());
                ps.setInt(5, c.idPaciente());
                ps.setInt(6, c.idMedico());
                ps.setInt(7, id);
                int filas = ps.executeUpdate();
                con.commit();
                return filas;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public int actualizarDetalle(int id, DetalleAtencion d) throws SQLException {
        String sql = """
                UPDATE DetallesAtencion
                SET Subtotal = ?, IdServicio = ?
                WHERE IdDetalle = ?
                  AND EXISTS (SELECT 1 FROM Citas c
                              WHERE c.IdCita = DetallesAtencion.IdCita AND c.Estado <> 'Finalizada')
                """; //EXISTS comprueba en citas que no este finalizada, si cita ya finalizada  da false ,y no se modifica 
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setBigDecimal(1, d.subtotal());
                ps.setInt(2, d.idServicio());
                ps.setInt(3, id);
                int filas = ps.executeUpdate();
                con.commit();
                return filas;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public int actualizarMedico(int id, Medico m) throws SQLException {
        String sql = "UPDATE Medicos SET NombreCompleto = ?, CedulaProfesional = ?, IdEspecialidad = ? WHERE IdMedico = ?";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, m.nombreCompleto());
                ps.setString(2, m.cedulaProfesional());
                ps.setInt(3, m.idEspecialidad());
                ps.setInt(4, id);
                int filas = ps.executeUpdate();
                con.commit();
                return filas;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public int actualizarEspecialidad(int id, Especialidad e) throws SQLException {
        String sql = "UPDATE Especialidades SET NombreEspecialidad = ? WHERE IdEspecialidad = ?";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, e.nombreEspecialidad());
                ps.setInt(2, id);
                int filas = ps.executeUpdate();
                con.commit();
                return filas;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    public int actualizarServicio(int id, ServicioMedico s) throws SQLException {
        String sql = "UPDATE ServiciosMedicos SET Descripcion = ?, CostoBase = ? WHERE IdServicio = ?";
        try (Connection con = Conexion.obtener()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, s.descripcion());
                ps.setBigDecimal(2, s.costoBase());
                ps.setInt(3, id);
                int filas = ps.executeUpdate();
                con.commit();
                return filas;
            } catch (SQLException ex) {
                con.rollback();
                throw ex;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    //Auxiliar
    //se usan Types para poder usar diferentes  , y retorna otro type dependiendo de cual necesite
    private <T> T obtener(String sql, int id, Lector<T> lector) throws SQLException {
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id); // pone el id en el ?
            try (ResultSet rs = ps.executeQuery()) {
                //verifica si el id existe,true=ejecuta lector.leer(rs),false=null
                return rs.next() ? lector.leer(rs) : null;
            }
        }
    }
}
