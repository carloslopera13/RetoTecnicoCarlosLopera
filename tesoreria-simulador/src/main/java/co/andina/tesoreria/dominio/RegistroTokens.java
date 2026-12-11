package co.andina.tesoreria.dominio;

import co.andina.tesoreria.config.SimuladorProperties;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RegistroTokens {

    private static final int BYTES_TOKEN = 32;

    private final SecureRandom aleatorio = new SecureRandom();
    private final Map<String, TokenEmitido> tokens = new ConcurrentHashMap<>();
    private final SimuladorProperties propiedades;
    private final Clock clock;

    public RegistroTokens(SimuladorProperties propiedades, Clock clock) {
        this.propiedades = propiedades;
        this.clock = clock;
    }

    public boolean credencialesValidas(String clienteId, String secreto) {
        return iguales(propiedades.clientId(), clienteId) & iguales(propiedades.clientSecret(), secreto);
    }

    public TokenEmitido emitir() {
        byte[] bytes = new byte[BYTES_TOKEN];
        aleatorio.nextBytes(bytes);
        String valor = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TokenEmitido token = new TokenEmitido(valor, propiedades.clientId(), clock.instant().plus(propiedades.tokenTtl()));
        tokens.put(valor, token);
        return token;
    }

    public Optional<String> clienteDe(String valor) {
        return Optional.ofNullable(tokens.get(valor))
                .filter(token -> token.vigenteEn(clock.instant()))
                .map(TokenEmitido::clienteId);
    }

    private static boolean iguales(String esperado, String recibido) {
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), recibido.getBytes(StandardCharsets.UTF_8));
    }
}
