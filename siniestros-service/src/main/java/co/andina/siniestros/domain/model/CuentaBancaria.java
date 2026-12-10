package co.andina.siniestros.domain.model;

public record CuentaBancaria(String banco, String tipo, String numero) {

    @Override
    public String toString() {
        return "CuentaBancaria[banco=" + banco + ", tipo=" + tipo + "]";
    }
}
