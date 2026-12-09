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
) {
    public static final String ESTADO_PROGRAMADA = "Programada";
    public static final String ESTADO_CONFIRMADA = "Confirmada";
    public static final String ESTADO_EN_ESPERA = "En Espera";
    public static final String ESTADO_EN_CONSULTA = "En Consulta";
    public static final String ESTADO_FINALIZADA = "Finalizada";
    public static final String ESTADO_CANCELADA = "Cancelada";
    public static final String ESTADO_NO_ASISTIO = "No Asistió";

    // Catalogo completo permitido por el CHECK de la tabla Citas
    public static final String[] TODOS_LOS_ESTADOS = {
        ESTADO_PROGRAMADA, ESTADO_CONFIRMADA, ESTADO_EN_ESPERA, ESTADO_EN_CONSULTA,
        ESTADO_FINALIZADA, ESTADO_CANCELADA, ESTADO_NO_ASISTIO
    };

    // Estados permitidos al editar una cita Cancelada o No Asistio (bloquea salto directo a Finalizada)
    private static final String[] ESTADOS_SIN_FINALIZADA = {
        ESTADO_PROGRAMADA, ESTADO_CONFIRMADA, ESTADO_EN_ESPERA, ESTADO_EN_CONSULTA,
        ESTADO_CANCELADA, ESTADO_NO_ASISTIO
    };

    // Estados activos operativos que requieren fecha y hora igual o posterior al momento actual
    public static boolean esEstadoActivo(String estado) {
        return ESTADO_PROGRAMADA.equals(estado)
                || ESTADO_CONFIRMADA.equals(estado)
                || ESTADO_EN_ESPERA.equals(estado)
                || ESTADO_EN_CONSULTA.equals(estado);
    }

    // Cancelada y No Asistio no bloquean ni validan choques de horario
    public static boolean ocupaHorario(String estado) {
        return !ESTADO_CANCELADA.equals(estado) && !ESTADO_NO_ASISTIO.equals(estado);
    }

    // Devuelve los estados ofrecidos en el combo de edicion segun el estado actual de la cita
    public static String[] estadosPermitidosDesde(String estadoActual) {
        if (ESTADO_FINALIZADA.equals(estadoActual)) {
            return new String[]{ESTADO_FINALIZADA};
        }
        if (ESTADO_CANCELADA.equals(estadoActual) || ESTADO_NO_ASISTIO.equals(estadoActual)) {
            return ESTADOS_SIN_FINALIZADA.clone();
        }
        return TODOS_LOS_ESTADOS.clone();
    }

    // Solo se puede finalizar una cita que venga de un estado activo y cuya fecha no sea futura
    public static boolean puedeFinalizarse(String estadoActual, LocalDate fechaCita, LocalDate hoy) {
        if (fechaCita == null || hoy == null) {
            return false;
        }
        return esEstadoActivo(estadoActual) && !fechaCita.isAfter(hoy);
    }
}
