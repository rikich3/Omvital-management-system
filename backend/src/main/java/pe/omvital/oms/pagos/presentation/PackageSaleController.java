package pe.omvital.oms.pagos.presentation;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.omvital.oms.pagos.application.PackageSaleUseCase;
import pe.omvital.oms.pagos.application.PackageSaleUseCase.*;
import pe.omvital.oms.pagos.domain.PricingPolicy;
import pe.omvital.oms.shared.security.CurrentUser;
import pe.omvital.oms.shared.web.ApiMessage;

import java.math.BigDecimal;

/** PackageSaleController — EDU-0002: ventas, cuotas y deuda por DNI (ENDPOINT-PAG-0001/0006/0007/0008). */
@RestController
@RequestMapping("/api/payments")
@PreAuthorize("hasAuthority('PERM_VENTAS')")
public class PackageSaleController {
    private final PackageSaleUseCase uc;

    public PackageSaleController(PackageSaleUseCase uc) { this.uc = uc; }

    @GetMapping("/package-sales/quote")
    public Quote quote(@RequestParam String dni) { return uc.quote(dni); }

    @GetMapping("/package-sales/simulate")
    public PricingPolicy.Breakdown simulate(@RequestParam BigDecimal basePrice, @RequestParam boolean applyIgv, @RequestParam boolean applyDiscount) {
        return uc.simulate(basePrice, applyIgv, applyDiscount);
    }

    /** ENDPOINT-PAG-0001 */
    @PostMapping("/package-sales")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiMessage create(@RequestBody SaleCmd c, @RequestParam(required = false) Long sedeId) {
        var sale = uc.createSale(c, CurrentUser.sedeForWrite(sedeId), CurrentUser.username());
        return ApiMessage.of("MSG-PAG-0002", "Entrada de dinero y abono inicial calculados y registrados exitosamente", sale);
    }

    /** ENDPOINT-PAG-0006 */
    @GetMapping("/package-sales/history")
    public ApiMessage history(@RequestParam String dni) {
        return ApiMessage.of("MSG-PAG-0004", "Historial de paquetes y deuda obtenido correctamente", uc.history(dni));
    }

    /** ENDPOINT-PAG-0007 — cobro de cuota con deuda dinámica (v02). */
    @PostMapping("/installments/{id}/payments")
    public ApiMessage pay(@PathVariable long id, @RequestBody PayCmd c, @RequestParam(required = false) Long sedeId) {
        var sale = uc.payInstallment(id, c, CurrentUser.sedeForWrite(sedeId), CurrentUser.username());
        return ApiMessage.of("MSG-PAG-0006", "Cuota registrada exitosamente", sale);
    }

    /** ENDPOINT-PAG-0008 — anulación lógica de la venta. */
    @DeleteMapping("/package-sales/{id}")
    public ApiMessage annul(@PathVariable long id) {
        var u = CurrentUser.get();
        uc.annulSale(id, u.allBranches() ? null : u.sedeId());
        return ApiMessage.of("MSG-PAG-0008", "Registro de entrada de dinero anulado exitosamente");
    }
}
