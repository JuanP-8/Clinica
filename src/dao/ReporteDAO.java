package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import modelo.ResultadoTabla;

public class ReporteDAO {
//clase para reportes y pdf
    
    //metodo recibe los 4 filtros posibles , Integer para permitir null
    public ResultadoTabla agendaCitas(LocalDate desde, LocalDate hasta, String estado, Integer idMedico) throws SQLException {
        //StringBuilder para agregarle las demas partes de la consulta
        //mismo formato , convierte fecha con estilo iso 23= aaaa-mm-dd, y hora estilo 108= hh:mm:ss ignorando segundos
        // se usaron corchetes para poder poner acento en Médico, y pq el metodo consultar los usara para encabezados para tablas y pdfs
        //consulta une 4 tablas
        StringBuilder sql = new StringBuilder("""
            SELECT c.IdCita AS [Cita],
                   CONVERT(VARCHAR(10), c.Fecha, 23) AS [Fecha],
                   CONVERT(VARCHAR(5), c.Hora, 108) AS [Hora],
                   p.Apellidos + ', ' + p.Nombre AS [Paciente],
                   m.NombreCompleto AS [Médico],
                   e.NombreEspecialidad AS [Especialidad],
                   c.Estado AS [Estado],
                   c.Motivo AS [Motivo]
            FROM Citas c
            INNER JOIN Pacientes p ON c.IdPaciente = p.IdPaciente
            INNER JOIN Medicos m ON c.IdMedico = m.IdMedico
            INNER JOIN Especialidades e ON m.IdEspecialidad = e.IdEspecialidad
            WHERE 1 = 1
            """);
        // where 1=1 para devolver todo , en caso de no filtros
        List<Object> params = new ArrayList<>();
        //filtros
        if (desde != null) { 
            //fecha desde
            //sql.append pega el texto al final de la consulta
            sql.append(" AND c.Fecha >= ?\n");
            params.add(Date.valueOf(desde));
        }
        if (hasta != null) {
            // hasta
            sql.append(" AND c.Fecha <= ?\n");
            params.add(Date.valueOf(hasta));
        }
        if (estado != null) {
            sql.append(" AND c.Estado = ?\n");
            params.add(estado);
        }
        if (idMedico != null) {
            sql.append(" AND c.IdMedico = ?\n");
            params.add(idMedico);
        }
        sql.append(" ORDER BY c.IdCita");
        // al final ordena por ids
        return consultar(sql.toString(), params);
    }

