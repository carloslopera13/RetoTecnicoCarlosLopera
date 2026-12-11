package co.andina.siniestros.domain.model;

public record OrdenPagoEnvio(long id, OrdenPago orden, int intentos, long version) {

    public boolean tieneIntentosPrevios() {
        return intentos > 0;
    }

    public int siguienteIntento() {
        return intentos + 1;
    }
}
