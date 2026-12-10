package pe.omvital.oms.pagos.domain;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Puertos de salida del módulo Pagos (persistencia, módulo clínico, exportación). */
public final class PaymentsPorts {
    private PaymentsPorts() {}

    public interface CashRepository {
        CashTransaction save(CashTransaction t);
        Optional<CashTransaction> findById(Long id);
        List<CashTransaction> findDay(Long sedeId, LocalDate date, String type);
    }

    public interface PatientRefRepository {
        PatientRef save(PatientRef p);
        Optional<PatientRef> findById(Long id);
        Optional<PatientRef> findByExternalPatientId(Long externalId);
    }

    public interface ReferrerRepository {
        Referrer save(Referrer r);
        Optional<Referrer> findById(Long id);
        List<Referrer> findAllByOrderByActiveDescNameAsc();
    }

    public interface SaleRepository {
        PackageSale save(PackageSale s);
        Optional<PackageSale> findById(Long id);
        List<PackageSale> findByPatientIdOrderBySaleDateDescIdDesc(Long patientId);
        long countByPatientIdAndStatusNot(Long patientId, String status);
    }

    public interface InstallmentRepository {
        Installment save(Installment i);
        Optional<Installment> findById(Long id);
        List<Installment> findBySaleIdOrderByNumberAsc(Long saleId);
        List<Installment> findOverdue(LocalDate today);
    }

    public interface InstallmentPaymentRepository {
        InstallmentPayment save(InstallmentPayment p);
        List<InstallmentPayment> findByInstallmentIdIn(List<Long> ids);
    }

    public interface CommissionRepository {
        CommissionRecord save(CommissionRecord c);
        Optional<CommissionRecord> findById(Long id);
        List<CommissionRecord> search(Long sedeId, LocalDate from, LocalDate to, Long referrerId);
        List<CommissionRecord> findBySaleId(Long saleId);
    }

    public interface FixedExpenseRepository {
        FixedExpense save(FixedExpense f);
        Optional<FixedExpense> findById(Long id);
        List<FixedExpense> findPeriod(Long sedeId, LocalDate period);
    }

    /** PatientQueryPort + ClinicalNotificationPort del diagrama C3, unificados. */
    public interface ClinicalPort {
        record Patient(long id, String dni, String fullName, long branchId, boolean enabled, boolean debtBlock) {}
        Optional<Patient> findByDni(String dni);
        Optional<Patient> findById(long id);
        boolean hasEvaluationToday(long patientId);
        void notifyPackagePaid(long patientId, long saleId);
        void blockForDebt(long patientId);
        void unblockAppointments(long patientId);
        void disableTreatment(long patientId);
    }

    /** CommissionExportPort: genera el .xlsx de cuadre contable. */
    public interface CommissionExportPort {
        record Line(LocalDate date, String referrer, String type, String paymentInfo, String patient, BigDecimal amount, String status) {}
        void write(String title, List<Line> lines, OutputStream out);
    }
}
