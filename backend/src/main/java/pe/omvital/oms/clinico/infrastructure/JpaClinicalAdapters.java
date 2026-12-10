package pe.omvital.oms.clinico.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.omvital.oms.clinico.domain.*;
import pe.omvital.oms.clinico.domain.ClinicalRepositories.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Adaptadores secundarios: Spring Data JPA implementa los puertos del dominio clínico (schema: clinico). */
final class JpaClinicalAdapters {
    private JpaClinicalAdapters() {}
}

interface JpaPacienteRepository extends JpaRepository<Paciente, Long>, PacienteRepository {
    @Override
    @Query("""
        select p from Paciente p
         where (:branchId is null or p.branchId = :branchId)
           and (:q is null or lower(concat(p.firstName, ' ', p.lastName)) like lower(concat('%', cast(:q as string), '%'))
                or p.dni like concat(cast(:q as string), '%'))
         order by p.createdAt desc
        """)
    List<Paciente> search(@Param("branchId") Long branchId, @Param("q") String q);
}

interface JpaEvaluacionRepository extends JpaRepository<Evaluacion, Long>, EvaluacionRepository {}

interface JpaCitaRepository extends JpaRepository<Cita, Long>, CitaRepository {
    @Override
    @Query("""
        select c from Cita c
         where (:branchId is null or c.branchId = :branchId)
           and c.startsAt >= :from and c.startsAt < :to
         order by c.startsAt
        """)
    List<Cita> findAgenda(@Param("branchId") Long branchId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}

interface JpaSesionRepository extends JpaRepository<SesionTratamiento, Long>, SesionRepository {}

interface JpaTherapistBlockRepository extends JpaRepository<TherapistBlock, Long>, TherapistBlockRepository {
    @Override
    @Query("select b from TherapistBlock b where b.active = true and b.startDate <= :to and b.endDate >= :from")
    List<TherapistBlock> findActiveBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
