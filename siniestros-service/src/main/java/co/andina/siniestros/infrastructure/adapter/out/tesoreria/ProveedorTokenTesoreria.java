package co.andina.siniestros.infrastructure.adapter.out.tesoreria;

import co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto.TokenTesoreriaResponse;
import co.andina.siniestros.infrastructure.config.TesoreriaProperties;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

public class ProveedorTokenTesoreria {

    static final String RUTA_TOKEN = "/oauth/token";
    static final Duration MARGEN_RENOVACION = Duration.ofSeconds(60);
    private static final String GRANT_TYPE = "grant_type";
    private static final String CLIENT_CREDENTIALS = "client_credentials";

    private final WebClient webClient;
    private final TesoreriaProperties propiedades;
    private final Clock clock;
    private final AtomicReference<Mono<TokenTesoreria>> tokenEnCache = new AtomicReference<>();

    public ProveedorTokenTesoreria(WebClient webClient, TesoreriaProperties propiedades, Clock clock) {
        this.webClient = webClient;
        this.propiedades = propiedades;
        this.clock = clock;
        this.tokenEnCache.set(nuevoCache());
    }

    public Mono<String> token() {
        return Mono.defer(tokenEnCache::get).map(TokenTesoreria::valor);
    }

    public void invalidar() {
        tokenEnCache.set(nuevoCache());
    }

    private Mono<TokenTesoreria> nuevoCache() {
        return solicitarToken().cacheInvalidateIf(token -> !token.vigenteEn(clock.instant()));
    }

    private Mono<TokenTesoreria> solicitarToken() {
        return webClient.post()
                .uri(RUTA_TOKEN)
                .headers(cabeceras -> cabeceras.setBasicAuth(propiedades.clientId(), propiedades.clientSecret()))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(GRANT_TYPE, CLIENT_CREDENTIALS))
                .retrieve()
                .bodyToMono(TokenTesoreriaResponse.class)
                .timeout(propiedades.timeoutRespuesta())
                .map(respuesta -> new TokenTesoreria(respuesta.accessToken(),
                        clock.instant().plusSeconds(respuesta.expiresIn()).minus(MARGEN_RENOVACION)));
    }
}
