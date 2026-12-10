package co.andina.siniestros.infrastructure.exception;

import co.andina.siniestros.domain.exception.ConflictoException;
import co.andina.siniestros.domain.exception.DomainException;
import co.andina.siniestros.domain.exception.RecursoNoEncontradoException;
import co.andina.siniestros.domain.exception.ReglaNegocioException;
import co.andina.siniestros.domain.exception.SolicitudInvalidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@RestControllerAdvice
public class ManejadorGlobalErrores {

    private static final Logger LOG = LoggerFactory.getLogger(ManejadorGlobalErrores.class);
    private static final String PROPIEDAD_ERRORES = "errores";
    private static final String MENSAJE_VALIDACION = "La solicitud tiene campos inválidos";
    private static final String MENSAJE_SOLICITUD_ILEGIBLE = "La solicitud no se pudo interpretar";
    private static final String MENSAJE_ERROR_INTERNO = "Ocurrió un error interno; intente más tarde";
    private static final Pattern MAYUSCULA_INTERNA = Pattern.compile("([a-z0-9])([A-Z])");
    private static final Pattern SALTOS_DE_LINEA = Pattern.compile("[\\r\\n]");

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ProblemDetail> manejarCuerpoInvalido(WebExchangeBindException error) {
        List<Map<String, String>> errores = error.getFieldErrors().stream()
                .map(campo -> detalleCampo(campo.getField(), campo.getDefaultMessage()))
                .toList();
        return validacion(errores);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> manejarParametroInvalido(HandlerMethodValidationException error) {
        List<Map<String, String>> errores = error.getParameterValidationResults().stream()
                .flatMap(ManejadorGlobalErrores::detallesDe)
                .toList();
        return validacion(errores);
    }

    private static Stream<Map<String, String>> detallesDe(ParameterValidationResult resultado) {
        if (resultado instanceof ParameterErrors erroresCuerpo) {
            return erroresCuerpo.getFieldErrors().stream()
                    .map(campo -> detalleCampo(campo.getField(), campo.getDefaultMessage()));
        }
        return resultado.getResolvableErrors().stream()
                .map(detalle -> detalleCampo(resultado.getMethodParameter().getParameterName(), detalle.getDefaultMessage()));
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<ProblemDetail> manejarSolicitudIlegible(ServerWebInputException error) {
        return responder(HttpStatus.BAD_REQUEST, MENSAJE_SOLICITUD_ILEGIBLE);
    }

    @ExceptionHandler(SolicitudInvalidaException.class)
    public ResponseEntity<ProblemDetail> manejarSolicitudInvalida(SolicitudInvalidaException error) {
        return responderNegocio(HttpStatus.BAD_REQUEST, error);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ProblemDetail> manejarNoEncontrado(RecursoNoEncontradoException error) {
        return responderNegocio(HttpStatus.NOT_FOUND, error);
    }

    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<ProblemDetail> manejarConflicto(ConflictoException error) {
        return responderNegocio(HttpStatus.CONFLICT, error);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ProblemDetail> manejarReglaNegocio(ReglaNegocioException error) {
        return responderNegocio(HttpStatus.UNPROCESSABLE_CONTENT, error);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> manejarEstadoHttp(ResponseStatusException error) {
        HttpStatusCode estado = error.getStatusCode();
        LOG.warn("Solicitud rechazada con {}", estado.value());
        return ResponseEntity.status(estado).body(ProblemDetail.forStatus(estado));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> manejarInesperado(Exception error) {
        LOG.error("Error no controlado", error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, MENSAJE_ERROR_INTERNO));
    }

    private ResponseEntity<ProblemDetail> validacion(List<Map<String, String>> errores) {
        LOG.warn("Solicitud rechazada por validación: {} campo(s) inválido(s)", errores.size());
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, MENSAJE_VALIDACION);
        problema.setProperty(PROPIEDAD_ERRORES, errores);
        return ResponseEntity.badRequest().body(problema);
    }

    private ResponseEntity<ProblemDetail> responderNegocio(HttpStatus estado, DomainException error) {
        return responder(estado, error.getMessage());
    }

    private ResponseEntity<ProblemDetail> responder(HttpStatusCode estado, String detalle) {
        LOG.warn("Solicitud rechazada con {}: {}", estado.value(), limpiar(detalle));
        return ResponseEntity.status(estado).body(ProblemDetail.forStatusAndDetail(estado, detalle));
    }

    private static Map<String, String> detalleCampo(String campo, String mensaje) {
        return Map.of("campo", aSnakeCase(campo), "mensaje", String.valueOf(mensaje));
    }

    private static String aSnakeCase(String campo) {
        return MAYUSCULA_INTERNA.matcher(String.valueOf(campo)).replaceAll("$1_$2").toLowerCase();
    }

    private static String limpiar(String texto) {
        return SALTOS_DE_LINEA.matcher(texto).replaceAll("_");
    }
}
