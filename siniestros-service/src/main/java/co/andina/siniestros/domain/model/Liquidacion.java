package co.andina.siniestros.domain.model;

public record Liquidacion(Cobertura coberturaAplicada, long deducible, long valorAPagar) {

    public boolean generaPago() {
        return valorAPagar > 0;
    }
}
