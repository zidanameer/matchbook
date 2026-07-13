package io.matchbook.adapters.sim;

import io.matchbook.application.ExchangeProperties;
import io.matchbook.application.ExchangeService;
import io.matchbook.domain.OrderSnapshot;
import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Simulated market participants so the exchange is alive out of the box.
 * Each tick the bot random-walks a fair value per symbol, quotes both sides
 * around it (the market-maker), occasionally fires aggressive market orders
 * (the noise traders), and cancels its stalest quotes to keep the book tidy.
 *
 * <p>Disable with {@code matchbook.simulation.enabled=false} to drive the
 * exchange purely by hand.
 */
@Component
@ConditionalOnProperty(prefix = "matchbook.simulation", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MarketMakerBot {

    private static final int MAX_RESTING_QUOTES = 60;
    private static final double MARKET_ORDER_PROBABILITY = 0.35;

    private final ExchangeService exchange;
    private final Map<String, BotState> states = new HashMap<>();

    public MarketMakerBot(ExchangeService exchange, ExchangeProperties properties) {
        this.exchange = exchange;
        for (ExchangeProperties.Instrument instrument : properties.instruments()) {
            states.put(instrument.symbol(), new BotState(instrument.referenceTicks()));
        }
    }

    /** Seeds each book with a resting ladder so depth is visible immediately. */
    @EventListener(ApplicationReadyEvent.class)
    public void seedBooks() {
        states.forEach((symbol, state) -> {
            for (int levelOffset = 2; levelOffset <= 20; levelOffset += 2) {
                quote(symbol, state, Side.BUY, state.fairValue - levelOffset);
                quote(symbol, state, Side.SELL, state.fairValue + levelOffset);
            }
        });
    }

    @Scheduled(fixedDelay = 350)
    public void tick() {
        states.forEach(this::tickSymbol);
    }

    private void tickSymbol(String symbol, BotState state) {
        ThreadLocalRandom random = ThreadLocalRandom.current();

        // Random-walk the fair value, mean-reverting gently toward the reference price.
        double drift = (state.referenceValue - state.fairValue) * 0.001;
        double shock = random.nextGaussian() * state.fairValue * 0.0006;
        state.fairValue = Math.max(10, state.fairValue + Math.round(drift + shock));

        quote(symbol, state, Side.BUY, state.fairValue - random.nextLong(1, 16));
        quote(symbol, state, Side.SELL, state.fairValue + random.nextLong(1, 16));

        if (random.nextDouble() < MARKET_ORDER_PROBABILITY) {
            Side side = random.nextBoolean() ? Side.BUY : Side.SELL;
            exchange.placeOrder(symbol, side, OrderType.MARKET, 0, random.nextLong(10, 150));
        }

        while (state.restingOrders.size() > MAX_RESTING_QUOTES) {
            exchange.cancelOrder(symbol, state.restingOrders.pollFirst());
        }
    }

    private void quote(String symbol, BotState state, Side side, long price) {
        long quantity = ThreadLocalRandom.current().nextLong(2, 40) * 5;
        OrderSnapshot result = exchange.placeOrder(symbol, side, OrderType.LIMIT, price, quantity);
        if (!result.status().isTerminal()) {
            state.restingOrders.addLast(result.id());
        }
    }

    private static final class BotState {
        final long referenceValue;
        long fairValue;
        final Deque<Long> restingOrders = new ArrayDeque<>();

        BotState(long referenceTicks) {
            this.referenceValue = referenceTicks;
            this.fairValue = referenceTicks;
        }
    }
}
