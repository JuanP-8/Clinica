package modelo;

import java.time.LocalDate;
import java.time.LocalTime;
//localtime manejar horas reales, igual q localDate

public record Cita(
    LocalDate fecha,
    LocalTime hora,
    String estado,
    String motivo,
    int idPaciente,
    int idMedico
) {}