package io.matchbook.application;

public class UnknownSymbolException extends RuntimeException {

    public UnknownSymbolException(String symbol) {
        super("Unknown symbol: " + symbol);
    }
}
