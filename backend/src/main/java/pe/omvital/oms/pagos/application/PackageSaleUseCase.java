package pe.omvital.oms.pagos.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.omvital.oms.pagos.domain.*;
import pe.omvital.oms.pagos.domain.PaymentsPorts.*;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.domain.DomainException;
import pe.omvital.oms.shared.domain.Money;
import pe.omvital.oms.shared.events.DomainEventPublisher;
import pe.omvital.oms.shared.events.OmsEvents;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * PackageSale & InstallmentUC (EDU-0002): ESP-PAG-0005..0008 y la secuencia esencial de Pagos.
 * Toda la venta (paquete + cuotas + caja + abono + comisión + habilitación clínica) es UNA transacción ACID.
 */
@Service
@Transactional
public class PackageSaleUseCase {
    private final SaleRepository sales;
    private final InstallmentRepository installments;
    private final InstallmentPaymentRepository payments;
    private final CashRepository cash;
    private final PatientRefRepository patients;
    private final ReferrerRepository referrers;
    private final CommissionRepository commissions;
    private final ClinicalPort clinical;
    private final PricingPolicy pricing;
    private final DomainEventPublisher events;

    public PackageSaleUseCase(SaleRepository sales, InstallmentRepository installments, InstallmentPaymentRepository payments,
                              CashRepository cash, PatientRefRepository patients, ReferrerRepository referrers,
                              CommissionRepository commissions, ClinicalPort clinical, PricingPolicy pricing, DomainEventPublisher events) {
        this.sales = sales;
        this.installments = installments;
        this.payments = payments;
        this.cash = cash;
        this.patients = patients;
        this.referrers = referrers;
        this.commissions = commissions;
        this.clinical = clinical;
        this.pricing = pricing;
        this.events = events;
    }

    // ------------------------------------------------------------ Cotización previa
    public record Quote(ClinicalPort.Patient patient, boolean evaluatedToday, BigDecimal igvRate, BigDecimal sameDayDiscount,
                        BigDecimal minInitialPayment, BigDecimal currentDebt) {}

    @Transactional(readOnly = true)
    public Quote quote(String dni) {
        ClinicalPort.Patient p = patientByDni(dni);
        return new Quote(p, clinical.hasEvaluationToday(p.id()), pricing.igvRate(), pricing.sameDayDiscount(),
                pricing.minInitialPayment(), debtOf(p.id()));
    }

    public PricingPolicy.Breakdown simulate(BigDecimal base, boolean igv, boolean discount) { return pricing.price(base, igv, discount); }

    // ------------------------------------------------------------ Flujo 1: venta con abono inicial
    public record SaleCmd(String patientDni, String packageName, Integer sessions, BigDecimal basePrice, BigDecimal initialPayment,
                          String paymentMethod, Boolean applyIgv, Boolean applyDiscount, Boolean informedConsentSigned,
                          Long referrerId, Integer remainingInstallments, LocalDate firstDueDate) {}

