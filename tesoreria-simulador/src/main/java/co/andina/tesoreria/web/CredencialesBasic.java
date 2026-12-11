package co.andina.tesoreria.web;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

record CredencialesBasic(String clienteId, String secreto) {

    private static final String PREFIJO = "Basic ";
    private static final char SEPARADOR = ':';

    static Optional<CredencialesBasic> desde(String cabecera) {
        if (cabecera == null || !cabecera.startsWith(PREFIJO)) {
            return Optional.empty();
        }
        try {
            String decodificado = new String(Base64.getDecoder().decode(cabecera.substring(PREFIJO.length()).trim()),
                    StandardCharsets.UTF_8);
            int separador = decodificado.indexOf(SEPARADOR);
            return separador < 0 ? Optional.empty()
                    : Optional.of(new CredencialesBasic(decodificado.substring(0, separador), decodificado.substring(separador + 1)));
        } catch (IllegalArgumentException error) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return "CredencialesBasic[clienteId=" + clienteId + "]";
    }
}
