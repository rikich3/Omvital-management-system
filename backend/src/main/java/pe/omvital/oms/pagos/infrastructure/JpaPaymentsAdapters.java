package pe.omvital.oms.pagos.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.omvital.oms.pagos.domain.*;
import pe.omvital.oms.pagos.domain.PaymentsPorts.*;

import java.time.LocalDate;
import java.util.List;

/** JpaPaymentsAdapter: persistencia ACID en schema pagos. */
final class JpaPaymentsAdapters {
    private JpaPaymentsAdapters() {}
}

interface JpaCashRepository extends JpaRepository<CashTransaction, Long>, CashRepository {
    @Override
    @Query("""
        select t from CashTransaction t
         where (:sedeId is null or t.sedeId = :sedeId)
           and t.transactionDate = :date
           and (:type is null or t.type = :type)
         order by t.createdAt desc
        """)
    List<CashTransaction> findDay(@Param("sedeId") Long sedeId, @Param("date") LocalDate date, @Param("type") String type);
}

interface JpaPatientRefRepository extends JpaRepository<PatientRef, Long>, PatientRefRepository {}

interface JpaReferrerRepository extends JpaRepository<Referrer, Long>, ReferrerRepository {}

interface JpaSaleRepository extends JpaRepository<PackageSale, Long>, SaleRepository {}

interface JpaInstallmentRepository extends JpaRepository<Installment, Long>, InstallmentRepository {
    @Override
    @Query("select i from Installment i where i.status = 'PENDING' and i.dueDate < :today")
    List<Installment> findOverdue(@Param("today") LocalDate today);
}

interface JpaInstallmentPaymentRepository extends JpaRepository<InstallmentPayment, Long>, InstallmentPaymentRepository {}

interface JpaCommissionRepository extends JpaRepository<CommissionRecord, Long>, CommissionRepository {
    @Override
    @Query("""
        select c from CommissionRecord c
         where (:sedeId is null or c.sedeId = :sedeId)
           and c.commissionDate between :from and :to
           and (:referrerId is null or c.referrerId = :referrerId)
         order by c.commissionDate desc, c.id desc
        """)
    List<CommissionRecord> search(@Param("sedeId") Long sedeId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                                  @Param("referrerId") Long referrerId);
}

interface JpaFixedExpenseRepository extends JpaRepository<FixedExpense, Long>, FixedExpenseRepository {
    @Override
    @Query("select f from FixedExpense f where (:sedeId is null or f.sedeId = :sedeId) and f.period = :period order by f.status, f.category")
    List<FixedExpense> findPeriod(@Param("sedeId") Long sedeId, @Param("period") LocalDate period);
}
