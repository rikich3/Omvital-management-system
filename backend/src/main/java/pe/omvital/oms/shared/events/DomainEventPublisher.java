package pe.omvital.oms.shared.events;

/** Puerto de salida para eventos de dominio in-process (ADR-0004, sin broker externo). */
public interface DomainEventPublisher {
    void publish(Object event);
}
