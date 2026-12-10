package pe.omvital.oms.reportes.infrastructure;

import org.springframework.data.repository.Repository;
import pe.omvital.oms.reportes.domain.MonthlyStats;
import pe.omvital.oms.reportes.domain.ReportPorts.ReportRepositoryPort;

/**
 * JpaReportWriteAdp — INSERT-only. Extiende el Repository "vacío" de Spring Data: solo existen los
 * métodos declarados en el puerto (save/exists/find). No hay delete ni update disponibles.
 */
interface JpaReportWriteAdapter extends Repository<MonthlyStats, Long>, ReportRepositoryPort {}
