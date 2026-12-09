package modelo;

public record Opcion(int id, String texto) {
    //auxiliar para mostrar opciones de los JComboBox con solo texto
    @Override
    public String toString() {
        return texto;
    }
}