package com.trading.events;

/**
 * Trade event generated when orders are matched.
 */
public class TradeEvent {
    public String eventId;
    public String eventTime;
    public String eventType;
    public String execId;
    public String buyOrderId;
    public String sellOrderId;
    public String symbol;
    public double execPrice;
    public int execQty;
    public int buyLeavesQty;
    public int buyCumQty;
    public int sellLeavesQty;
    public int sellCumQty;
    public String matchedAt;

    public TradeEvent() {
    }

    public TradeEvent(String eventId, String execId, String symbol, double execPrice, int execQty) {
        this.eventId = eventId;
        this.execId = execId;
        this.symbol = symbol;
        this.execPrice = execPrice;
        this.execQty = execQty;
    }

    @Override
    public String toString() {
        return "TradeEvent{" +
                "execId='" + execId + '\'' +
                ", symbol='" + symbol + '\'' +
                ", execQty=" + execQty +
                ", execPrice=" + execPrice +
                '}';
    }
}
