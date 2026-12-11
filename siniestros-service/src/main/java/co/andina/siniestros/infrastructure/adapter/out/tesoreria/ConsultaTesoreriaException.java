package co.andina.siniestros.infrastructure.adapter.out.tesoreria;

public class ConsultaTesoreriaException extends RuntimeException {

    public ConsultaTesoreriaException(int codigoHttp) {
        super("La tesoreria respondio la consulta con HTTP " + codigoHttp);
    }
}