    public SaleView createSale(SaleCmd c, long sedeId, String by) {
        if (c.patientDni() == null || c.basePrice() == null || c.initialPayment() == null)
            throw DomainException.badRequest("PAG-0400", "Estructura de datos inválida");
        if (c.paymentMethod() == null || !CashTransaction.METHODS.contains(c.paymentMethod()))
            throw DomainException.badRequest("PAG-0401", "Selecciona el método de pago del abono");
        if (!Boolean.TRUE.equals(c.informedConsentSigned()))
            throw DomainException.badRequest("PAG-0402", "El consentimiento informado firmado es obligatorio para vender el paquete");
        ClinicalPort.Patient p = patientByDni(c.patientDni());
        boolean wantsDiscount = Boolean.TRUE.equals(c.applyDiscount());
        if (wantsDiscount && !clinical.hasEvaluationToday(p.id()))
            throw DomainException.badRequest("PAG-0403", "El descuento de S/ " + Money.of(pricing.sameDayDiscount()) + " solo aplica si el paciente fue evaluado hoy");
        PricingPolicy.Breakdown b = pricing.price(c.basePrice(), !Boolean.FALSE.equals(c.applyIgv()), wantsDiscount);
        BigDecimal initial = Money.of(c.initialPayment());
        pricing.validateInitialPayment(initial, b.total());
        Referrer ref = null;
        if (c.referrerId() != null) {
            ref = referrers.findById(c.referrerId()).filter(r -> r.active)
                    .orElseThrow(() -> DomainException.badRequest("PAG-0404", "El derivador seleccionado no existe o está inactivo"));
        }

        LocalDate today = Clock.today();
        PatientRef pr = patients.findByExternalPatientId(p.id()).orElseGet(() -> {
            PatientRef n = new PatientRef();
            n.externalPatientId = p.id();
            n.idNumber = p.dni();
            n.fullName = p.fullName();
            return patients.save(n);
        });

        PackageSale s = new PackageSale();
        s.patientId = pr.id;
        s.sedeId = sedeId;
        s.referrerId = ref == null ? null : ref.id;
        s.packageName = c.packageName() == null || c.packageName().isBlank() ? "Paquete de rehabilitación" : c.packageName().trim();
        s.sessions = c.sessions() == null ? 10 : c.sessions();
        s.saleDate = today;
        s.basePrice = b.base();
        s.igvAmount = b.igv();
        s.discountAmount = b.discount();
        s.total = b.total();
        s.informedConsentSigned = true;
        s.createdBy = by;
        s.status = initial.compareTo(b.total()) == 0 ? PackageSale.PAID : PackageSale.PENDING;
        s = sales.save(s);

        // Cuota 1 = abono inicial (pagado). El saldo se divide en N cuotas mensuales.
        CashTransaction tx = cash.save(CashTransaction.of(CashTransaction.INFLOW, sedeId, initial, c.paymentMethod(), "ABONO_INICIAL",
                "Abono inicial · " + s.packageName + " · " + p.fullName(), today, by));
        Installment first = new Installment();
        first.saleId = s.id;
        first.number = 1;
        first.amount = initial;
        first.paidAmount = initial;
        first.dueDate = today;
        first.initialPayment = true;
        first.status = Installment.PAID;
        first = installments.save(first);
        recordPayment(first.id, tx, initial, today);

        BigDecimal remaining = b.total().subtract(initial);
        if (remaining.signum() > 0) {
            int n = Math.max(1, Math.min(6, c.remainingInstallments() == null ? 1 : c.remainingInstallments()));
            LocalDate due = c.firstDueDate() != null ? c.firstDueDate() : today.plusDays(30);
            if (due.isBefore(today)) throw DomainException.badRequest("PAG-0405", "La primera fecha de vencimiento no puede estar en el pasado");
            BigDecimal part = remaining.divide(BigDecimal.valueOf(n), 2, RoundingMode.DOWN);
            for (int i = 0; i < n; i++) {
                Installment inst = new Installment();
                inst.saleId = s.id;
                inst.number = i + 2;
                inst.amount = i == n - 1 ? remaining.subtract(part.multiply(BigDecimal.valueOf(n - 1))) : part;
                inst.dueDate = due.plusMonths(i);
                installments.save(inst);
            }
        }

        if (ref != null) {
            CommissionRecord cr = new CommissionRecord();
            cr.referrerId = ref.id;
            cr.saleId = s.id;
            cr.sedeId = sedeId;
            cr.amount = ref.defaultCommissionAmount;
            cr.commissionDate = today;
            commissions.save(cr);
        }

        clinical.notifyPackagePaid(p.id(), s.id);
        events.publish(new OmsEvents.PackageSaleCompleted(s.id, sedeId, p.fullName(), s.total, initial, by, Clock.now()));
        return view(s, pr);
    }

    // ------------------------------------------------------------ Flujo 2: deuda dinámica (ESP-PAG-0006)
    public record PaymentView(long id, BigDecimal amount, LocalDate date, String method) {}
    public record InstallmentView(long id, int number, BigDecimal amount, BigDecimal paidAmount, BigDecimal remaining,
                                  LocalDate dueDate, boolean initialPayment, String status, boolean overdue, List<PaymentView> payments) {}
    public record SaleView(long id, long patientId, String patientName, String patientDni, long sedeId, String packageName, int sessions,
                           LocalDate saleDate, BigDecimal basePrice, BigDecimal igvAmount, BigDecimal discountAmount, BigDecimal total,
                           BigDecimal paid, BigDecimal balance, String status, Long referrerId, String createdBy,
                           List<InstallmentView> installments) {}
    public record History(ClinicalPort.Patient patient, BigDecimal totalDebt, List<SaleView> sales) {}

