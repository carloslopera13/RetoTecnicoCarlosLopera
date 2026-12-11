package co.andina.tesoreria.web;

import co.andina.tesoreria.dominio.ProgramadorRespuestas;
import co.andina.tesoreria.web.dto.ProximasRespuestasRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
public class ControlSimuladorController {

    private final ProgramadorRespuestas programador;

    public ControlSimuladorController(ProgramadorRespuestas programador) {
        this.programador = programador;
    }

    @PostMapping("/simulador/proximas-respuestas")
    public Mono<ResponseEntity<Object>> programar(@RequestBody Mono<ProximasRespuestasRequest> cuerpo) {
        return cuerpo.map(solicitud -> programador.programar(solicitud.respuestas())
                ? ResponseEntity.noContent().build()
                : Respuestas.error(HttpStatus.BAD_REQUEST, "codigo_no_soportado"));
    }
}
