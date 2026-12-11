package co.andina.tesoreria.dominio;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

@Component
public class ProgramadorRespuestas {

    public static final Set<Integer> CODIGOS_SOPORTADOS = Set.of(201, 400, 401, 429, 503, 504);

    private final Queue<Integer> proximas = new ConcurrentLinkedQueue<>();

    public boolean programar(List<Integer> codigos) {
        if (codigos == null || codigos.isEmpty() || !codigos.stream().allMatch(ProgramadorRespuestas::soportado)) {
            return false;
        }
        proximas.addAll(codigos);
        return true;
    }

    private static boolean soportado(Integer codigo) {
        return codigo != null && CODIGOS_SOPORTADOS.contains(codigo);
    }

    public Optional<Integer> siguiente() {
        return Optional.ofNullable(proximas.poll());
    }
}
