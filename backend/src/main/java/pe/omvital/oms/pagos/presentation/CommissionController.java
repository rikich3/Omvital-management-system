package pe.omvital.oms.pagos.presentation;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.pagos.application.CommissionUseCase;
import pe.omvital.oms.pagos.application.CommissionUseCase.*;
import pe.omvital.oms.pagos.domain.Referrer;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/** CommissionController — EDU-0005: comisiones y descarga Excel (IGU-PAG-0005..0009). */
@RestController
@RequestMapping("/api/payments")
@PreAuthorize("hasAuthority('PERM_COMISIONES')")
public class CommissionController {
    private final CommissionUseCase uc;

    public CommissionController(CommissionUseCase uc) { this.uc = uc; }

    @GetMapping("/referrers")
    @PreAuthorize("hasAnyAuthority('PERM_COMISIONES','PERM_VENTAS')")
    public List<Referrer> referrers() { return uc.referrers(); }

    @PostMapping("/referrers")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage createReferrer(@RequestBody ReferrerCmd c) {
        return ApiMessage.of("PAG-REF-0001", "Derivador registrado", uc.saveReferrer(null, c));
    }

    @PutMapping("/referrers/{id}")
    public ApiMessage updateReferrer(@PathVariable long id, @RequestBody ReferrerCmd c) {
        return ApiMessage.of("PAG-REF-0002", "Derivador actualizado", uc.saveReferrer(id, c));
    }

    @PostMapping("/commissions")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage create(@RequestBody CommissionCmd c, @RequestParam(required = false) Long sedeId) {
        var r = uc.create(c, CurrentUser.sedeForWrite(sedeId), CurrentUser.username());
        return ApiMessage.of("IGU-PAG-0005-MSG-0002", "Registro de comisión creado exitosamente", r);
    }

    @GetMapping("/commissions")
    public CommissionPage list(@RequestParam String month, @RequestParam(required = false) Long referrerId,
                               @RequestParam(required = false) Long sedeId) {
        return uc.list(CurrentUser.sedeForRead(sedeId), YearMonth.parse(month), referrerId);
    }

    @GetMapping("/commissions/export")
    public void export(@RequestParam String month, @RequestParam(required = false) Long referrerId,
                       @RequestParam(required = false) Long sedeId, HttpServletResponse res) throws IOException {
        YearMonth ym = YearMonth.parse(month);
        var buffer = new java.io.ByteArrayOutputStream();
        uc.export(CurrentUser.sedeForRead(sedeId), ym, referrerId, buffer);
        res.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        res.setHeader("Content-Disposition", "attachment; filename=comisiones-" + ym + ".xlsx");
        res.getOutputStream().write(buffer.toByteArray());
    }

    public record UpdateReq(BigDecimal amount, String status, String paymentMethod) {}

    @PutMapping("/commissions/{id}")
    public ApiMessage update(@PathVariable long id, @RequestBody UpdateReq r) {
        return ApiMessage.of("IGU-PAG-0006-MSG-0003", "Comisión actualizada exitosamente",
                uc.update(id, r.amount(), r.status(), r.paymentMethod(), CurrentUser.username()));
    }

    @PatchMapping("/commissions/{id}/annul")
    public ApiMessage annul(@PathVariable long id) {
        uc.annul(id);
        return ApiMessage.of("IGU-PAG-0006-MSG-0004", "Comisión anulada exitosamente");
    }
}