    public ResultadoTabla atenciones(LocalDate desde, LocalDate hasta, String paciente) throws SQLException {
        //consulta une 5 tablas , mismo formato metodo anterior con StringBuilder 
        StringBuilder sql = new StringBuilder("""
            SELECT c.IdCita AS [Cita],
                   CONVERT(VARCHAR(10), c.Fecha, 23) AS [Fecha],
                   p.Apellidos + ', ' + p.Nombre AS [Paciente],
                   m.NombreCompleto AS [Médico],
                   s.Descripcion AS [Servicio],
                   d.Subtotal AS [Subtotal]
            FROM DetallesAtencion d
            INNER JOIN Citas c ON d.IdCita = c.IdCita
            INNER JOIN Pacientes p ON c.IdPaciente = p.IdPaciente
            INNER JOIN Medicos m ON c.IdMedico = m.IdMedico
            INNER JOIN ServiciosMedicos s ON d.IdServicio = s.IdServicio
            WHERE 1 = 1
            """);
        List<Object> params = new ArrayList<>();

        if (desde != null) {
            sql.append(" AND c.Fecha >= ?\n");
            params.add(Date.valueOf(desde));
        }
        if (hasta != null) {
            sql.append(" AND c.Fecha <= ?\n");
            params.add(Date.valueOf(hasta));
        }
        if (paciente != null) {
            //like para buscar resultados parecidos
            sql.append(" AND (p.Nombre + ' ' + p.Apellidos) LIKE ?\n");
            params.add(patron(paciente));
        }
        sql.append(" ORDER BY d.IdDetalle");

        return consultar(sql.toString(), params);
    }

    
    public ResultadoTabla pacientes(String texto) throws SQLException {
        // consulta para obtener datos pacientes y calcular edad 
        //getdate - fecha actual, datediff=resta unicamente años, 
        //case when ... then, Dateadd=calcula enq fecha cae el cumpleaños, y lo compara con la fecha de hoy sin hora
        // si todavia no cumpleaños devuelve 1, si ya paso devuelve 0 
        StringBuilder sql = new StringBuilder("""
            SELECT p.IdPaciente AS [ID],
                   p.Apellidos AS [Apellidos],
                   p.Nombre AS [Nombre],
                   CONVERT(VARCHAR(10), p.FechaNacimiento, 23) AS [Nacimiento],
                   DATEDIFF(YEAR, p.FechaNacimiento, GETDATE())
                     - CASE WHEN DATEADD(YEAR, DATEDIFF(YEAR, p.FechaNacimiento, GETDATE()), p.FechaNacimiento) > CAST(GETDATE() AS DATE)
                            THEN 1 ELSE 0 END AS [Edad],
                   p.Telefono AS [Teléfono],
                   ISNULL(p.Email, '') AS [Email],
                   COUNT(c.IdCita) AS [Citas]
            FROM Pacientes p
            LEFT JOIN Citas c ON c.IdPaciente = p.IdPaciente
            WHERE 1 = 1
            """);
        //isnull-si no tiene email lo rempalaza por cad vacia para q en reporte no muestre NULL
        //leftjoin para conservar pacientes sin citas
        List<Object> params = new ArrayList<>();

        if (texto != null) {
            // or permite buscar por nombre o telefono 
            sql.append(" AND ((p.Nombre + ' ' + p.Apellidos) LIKE ? OR p.Telefono LIKE ?)\n");
            params.add(patron(texto));
            params.add(patron(texto));
        }
        // group by pq se uso count
        sql.append(" GROUP BY p.IdPaciente, p.Apellidos, p.Nombre, p.FechaNacimiento, p.Telefono, p.Email\n");
        sql.append(" ORDER BY p.IdPaciente");

        return consultar(sql.toString(), params);
    }

    //metodo auxiliar , para usarse con LIKE, 
    private static String patron(String texto) {
        //% al principio y al final para buscar cualquier patron , 
        //si llega un [, -> [[], ai llega un %,->[%], si llega un _, ->[_], para q sql los entienda , en dado caso q el usr los agregue
        return "%" + texto.replace("[", "[[]").replace("%", "[%]").replace("_", "[_]") + "%";
    }

    //metodo para ejecutar cualquiera de las 3 consultas 
    private ResultadoTabla consultar(String sql, List<Object> params) throws SQLException {
        try (Connection con = Conexion.obtener();
             PreparedStatement ps = con.prepareStatement(sql)) {
            //recorre la lista params y pone cada valor en su ? correspondiente
            for (int i = 0; i < params.size(); i++) {
                //i+1 , pq las listas empiezan en indice 0 , pero los ? en 1, setobject para detectar auto tipo de valor
                ps.setObject(i + 1, params.get(i));
            }
            //extrae cuantas columnas son y como se llama cada una
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int n = meta.getColumnCount();//obtiene el tot de columnas

                String[] columnas = new String[n];//arreglo para guardar encabezados
                for (int i = 0; i < n; i++) {
                    columnas[i] = meta.getColumnLabel(i + 1);//lee el encabezado definido en AS[]
                }
                //lista dinamica con los renglones del reporte, cada renglon es un Object de n columnas
                List<Object[]> filas = new ArrayList<>();
                while (rs.next()) {
                    Object[] fila = new Object[n];
                    //copia el valor de cada columna de la fila actual dentro del arreglo fila 
                    for (int i = 0; i < n; i++) {
                        fila[i] = rs.getObject(i + 1);
                    }
                    filas.add(fila);//guarda fila completa en lista
                }
                //retorna nombres columnas y todas las filas dentro del objeto resultadoTabla
                return new ResultadoTabla(columnas, filas);
            }
        }
    }
}
