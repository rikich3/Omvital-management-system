package pe.omvital.oms.pagos.presentation;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.pagos.application.CashManagementUseCase;
import pe.omvital.oms.pagos.application.CashManagementUseCase.*;
import pe.omvital.oms.pagos.domain.CashTransaction;
import pe.omvital.oms.shared.domain.Clock;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.time.LocalDate;
import java.util.List;

/** CashTransactionCtrl — EDU-0001: ingresos/egresos y arqueo Efectivo/Yape. */
@RestController
@RequestMapping("/api/payments/cash")
@PreAuthorize("hasAuthority('PERM_CAJA')")
public class CashTransactionController {
    private final CashManagementUseCase uc;

    public CashTransactionController(CashManagementUseCase uc) { this.uc = uc; }

    @PostMapping("/outflows")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage outflow(@RequestBody MovementCmd c, @RequestParam(required = false) Long sedeId) {
        var t = uc.registerOutflow(c, CurrentUser.sedeForWrite(sedeId), CurrentUser.username());
        return ApiMessage.of("IGU-PAG-0001-MSG-0001", "Salida de dinero registrada correctamente", t);
    }

    @PostMapping("/inflows")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage inflow(@RequestBody MovementCmd c, @RequestParam(required = false) Long sedeId) {
        var t = uc.registerInflow(c, CurrentUser.sedeForWrite(sedeId), CurrentUser.username());
        return ApiMessage.of("PAG-CASH-0001", "Ingreso registrado correctamente", t);
    }

    @GetMapping
    public List<CashTransaction> day(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                     @RequestParam(required = false) String type, @RequestParam(required = false) Long sedeId) {
        return uc.day(CurrentUser.sedeForRead(sedeId), date == null ? Clock.today() : date, type);
    }

    @GetMapping("/summary")
    public DailySummary summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                @RequestParam(required = false) Long sedeId) {
        return uc.summary(CurrentUser.sedeForRead(sedeId), date == null ? Clock.today() : date);
    }

    @PatchMapping("/{id}/annul")
    public ApiMessage annul(@PathVariable long id) {
        var u = CurrentUser.get();
        uc.annul(id, u.allBranches() ? null : u.sedeId());
        return ApiMessage.of("IGU-REP-0004-MSG-0003", "Egreso operativo anulado correctamente");
    }
}
