package pe.omvital.oms.pagos.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.pagos.domain.*;
import pe.omvital.oms.pagos.domain.PaymentsPorts.*;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.domain.Money;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** CommissionManagementUC (EDU-0005): ESP-PAG-0009..0012 + derivadores. Pagar una comisión = salida de caja. */
@Service
@Transactional
public class CommissionUseCase {
    private final CommissionRepository commissions;
    private final ReferrerRepository referrers;
    private final CashRepository cash;
    private final SaleRepository sales;
    private final PatientRefRepository patients;
    private final CommissionExportPort exporter;

    public CommissionUseCase(CommissionRepository commissions, ReferrerRepository referrers, CashRepository cash,
                             SaleRepository sales, PatientRefRepository patients, CommissionExportPort exporter) {
        this.commissions = commissions;
        this.referrers = referrers;
        this.cash = cash;
        this.sales = sales;
        this.patients = patients;
        this.exporter = exporter;
    }

    // ---------------- Derivadores ----------------
    public record ReferrerCmd(String name, String type, String paymentInfo, BigDecimal defaultCommissionAmount, Boolean active) {}

    @Transactional(readOnly = true)
    public List<Referrer> referrers() { return referrers.findAllByOrderByActiveDescNameAsc(); }

    public Referrer saveReferrer(Long id, ReferrerCmd c) {
        if (c.name() == null || c.name().isBlank() || c.type() == null || !Set.of("PROMOTOR", "MEDICO").contains(c.type()))
            throw DomainException.badRequest("PAG-0410", "Nombre y tipo (promotor o médico) son obligatorios");
        if (!Money.positive(c.defaultCommissionAmount())) throw DomainException.badRequest("PAG-0411", "La comisión por defecto debe ser mayor a cero");
        Referrer r = id == null ? new Referrer() : referrers.findById(id).orElseThrow(() -> DomainException.notFound("PAG-0404", "Derivador no encontrado"));
        r.name = c.name().trim();
        r.type = c.type();
        r.paymentInfo = c.paymentInfo();
        r.defaultCommissionAmount = Money.of(c.defaultCommissionAmount());
        if (c.active() != null) r.active = c.active();
        return referrers.save(r);
    }

    // ---------------- Comisiones ----------------
    public record CommissionCmd(Long referrerId, BigDecimal amount, String status, String paymentMethod, Long saleId) {}
    public record CommissionRow(long id, long referrerId, String referrerName, String referrerType, String paymentInfo, Long saleId,
                                String patientName, long sedeId, BigDecimal amount, LocalDate date, String status, Long cashTransactionId) {}
    public record CommissionPage(List<CommissionRow> rows, BigDecimal totalPending, BigDecimal totalPaid) {}

    /** ESP-PAG-0009 */
    public CommissionRow create(CommissionCmd c, long sedeId, String by) {
        if (c.referrerId() == null || c.amount() == null || c.amount().signum() <= 0)
            throw DomainException.badRequest("IGU-PAG-0005-MSG-0001", "Faltan datos obligatorios o el monto ingresado es inválido");
        Referrer r = referrers.findById(c.referrerId()).filter(x -> x.active)
                .orElseThrow(() -> DomainException.badRequest("IGU-PAG-0005-MSG-0001", "El derivador no existe o está inactivo"));
        CommissionRecord cr = new CommissionRecord();
        cr.referrerId = r.id;
        cr.saleId = c.saleId();
        cr.sedeId = sedeId;
        cr.amount = Money.of(c.amount());
        cr.commissionDate = Clock.today();
        cr = commissions.save(cr);
        if (CommissionRecord.PAID.equals(c.status())) pay(cr, r, c.paymentMethod(), by);
        return row(cr);
    }

    /** ESP-PAG-0010 */
    @Transactional(readOnly = true)
    public CommissionPage list(Long sedeId, YearMonth month, Long referrerId) {
        List<CommissionRow> rows = commissions.search(sedeId, month.atDay(1), month.atEndOfMonth(), referrerId).stream().map(this::row).toList();
        BigDecimal pending = rows.stream().filter(r -> CommissionRecord.PENDING.equals(r.status())).map(CommissionRow::amount).reduce(Money.zero(), BigDecimal::add);
        BigDecimal paid = rows.stream().filter(r -> CommissionRecord.PAID.equals(r.status())).map(CommissionRow::amount).reduce(Money.zero(), BigDecimal::add);
        return new CommissionPage(rows, pending, paid);
    }

