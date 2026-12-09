package modelo;

import java.util.List;
                                                //lista dinamica donde cada elemento es un arreglo de object reprentando fila completa
                                                // para combinar int,String, BigDecimal ,etc.
public record ResultadoTabla(String[] columnas, List<Object[]> filas) {}
                     //arreglo con los nombres de los encabezados obtenidos desde resultsetMetaData