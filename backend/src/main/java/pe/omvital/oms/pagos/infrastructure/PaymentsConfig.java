package pe.omvital.oms.pagos.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.omvital.oms.pagos.domain.PricingPolicy;

import java.math.BigDecimal;

@Configuration
class PaymentsConfig {
    @Bean
    PricingPolicy pricingPolicy(@Value("${oms.rules.igv-rate}") BigDecimal igv,
                                @Value("${oms.rules.same-day-eval-discount}") BigDecimal discount,
                                @Value("${oms.rules.min-initial-payment}") BigDecimal minInitial) {
        return new PricingPolicy(igv, discount, minInitial);
    }
}
