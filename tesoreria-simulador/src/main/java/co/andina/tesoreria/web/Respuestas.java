package co.andina.tesoreria.web;

import co.andina.tesoreria.web.dto.ErrorResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

final class Respuestas {

    static final String SEGUNDOS_REINTENTO = "1";

    private Respuestas() {
    }

    static ResponseEntity<Object> error(HttpStatus estado, String codigo) {
        return ResponseEntity.status(estado).body(new ErrorResponse(codigo));
    }

    static ResponseEntity<Object> limitada() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, SEGUNDOS_REINTENTO)
                .body(new ErrorResponse("rate_limited"));
    }
}
