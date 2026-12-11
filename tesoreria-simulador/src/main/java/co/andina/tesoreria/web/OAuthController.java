package co.andina.tesoreria.web;

import co.andina.tesoreria.config.SimuladorProperties;
import co.andina.tesoreria.dominio.RegistroTokens;
import co.andina.tesoreria.dominio.TokenEmitido;
import co.andina.tesoreria.web.dto.TokenResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
public class OAuthController {

    private static final String GRANT_TYPE = "grant_type";
    private static final String CLIENT_CREDENTIALS = "client_credentials";
    private static final String TIPO_TOKEN = "Bearer";

    private final RegistroTokens tokens;
    private final SimuladorProperties propiedades;

    public OAuthController(RegistroTokens tokens, SimuladorProperties propiedades) {
        this.tokens = tokens;
        this.propiedades = propiedades;
    }

    @PostMapping(value = "/oauth/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public Mono<ResponseEntity<Object>> token(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacion,
                                              ServerWebExchange intercambio) {
        boolean autenticado = CredencialesBasic.desde(autorizacion)
                .filter(credenciales -> tokens.credencialesValidas(credenciales.clienteId(), credenciales.secreto()))
                .isPresent();
        if (!autenticado) {
            return Mono.just(Respuestas.error(HttpStatus.UNAUTHORIZED, "invalid_client"));
        }
        return intercambio.getFormData()
                .map(formulario -> CLIENT_CREDENTIALS.equals(formulario.getFirst(GRANT_TYPE))
                        ? emitir()
                        : Respuestas.error(HttpStatus.BAD_REQUEST, "unsupported_grant_type"));
    }

    private ResponseEntity<Object> emitir() {
        TokenEmitido token = tokens.emitir();
        return ResponseEntity.ok(new TokenResponse(token.valor(), TIPO_TOKEN, propiedades.tokenTtl().toSeconds()));
    }
}
