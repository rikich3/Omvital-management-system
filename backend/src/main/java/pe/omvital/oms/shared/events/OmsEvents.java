package pe.omvital.oms.shared.events;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Contrato público de eventos de dominio que cruzan módulos. */
public final class OmsEvents {
    private OmsEvents() {}

    public record PackageSaleCompleted(long saleId, long sedeId, String patientName, BigDecimal total,
                                       BigDecimal initialPayment, String by, LocalDateTime at) {}

    public record InstallmentCollected(long saleId, long sedeId, String patientName, BigDecimal amount,
                                       BigDecimal remaining, String by, LocalDateTime at) {}

    public record CashOutflowRegistered(long txId, long sedeId, String category, BigDecimal amount,
                                        String by, LocalDateTime at) {}

    public record TardinessDetected(long employeeId, String employeeName, long branchId, int minutes,
                                    boolean toHourBank, LocalDateTime at) {}

    public record ExceptionApproved(long exceptionId, long employeeId, String employeeName, String kind,
                                    String range, LocalDateTime at) {}
}
