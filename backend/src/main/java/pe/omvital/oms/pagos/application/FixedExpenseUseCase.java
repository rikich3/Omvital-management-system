package pe.omvital.oms.pagos.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.pagos.domain.CashTransaction;
import pe.omvital.oms.pagos.domain.FixedExpense;
import pe.omvital.oms.pagos.domain.PaymentsPorts.CashRepository;
import pe.omvital.oms.pagos.domain.PaymentsPorts.FixedExpenseRepository;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.domain.Money;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** FixedExpenseUseCase (EDU-0021, exclusivo de Gerencia): ESP-PAG-0013..0016 + desembolso. */
@Service
@Transactional
public class FixedExpenseUseCase {
    private final FixedExpenseRepository expenses;
    private final CashRepository cash;

    public FixedExpenseUseCase(FixedExpenseRepository expenses, CashRepository cash) {
        this.expenses = expenses;
        this.cash = cash;
    }

    public record ExpenseCmd(String category, String description, BigDecimal amount, YearMonth period) {}
    public record ExpensePage(List<FixedExpense> rows, BigDecimal total, BigDecimal paid, BigDecimal pending) {}

    public FixedExpense create(ExpenseCmd c, long sedeId) {
        if (c.category() == null || !FixedExpense.CATEGORIES.contains(c.category()) || c.amount() == null || c.amount().signum() <= 0)
            throw DomainException.badRequest("IGU-PAG-0010-MSG-0001", "Faltan datos obligatorios o formato inválido");
        FixedExpense f = new FixedExpense();
        f.sedeId = sedeId;
        f.category = c.category();
        f.description = c.description();
        f.amount = Money.of(c.amount());
        f.period = (c.period() != null ? c.period() : YearMonth.now(Clock.ZONE)).atDay(1);
        return expenses.save(f);
    }

    @Transactional(readOnly = true)
    public ExpensePage month(Long sedeId, YearMonth period) {
        List<FixedExpense> rows = expenses.findPeriod(sedeId, period.atDay(1));
        BigDecimal total = Money.zero(), paid = Money.zero();
        for (FixedExpense f : rows) {
            if (!FixedExpense.ACTIVE.equals(f.status)) continue;
            total = total.add(f.amount);
            if (f.paid) paid = paid.add(f.amount);
        }
        return new ExpensePage(rows, total, paid, total.subtract(paid));
    }

    public FixedExpense update(long id, String description, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) throw DomainException.badRequest("IGU-PAG-0012-MSG-0001", "Datos de monto inválidos");
        FixedExpense f = active(id);
        f.description = description;
        f.amount = Money.of(amount);
        if (f.paid && f.cashTransactionId != null) {
            // El desembolso ya salió de caja: se reemplaza el movimiento para mantener el cuadre.
            CashTransaction old = cash.findById(f.cashTransactionId).orElseThrow();
            old.status = CashTransaction.ANNULLED;
            cash.save(old);
            CashTransaction tx = cash.save(CashTransaction.of(CashTransaction.OUTFLOW, f.sedeId, f.amount, old.paymentMethod, "GASTO_FIJO",
                    old.description, old.transactionDate, old.createdBy));
            f.cashTransactionId = tx.id;
        }
        return expenses.save(f);
    }

    public void annul(long id) {
        FixedExpense f = expenses.findById(id).orElse(null);
        if (f == null || FixedExpense.ANNULLED.equals(f.status))
            throw DomainException.badRequest("IGU-PAG-0014-MSG-0001", "El egreso ya fue anulado previamente");
        if (f.cashTransactionId != null) cash.findById(f.cashTransactionId).ifPresent(t -> { t.status = CashTransaction.ANNULLED; cash.save(t); });
        f.status = FixedExpense.ANNULLED;
        expenses.save(f);
    }

    /** Desembolso: recién aquí el gasto fijo impacta en cash_transaction. */
    public FixedExpense disburse(long id, String method, String by) {
        FixedExpense f = active(id);
        if (f.paid) throw DomainException.conflict("PAG-0420", "Este gasto ya fue desembolsado");
        String m = method == null ? "TRANSFER" : method;
        if (!CashTransaction.METHODS.contains(m)) throw DomainException.badRequest("PAG-0401", "Método de pago inválido");
        CashTransaction tx = cash.save(CashTransaction.of(CashTransaction.OUTFLOW, f.sedeId, f.amount, m, "GASTO_FIJO",
                label(f.category) + (f.description == null ? "" : " · " + f.description), Clock.today(), by));
        f.paid = true;
        f.paidAt = Clock.today();
        f.cashTransactionId = tx.id;
        return expenses.save(f);
    }

    private FixedExpense active(long id) {
        return expenses.findById(id).filter(f -> FixedExpense.ACTIVE.equals(f.status))
                .orElseThrow(() -> DomainException.notFound("PAG-0404", "Egreso fijo no encontrado o anulado"));
    }

    private static String label(String c) {
        return switch (c) {
            case "ALQUILER" -> "Alquiler";
            case "SUELDOS" -> "Sueldos";
            case "HONORARIOS" -> "Honorarios";
            case "SERVICIOS" -> "Servicios";
            default -> "Otros";
        };
    }
}
