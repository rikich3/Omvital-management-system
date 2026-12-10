package pe.omvital.oms.shared.events;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Adaptador: publica sobre ApplicationEventPublisher; los listeners usan @TransactionalEventListener + @Async. */
@Component
public class SpringEventAdapter implements DomainEventPublisher {
    private final ApplicationEventPublisher publisher;

    public SpringEventAdapter(ApplicationEventPublisher publisher) { this.publisher = publisher; }

    @Override
    public void publish(Object event) { publisher.publishEvent(event); }
}
