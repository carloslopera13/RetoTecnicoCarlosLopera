package co.andina.tesoreria.web;

import co.andina.tesoreria.dominio.RegistroTokens;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
class AutenticadorBearer {

    private static final String PREFIJO = "Bearer ";

    private final RegistroTokens tokens;

    AutenticadorBearer(RegistroTokens tokens) {
        this.tokens = tokens;
    }

    Optional<String> cliente(String cabecera) {
        if (cabecera == null || !cabecera.startsWith(PREFIJO)) {
            return Optional.empty();
        }
        return tokens.clienteDe(cabecera.substring(PREFIJO.length()).trim());
    }
}
