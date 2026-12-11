package co.andina.siniestros.application.port.out;

import java.time.Duration;

public sealed interface ResultadoEnvio {

    record Registrada(String ordenId) implements ResultadoEnvio {
    }

    record Rechazada(String motivo) implements ResultadoEnvio {
    }

    record NoAutorizada() implements ResultadoEnvio {
    }

    record Limitada(Duration retryAfter) implements ResultadoEnvio {
    }

    record Incierta(String motivo) implements ResultadoEnvio {
    }
}
