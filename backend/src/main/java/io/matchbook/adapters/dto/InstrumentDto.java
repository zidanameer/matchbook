package io.matchbook.adapters.dto;

import io.matchbook.application.ExchangeProperties;

import java.math.BigDecimal;

public record InstrumentDto(String symbol, String name, BigDecimal referencePrice) {

    public static InstrumentDto from(ExchangeProperties.Instrument instrument) {
        return new InstrumentDto(instrument.symbol(), instrument.name(), instrument.referencePrice());
    }
}
