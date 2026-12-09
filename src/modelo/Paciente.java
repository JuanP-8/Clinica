package modelo;

import java.time.LocalDate;
//local date para fechas reales

public record Paciente(
    String nombre,
    String apellidos,
    LocalDate fechaNacimiento,
    String telefono, //string pq puede llevar guiones
    String email
) {}