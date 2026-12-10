package pe.omvital.oms.reportes.infrastructure;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import pe.omvital.oms.reportes.application.ActivityFeed;
import pe.omvital.oms.shared.events.OmsEvents;

/** DomainEventListener [@Async]: escucha eventos post-commit de Pagos y Personal, sin bloquear la ventanilla. */
@Component
class DomainEventListener {
    private final ActivityFeed feed;

    DomainEventListener(ActivityFeed feed) { this.feed = feed; }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(OmsEvents.PackageSaleCompleted e) {
        feed.push("sale", e.sedeId(), e.by() + " vendió un paquete a " + e.patientName(),
                "Total S/ " + e.total() + " · abono S/ " + e.initialPayment(), e.at());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(OmsEvents.InstallmentCollected e) {
        String tail = e.remaining().signum() == 0 ? " · ¡paquete cancelado!" : " · saldo S/ " + e.remaining();
        feed.push("installment", e.sedeId(), e.patientName() + " pagó una cuota de S/ " + e.amount(), "Cobró " + e.by() + tail, e.at());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(OmsEvents.CashOutflowRegistered e) {
        feed.push("outflow", e.sedeId(), "Salida de caja: S/ " + e.amount(), e.category().toLowerCase() + " · " + e.by(), e.at());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(OmsEvents.TardinessDetected e) {
        feed.push("tardiness", e.branchId(), e.employeeName() + " llegó " + e.minutes() + " min tarde",
                e.toHourBank() ? "Se sumó a su bolsa de horas" : "Alerta para gerencia", e.at());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(OmsEvents.ExceptionApproved e) {
        feed.push("exception", null, "Se aprobó " + e.kind().toLowerCase() + " de " + e.employeeName(),
                e.range() + " · agenda bloqueada", e.at());
    }
}
