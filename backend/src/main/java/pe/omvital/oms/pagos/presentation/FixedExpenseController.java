package pe.omvital.oms.pagos.presentation;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.pagos.application.FixedExpenseUseCase;
import pe.omvital.oms.pagos.application.FixedExpenseUseCase.*;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.math.BigDecimal;
import java.time.YearMonth;

/** FixedExpenseController — EDU-0021 [REST - Solo ACT-0001]. */
@RestController
@RequestMapping("/api/payments/fixed-expenses")
@PreAuthorize("hasAuthority('PERM_GASTOS_FIJOS')")
public class FixedExpenseController {
    private final FixedExpenseUseCase uc;

    public FixedExpenseController(FixedExpenseUseCase uc) { this.uc = uc; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage create(@RequestBody ExpenseCmd c, @RequestParam(required = false) Long sedeId) {
        return ApiMessage.of("IGU-PAG-0010-MSG-0002", "Egreso fijo registrado correctamente", uc.create(c, CurrentUser.sedeForWrite(sedeId)));
    }

    @GetMapping
    public ExpensePage month(@RequestParam String month, @RequestParam(required = false) Long sedeId) {
        return uc.month(CurrentUser.sedeForRead(sedeId), YearMonth.parse(month));
    }

    public record UpdateReq(String description, BigDecimal amount) {}

    @PutMapping("/{id}")
    public ApiMessage update(@PathVariable long id, @RequestBody UpdateReq r) {
        return ApiMessage.of("IGU-PAG-0011-MSG-0002", "Egreso fijo actualizado exitosamente", uc.update(id, r.description(), r.amount()));
    }

    @PatchMapping("/{id}/annul")
    public ApiMessage annul(@PathVariable long id) {
        uc.annul(id);
        return ApiMessage.of("IGU-PAG-0011-MSG-0004", "Egreso fijo anulado exitosamente");
    }

    public record DisburseReq(String paymentMethod) {}

    @PostMapping("/{id}/disburse")
    public ApiMessage disburse(@PathVariable long id, @RequestBody(required = false) DisburseReq r) {
        return ApiMessage.of("PAG-FIX-0001", "Desembolso registrado en caja",
                uc.disburse(id, r == null ? null : r.paymentMethod(), CurrentUser.username()));
    }
}
