package com.trading.events;

/**
 * Execution report event sent to clients.
 * Represents the result of an order or trade.
 */
public class ExecutionReportEvent {
    public String eventId;
    public String eventTime;
    public String clOrdId;
    public String orderId;
    public String execId;
    public String symbol;
    public String side;
    public int cumQty;
    public int leavesQty;
    public int lastQty;
    public double lastPx;
    public String execType; // '0'=NEW, '1'=PARTIAL, '2'=FILL, '4'=CANCEL, '5'=REPLACE, '8'=REJECT

    public ExecutionReportEvent() {
    }

    public ExecutionReportEvent(String clOrdId, String execType) {
        this.clOrdId = clOrdId;
        this.execType = execType;
    }

    @Override
    public String toString() {
        return "ExecutionReportEvent{" +
                "clOrdId='" + clOrdId + '\'' +
                ", execType='" + execType + '\'' +
                ", cumQty=" + cumQty +
                ", leavesQty=" + leavesQty +
                '}';
    }
}
