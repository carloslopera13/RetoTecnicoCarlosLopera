package co.andina.siniestros.application.port.out;

public interface CifradorDatosSensibles {

    String cifrar(String textoPlano);

    String descifrar(String textoCifrado);
}
