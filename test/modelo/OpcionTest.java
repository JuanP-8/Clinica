package modelo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OpcionTest {

    @Test
    void toStringDebeDevolverSoloElTexto() {
        // 1. Preparar datos (Arrange)
        Opcion opcion = new Opcion(1, "Cardiología");

        // 2. Ejecutar lo que quieres probar (Act)
        String resultado = opcion.toString();

        // 3. Verificar el resultado (Assert)
        assertEquals("Cardiología", resultado);
    }

    @Test
    void dosOpcionesConMismosDatosSonIguales() {
        Opcion op1 = new Opcion(1, "Pediatría");
        Opcion op2 = new Opcion(1, "Pediatría");

        assertEquals(op1, op2);
        assertEquals(1, op1.id());
    }
}