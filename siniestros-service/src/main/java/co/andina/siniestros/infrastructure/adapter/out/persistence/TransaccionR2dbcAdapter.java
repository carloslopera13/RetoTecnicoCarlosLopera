package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.TransaccionPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Component
public class TransaccionR2dbcAdapter implements TransaccionPort {

    private final TransactionalOperator operadorTransaccional;

    public TransaccionR2dbcAdapter(ReactiveTransactionManager gestorTransacciones) {
        this.operadorTransaccional = TransactionalOperator.create(gestorTransacciones);
    }

    @Override
    public <T> Mono<T> ejecutar(Mono<T> operacion) {
        return operadorTransaccional.transactional(operacion);
    }
}
