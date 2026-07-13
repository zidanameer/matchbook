package io.matchbook.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.List;

/** Listed instruments and their reference prices, from {@code application.yml}. */
@ConfigurationProperties(prefix = "matchbook")
public record ExchangeProperties(List<Instrument> instruments) {

    public record Instrument(String symbol, String name, BigDecimal referencePrice) {

        public long referenceTicks() {
            return Prices.toTicks(referencePrice);
        }
    }
}
