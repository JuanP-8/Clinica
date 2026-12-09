package modelo;

import java.math.BigDecimal;
//bigdecimal para dinero y para concurrencia con sql server DECIMAL

public record ServicioMedico(String descripcion, BigDecimal costoBase) {}