    @Transactional(readOnly = true)
    public void export(Long sedeId, YearMonth month, Long referrerId, OutputStream out) {
        List<CommissionRow> rows = list(sedeId, month, referrerId).rows();
        if (rows.isEmpty()) throw DomainException.notFound("IGU-PAG-0006-MSG-0001", "No se encontraron comisiones en el periodo seleccionado");
        List<CommissionExportPort.Line> lines = rows.stream().map(r -> new CommissionExportPort.Line(r.date(), r.referrerName(),
                "MEDICO".equals(r.referrerType()) ? "Médico" : "Promotor", r.paymentInfo(), r.patientName(), r.amount(), label(r.status()))).toList();
        exporter.write("Comisiones OmVital · " + month, lines, out);
    }

    /** ESP-PAG-0011: actualizar estado o monto (tras confirmación en IGU-PAG-0008). */
    public CommissionRow update(long id, BigDecimal amount, String status, String paymentMethod, String by) {
        if (amount == null || amount.signum() <= 0) throw DomainException.badRequest("IGU-PAG-0007-MSG-0001", "Datos inválidos");
        if (!Set.of(CommissionRecord.PENDING, CommissionRecord.PAID).contains(status))
            throw DomainException.badRequest("IGU-PAG-0007-MSG-0001", "Estado inválido");
        CommissionRecord cr = commissions.findById(id).filter(x -> !CommissionRecord.ANNULLED.equals(x.status))
                .orElseThrow(() -> DomainException.notFound("PAG-0404", "Comisión no encontrada o anulada"));
        Referrer r = referrers.findById(cr.referrerId).orElseThrow();
        boolean amountChanged = Money.of(amount).compareTo(cr.amount) != 0;
        if (CommissionRecord.PAID.equals(cr.status) && (amountChanged || CommissionRecord.PENDING.equals(status))) reverseCash(cr);
        cr.amount = Money.of(amount);
        cr.status = CommissionRecord.PENDING;
        if (CommissionRecord.PAID.equals(status)) pay(cr, r, paymentMethod, by);
        return row(commissions.save(cr));
    }

    /** ESP-PAG-0012: borrado lógico. */
    public void annul(long id) {
        CommissionRecord cr = commissions.findById(id).orElse(null);
        if (cr == null || CommissionRecord.ANNULLED.equals(cr.status))
            throw DomainException.badRequest("IGU-PAG-0009-MSG-0001", "La comisión ya fue anulada previamente");
        reverseCash(cr);
        cr.status = CommissionRecord.ANNULLED;
        commissions.save(cr);
    }

    private void pay(CommissionRecord cr, Referrer r, String method, String by) {
        String m = method == null ? "YAPE" : method;
        if (!CashTransaction.METHODS.contains(m)) throw DomainException.badRequest("PAG-0401", "Método de pago inválido");
        CashTransaction tx = cash.save(CashTransaction.of(CashTransaction.OUTFLOW, cr.sedeId, cr.amount, m, "COMISION",
                "Comisión " + ("MEDICO".equals(r.type) ? "Dr(a). " : "") + r.name, Clock.today(), by));
        cr.cashTransactionId = tx.id;
        cr.status = CommissionRecord.PAID;
        commissions.save(cr);
    }

    private void reverseCash(CommissionRecord cr) {
        if (cr.cashTransactionId != null) {
            cash.findById(cr.cashTransactionId).ifPresent(t -> { t.status = CashTransaction.ANNULLED; cash.save(t); });
            cr.cashTransactionId = null;
        }
    }

    private CommissionRow row(CommissionRecord c) {
        Referrer r = referrers.findById(c.referrerId).orElseThrow();
        String patient = c.saleId == null ? null : sales.findById(c.saleId).flatMap(s -> patients.findById(s.patientId)).map(p -> p.fullName).orElse(null);
        return new CommissionRow(c.id, r.id, r.name, r.type, r.paymentInfo, c.saleId, patient, c.sedeId, c.amount, c.commissionDate,
                c.status, c.cashTransactionId);
    }

    private static String label(String s) {
        return switch (s) { case CommissionRecord.PAID -> "Pagado"; case CommissionRecord.ANNULLED -> "Anulado"; default -> "Pendiente"; };
    }
}
