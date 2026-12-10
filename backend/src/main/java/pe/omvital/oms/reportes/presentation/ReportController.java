package pe.omvital.oms.reportes.presentation;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.reportes.application.ActivityFeed;
import pe.omvital.oms.reportes.application.ReportUseCases;
import pe.omvital.oms.reportes.application.ReportUseCases.*;
import pe.omvital.oms.reportes.domain.MonthlyStats;
import pe.omvital.oms.reportes.domain.ProductionPeakAnalytics;
import pe.omvital.oms.reportes.domain.ReportPorts.CrossSchemaReaderPort;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * MonthlyReportController, ChartAnalyticsController y CustomReportController.
 * JwtAdminOnlyFilter: todo /api/reports/** exige el permiso REPORTES (Gerente General, ACT-0001).
 */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAuthority('PERM_REPORTES')")
public class ReportController {
    private final ReportUseCases uc;
    private final ActivityFeed feed;

    public ReportController(ReportUseCases uc, ActivityFeed feed) {
        this.uc = uc;
        this.feed = feed;
    }

    public record GenerateReq(int year, int month) {}

    @PostMapping("/monthly")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage generate(@RequestBody GenerateReq r) {
        return ApiMessage.of("IGU-REP-0001-MSG-0001", "Reporte mensual administrativo generado correctamente",
                uc.generate(r.year(), r.month(), CurrentUser.username()));
    }

    @GetMapping("/monthly/preview")
    public CrossSchemaReaderPort.MonthAggregate preview(@RequestParam int year, @RequestParam int month) { return uc.preview(year, month); }

    @GetMapping("/monthly")
    public List<MonthlyStats> list() { return uc.list(); }

    @GetMapping("/monthly/{id}")
    public MonthlyStats get(@PathVariable long id) { return uc.get(id); }

    @GetMapping("/monthly/{id}/export")
    public void export(@PathVariable long id, @RequestParam(defaultValue = "xlsx") String format, HttpServletResponse res) throws IOException {
        MonthlyStats s = uc.get(id);
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        uc.export(id, format, buf);
        boolean pdf = "pdf".equalsIgnoreCase(format);
        res.setContentType(pdf ? "application/pdf" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        res.setHeader("Content-Disposition", "attachment; filename=omvital-reporte-" + s.year + "-" + String.format("%02d", s.month) + (pdf ? ".pdf" : ".xlsx"));
        res.getOutputStream().write(buf.toByteArray());
    }

    @GetMapping("/analytics")
    public ProductionPeakAnalytics.Result analytics(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                    @RequestParam(required = false) Long sedeId) {
        return uc.analytics(from, to, CurrentUser.sedeForRead(sedeId));
    }

    @GetMapping("/custom")
    public CustomReport custom(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                               @RequestParam(required = false) Long sedeId) {
        return uc.custom(from, to, CurrentUser.sedeForRead(sedeId));
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard(@RequestParam(required = false) Long sedeId) { return uc.dashboard(CurrentUser.sedeForRead(sedeId)); }

    @GetMapping("/activity")
    public List<ActivityFeed.Item> activity(@RequestParam(required = false) Long sedeId) {
        return feed.recent(CurrentUser.sedeForRead(sedeId), 15);
    }
}
