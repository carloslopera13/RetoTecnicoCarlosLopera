package co.andina.siniestros.domain.model;

public record Beneficiario(String tipoDocumento, String numeroDocumento, String nombre) {

    @Override
    public String toString() {
        return "Beneficiario[tipoDocumento=" + tipoDocumento + ", nombre=" + nombre + "]";
    }
}