    @Transactional(readOnly = true)
    public History history(String dni) {
        if (dni == null || !dni.matches("\\d{8}")) throw DomainException.badRequest("PAG-0400", "Estructura de datos inválida");
        ClinicalPort.Patient p = clinical.findByDni(dni).orElseThrow(() -> DomainException.notFound("MSG-PAG-0003", "Paciente no encontrado"));
        Optional<PatientRef> pr = patients.findByExternalPatientId(p.id());
        if (pr.isEmpty()) return new History(p, Money.zero(), List.of());
        List<SaleView> list = sales.findByPatientIdOrderBySaleDateDescIdDesc(pr.get().id).stream().map(s -> view(s, pr.get())).toList();
        BigDecimal debt = list.stream().filter(s -> !PackageSale.ANNULLED.equals(s.status())).map(SaleView::balance).reduce(Money.zero(), BigDecimal::add);
        return new History(p, debt, list);
    }

    private BigDecimal debtOf(long clinicalPatientId) {
        return patients.findByExternalPatientId(clinicalPatientId).map(pr ->
                sales.findByPatientIdOrderBySaleDateDescIdDesc(pr.id).stream().filter(s -> !PackageSale.ANNULLED.equals(s.status))
                        .map(s -> view(s, pr).balance()).reduce(Money.zero(), BigDecimal::add)).orElse(Money.zero());
    }

    // ------------------------------------------------------------ Cobro de cuota (ESP-PAG-0007)
    public record PayCmd(BigDecimal amount, String paymentMethod) {}

    public SaleView payInstallment(long installmentId, PayCmd c, long sedeId, String by) {
        if (c.amount() == null || c.amount().signum() <= 0) throw DomainException.badRequest("PAG-0400", "Estructura de datos inválida");
        if (c.paymentMethod() == null || !CashTransaction.METHODS.contains(c.paymentMethod()))
            throw DomainException.badRequest("PAG-0401", "Selecciona el método de pago");
        Installment target = installments.findById(installmentId).orElse(null);
        PackageSale s = target == null ? null : sales.findById(target.saleId).orElse(null);
        if (s == null || !PackageSale.PENDING.equals(s.status))
            throw DomainException.notFound("MSG-PAG-0005", "Venta no encontrada o deuda previamente cancelada");
        List<Installment> pending = installments.findBySaleIdOrderByNumberAsc(s.id).stream()
                .filter(i -> Installment.PENDING.equals(i.status)).toList();
        BigDecimal balance = pending.stream().map(Installment::remaining).reduce(Money.zero(), BigDecimal::add);
        BigDecimal amount = Money.of(c.amount());
        if (amount.compareTo(balance) > 0)
            throw DomainException.badRequest("PAG-0406", "El monto supera el saldo pendiente (S/ " + balance + ")");

        PatientRef pr = patients.findById(s.patientId).orElseThrow();
        LocalDate today = Clock.today();
        CashTransaction tx = cash.save(CashTransaction.of(CashTransaction.INFLOW, sedeId, amount, c.paymentMethod(), "CUOTA",
                "Cuota · " + s.packageName + " · " + pr.fullName, today, by));
        // Se aplica primero a la cuota elegida y el excedente a las siguientes, en orden.
        List<Installment> order = new ArrayList<>();
        if (Installment.PENDING.equals(target.status)) order.add(target);
        pending.stream().filter(i -> !i.id.equals(target.id)).forEach(order::add);
        BigDecimal left = amount;
        for (Installment i : order) {
            if (left.signum() <= 0) break;
            BigDecimal take = left.min(i.remaining());
            i.paidAmount = i.paidAmount.add(take);
            if (i.remaining().signum() == 0) i.status = Installment.PAID;
            installments.save(i);
            recordPayment(i.id, tx, take, today);
            left = left.subtract(take);
        }
        BigDecimal newBalance = balance.subtract(amount);
        if (newBalance.signum() == 0) {
            s.status = PackageSale.PAID;
            sales.save(s);
        }
        // Regulariza: si ya no quedan cuotas vencidas, se liberan las citas bloqueadas.
        boolean stillOverdue = installments.findBySaleIdOrderByNumberAsc(s.id).stream().anyMatch(i -> i.isOverdue(today));
        if (!stillOverdue) clinical.unblockAppointments(pr.externalPatientId);
        events.publish(new OmsEvents.InstallmentCollected(s.id, s.sedeId, pr.fullName, amount, newBalance, by, Clock.now()));
        return view(s, pr);
    }

