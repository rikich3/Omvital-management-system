package pe.omvital.oms.pagos.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Cada madrugada revisa cuotas vencidas y bloquea in-process las citas de los pacientes con deuda. */
@Component
public class OverdueDebtJob {
    private static final Logger log = LoggerFactory.getLogger(OverdueDebtJob.class);
    private final PackageSaleUseCase sales;

    public OverdueDebtJob(PackageSaleUseCase sales) { this.sales = sales; }

    @Scheduled(cron = "0 0 5 * * *", zone = "America/Lima")
    @EventListener(ApplicationReadyEvent.class)
    public void run() {
        int n = sales.blockOverdueDebtors();
        if (n > 0) log.info("Pacientes con cuotas vencidas bloqueados en agenda: {}", n);
    }
}
