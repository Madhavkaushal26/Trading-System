package com.trading.events;

/**
 * Option price event with Black-Scholes calculated prices.
 */
public class OptionPriceEvent {
    public String eventId;
    public String eventTime;
    public String symbol;
    public String contractId;
    public double spotPrice;
    public double callPrice;
    public double putPrice;
    public double strikePrice;
    public double daysToExpiration;

    public OptionPriceEvent() {
    }

    public OptionPriceEvent(String symbol, double spotPrice, double callPrice, double putPrice) {
        this.symbol = symbol;
        this.spotPrice = spotPrice;
        this.callPrice = callPrice;
        this.putPrice = putPrice;
    }

    @Override
    public String toString() {
        return "OptionPriceEvent{" +
                "symbol='" + symbol + '\'' +
                ", spotPrice=" + spotPrice +
                ", callPrice=" + callPrice +
                ", putPrice=" + putPrice +
                '}';
    }
}