    // ------------------------------------------------------------ Anulación (ESP-PAG-0008)
    public void annulSale(long saleId, Long sedeScope) {
        PackageSale s = sales.findById(saleId).orElse(null);
        if (s == null || PackageSale.ANNULLED.equals(s.status) || (sedeScope != null && !sedeScope.equals(s.sedeId)))
            throw DomainException.notFound("MSG-PAG-0007", "Venta no encontrada o previamente anulada");
        s.status = PackageSale.ANNULLED;
        sales.save(s);
        List<Installment> insts = installments.findBySaleIdOrderByNumberAsc(s.id);
        Set<Long> txIds = new HashSet<>();
        payments.findByInstallmentIdIn(insts.stream().map(i -> i.id).toList()).forEach(p -> txIds.add(p.cashTransactionId));
        for (Installment i : insts) { i.status = Installment.ANNULLED; installments.save(i); }
        for (Long id : txIds) cash.findById(id).ifPresent(t -> { t.status = CashTransaction.ANNULLED; cash.save(t); });
        for (CommissionRecord cr : commissions.findBySaleId(s.id)) {
            if (CommissionRecord.PENDING.equals(cr.status)) { cr.status = CommissionRecord.ANNULLED; commissions.save(cr); }
        }
        PatientRef pr = patients.findById(s.patientId).orElseThrow();
        if (sales.countByPatientIdAndStatusNot(pr.id, PackageSale.ANNULLED) == 0) clinical.disableTreatment(pr.externalPatientId);
        else if (installments.findOverdue(Clock.today()).stream().noneMatch(i -> belongsTo(i, pr.id))) clinical.unblockAppointments(pr.externalPatientId);
    }

    private boolean belongsTo(Installment i, long patientRefId) {
        return sales.findById(i.saleId).map(s -> s.patientId == patientRefId && !PackageSale.ANNULLED.equals(s.status)).orElse(false);
    }

    // ------------------------------------------------------------ Bloqueo por deuda vencida
    public int blockOverdueDebtors() {
        Set<Long> blocked = new HashSet<>();
        for (Installment i : installments.findOverdue(Clock.today())) {
            sales.findById(i.saleId).filter(s -> PackageSale.PENDING.equals(s.status))
                    .flatMap(s -> patients.findById(s.patientId))
                    .ifPresent(pr -> { if (blocked.add(pr.externalPatientId)) clinical.blockForDebt(pr.externalPatientId); });
        }
        return blocked.size();
    }

    // ------------------------------------------------------------ helpers
    private void recordPayment(long installmentId, CashTransaction tx, BigDecimal amount, LocalDate date) {
        InstallmentPayment ip = new InstallmentPayment();
        ip.installmentId = installmentId;
        ip.cashTransactionId = tx.id;
        ip.amount = amount;
        ip.paymentDate = date;
        ip.paymentMethod = tx.paymentMethod;
        payments.save(ip);
    }

    private ClinicalPort.Patient patientByDni(String dni) {
        if (dni == null || !dni.matches("\\d{8}")) throw DomainException.badRequest("PAG-0400", "Estructura de datos inválida: el DNI debe tener 8 dígitos");
        return clinical.findByDni(dni).orElseThrow(() -> DomainException.badRequest("MSG-PAG-0001", "El DNI ingresado no pertenece a un paciente registrado"));
    }

    private SaleView view(PackageSale s, PatientRef pr) {
        List<Installment> insts = installments.findBySaleIdOrderByNumberAsc(s.id);
        Map<Long, List<PaymentView>> pays = new HashMap<>();
        payments.findByInstallmentIdIn(insts.stream().map(i -> i.id).toList()).forEach(p ->
                pays.computeIfAbsent(p.installmentId, k -> new ArrayList<>()).add(new PaymentView(p.id, p.amount, p.paymentDate, p.paymentMethod)));
        LocalDate today = Clock.today();
        List<InstallmentView> iv = insts.stream().map(i -> new InstallmentView(i.id, i.number, i.amount, i.paidAmount, i.remaining(),
                i.dueDate, i.initialPayment, i.status, i.isOverdue(today), pays.getOrDefault(i.id, List.of()))).toList();
        BigDecimal paid = insts.stream().filter(i -> !Installment.ANNULLED.equals(i.status)).map(i -> i.paidAmount).reduce(Money.zero(), BigDecimal::add);
        BigDecimal balance = PackageSale.ANNULLED.equals(s.status) ? Money.zero() : s.total.subtract(paid); // al vuelo: total - SUM(pagado)
        return new SaleView(s.id, pr.externalPatientId, pr.fullName, pr.idNumber, s.sedeId, s.packageName, s.sessions, s.saleDate,
                s.basePrice, s.igvAmount, s.discountAmount, s.total, paid, balance, s.status, s.referrerId, s.createdBy, iv);
    }
}
