package pe.omvital.oms.pagos.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.pagos.domain.CashTransaction;
import pe.omvital.oms.pagos.domain.PaymentsPorts.CashRepository;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.domain.Money;
import pe.omvital.oms.shared.events.DomainEventPublisher;
import pe.omvital.oms.shared.events.OmsEvents;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** CashManagementUC — caja diaria (EDU-0001): ESP-PAG-0001, 0002 y 0004, más el arqueo. */
@Service
@Transactional
public class CashManagementUseCase {
    private final CashRepository cash;
    private final DomainEventPublisher events;

    public CashManagementUseCase(CashRepository cash, DomainEventPublisher events) {
        this.cash = cash;
        this.events = events;
    }

    public record MovementCmd(String category, String paymentMethod, BigDecimal amount, String description) {}

    public CashTransaction registerOutflow(MovementCmd c, long sedeId, String by) {
        validate(c, CashTransaction.OPERATING_OUTFLOW);
        CashTransaction t = cash.save(CashTransaction.of(CashTransaction.OUTFLOW, sedeId, Money.of(c.amount()), c.paymentMethod(),
                c.category(), trim(c.description()), Clock.today(), by));
        events.publish(new OmsEvents.CashOutflowRegistered(t.id, sedeId, t.category, t.amount, by, Clock.now()));
        return t;
    }

    public CashTransaction registerInflow(MovementCmd c, long sedeId, String by) {
        validate(c, CashTransaction.MANUAL_INFLOW);
        return cash.save(CashTransaction.of(CashTransaction.INFLOW, sedeId, Money.of(c.amount()), c.paymentMethod(),
                c.category(), trim(c.description()), Clock.today(), by));
    }

    private static void validate(MovementCmd c, Set<String> categories) {
        if (c.amount() == null || c.amount().signum() <= 0 || c.category() == null || c.paymentMethod() == null)
            throw DomainException.badRequest("IGU-PAG-0001-MSG-0002", "Faltan datos obligatorios o el monto ingresado es inválido");
        if (!categories.contains(c.category()) || !CashTransaction.METHODS.contains(c.paymentMethod()))
            throw DomainException.badRequest("IGU-PAG-0001-MSG-0002", "Categoría o método de pago no válido");
    }

    @Transactional(readOnly = true)
    public List<CashTransaction> day(Long sedeId, LocalDate date, String type) {
        if (date == null) throw DomainException.badRequest("IGU-PAG-0002-MSG-0001", "Debe seleccionar una fecha válida");
        return cash.findDay(sedeId, date, type);
    }

    /** ESP-PAG-0004: borrado lógico — el registro se conserva para auditoría. */
    public CashTransaction annul(long id, Long sedeScope) {
        CashTransaction t = cash.findById(id).orElse(null);
        if (t == null || !t.isActive() || (sedeScope != null && !sedeScope.equals(t.sedeId)))
            throw DomainException.notFound("IGU-PAG-0004-MSG-0001", "El registro no fue encontrado o ya se encuentra anulado");
        if (CashTransaction.SYSTEM.contains(t.category))
            throw DomainException.conflict("PAG-0409", "Este movimiento nace de una venta, comisión o gasto fijo: anúlalo desde su propio módulo");
        t.status = CashTransaction.ANNULLED;
        return cash.save(t);
    }

    // ---------------- Arqueo / cierre diario (CASH vs digital) ----------------
    public record MethodTotals(String method, BigDecimal inflow, BigDecimal outflow, BigDecimal net) {}
    public record DailySummary(LocalDate date, BigDecimal totalInflow, BigDecimal totalOutflow, BigDecimal net,
                               BigDecimal cashInDrawer, List<MethodTotals> byMethod, int movements) {}

    @Transactional(readOnly = true)
    public DailySummary summary(Long sedeId, LocalDate date) {
        List<CashTransaction> all = cash.findDay(sedeId, date, null).stream().filter(CashTransaction::isActive).toList();
        Map<String, BigDecimal[]> acc = new TreeMap<>();
        for (String m : List.of("CASH", "YAPE", "PLIN", "TRANSFER")) acc.put(m, new BigDecimal[]{Money.zero(), Money.zero()});
        for (CashTransaction t : all) {
            BigDecimal[] a = acc.get(t.paymentMethod);
            if (CashTransaction.INFLOW.equals(t.type)) a[0] = a[0].add(t.amount); else a[1] = a[1].add(t.amount);
        }
        List<MethodTotals> rows = new ArrayList<>();
        BigDecimal in = Money.zero(), out = Money.zero();
        for (var e : acc.entrySet()) {
            rows.add(new MethodTotals(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[0].subtract(e.getValue()[1])));
            in = in.add(e.getValue()[0]);
            out = out.add(e.getValue()[1]);
        }
        BigDecimal drawer = acc.get("CASH")[0].subtract(acc.get("CASH")[1]);
        return new DailySummary(date, in, out, in.subtract(out), drawer, rows, all.size());
    }

    private static String trim(String s) { return s == null ? null : s.trim(); }
}
