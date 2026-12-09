package modelo;

import java.math.BigDecimal;

public record DetalleAtencion(BigDecimal subtotal, int idCita, int idServicio) {}
