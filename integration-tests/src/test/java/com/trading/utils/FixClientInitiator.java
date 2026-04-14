package com.trading.utils;

import quickfix.field.OrdType;
import quickfix.field.Side;

/**
 * Simplified mock FIX Initiator for testing.
 * In production, this would send actual FIX messages.
 * For now, it generates test order IDs to simulate order workflow.
 */
public class FixClientInitiator {

    private final String senderCompId;
    private final String targetCompId;
    private final int port;

    public FixClientInitiator(String senderCompId, String targetCompId, int port) {
        this.senderCompId = senderCompId;
        this.targetCompId = targetCompId;
        this.port = port;
    }

    /**
     * Start the FIX initiator.
     */
    public void start() throws Exception {
        System.out.println("[FIX] Initiator starting: " + senderCompId + " → " + targetCompId + ":" + port);
        Thread.sleep(500);
        System.out.println("[FIX] Connected");
    }

    /**
     * Stop the FIX initiator.
     */
    public void stop() throws Exception {
        System.out.println("[FIX] Disconnecting");
    }

    /**
     * Send a new order.
     */
    public String sendNewOrder(String symbol, char side, int quantity, double price, char ordType) {
        String clOrdId = "ORD-" + System.currentTimeMillis() + "-" + (int) (Math.random() * 10000);
        String sideStr = side == Side.BUY ? "BUY" : "SELL";
        String typeStr = ordType == OrdType.LIMIT ? "LIMIT" : ordType == OrdType.MARKET ? "MARKET" : "UNKNOWN";
        System.out.println("[FIX] NewOrderSingle: " + clOrdId + " " + sideStr + " " + symbol + " " + quantity + " "
                + typeStr + (typeStr.equals("LIMIT") ? (" @ " + price) : ""));
        return clOrdId;
    }

    /**
     * Send an order cancel request.
     */
    public void sendCancelRequest(String origClOrdId) {
        System.out.println("[FIX] OrderCancelRequest: " + origClOrdId);
    }

    /**
     * Send an order replace request.
     */
    public void sendReplaceRequest(String origClOrdId, String symbol, double newPrice, int newQty) {
        System.out.println(
                "[FIX] OrderCancelReplaceRequest: " + origClOrdId + " new price " + newPrice + " qty " + newQty);
    }}

    var settings = new SessionSettings();

    // Default settings
    settings.setString("ConnectionType","initiator");settings.setString("SocketConnectPort",String.valueOf(port));settings.setString("SocketConnectHost","localhost");settings.setString("StartTime","00:00:00");settings.setString("EndTime","23:59:59");settings.setString("HeartBtInt","30");settings.setString("BeginString","FIX.4.4");

    this.sessionId=new SessionID("FIX.4.4",senderCompId,targetCompId);

    settings.setString("SenderCompID",senderCompId,sessionId);settings.setString("TargetCompID",targetCompId,sessionId);

    // Create message store and log factory
    MessageStoreFactory messageStoreFactory = new MemoryStoreFactory();
    LogFactory logFactory = new SLF4JLogFactory(new SessionSettings());

    var application = new FIXClientApplication(
            this);initiator=new SocketInitiator(application,messageStoreFactory,settings,logFactory);initiator.start();

    // Wait for connection
    Thread.sleep(1000);
    }

    /**
     * Stop the FIX initiator.
     */
    public void stop() throws Exception {
        if (initiator != null) {
            initiator.stop();
        }
    }

    /**
     * Send a new order.
     */
    public String sendNewOrder(String symbol, char side, int quantity, double price, char ordType)
            throws SessionNotFound {
        NewOrderSingle order = new NewOrderSingle();
        String clOrdId = "ORD-" + System.currentTimeMillis() + "-" + (int) (Math.random() * 1000);

        order.set(new ClOrdID(clOrdId));
        order.set(new Symbol(symbol));
        order.set(new Side(side));
        order.set(new OrdType(ordType));
        order.set(new OrderQty(quantity));
        order.set(new TimeInForce(TimeInForce.GOOD_TILL_CANCEL));
        order.set(new TransactTime());

        if (ordType == OrdType.LIMIT) {
            order.set(new Price(price));
        }

        Session.sendToTarget(order, sessionId);
        return clOrdId;
    }

    /**
     * Send an order cancel request.
     */
    public void sendCancelRequest(String origClOrdId) throws SessionNotFound {
        OrderCancelRequest cancel = new OrderCancelRequest();
        String clOrdId = "CANC-" + System.currentTimeMillis();

        cancel.set(new ClOrdID(clOrdId));
        cancel.set(new OrigClOrdID(origClOrdId));
        cancel.set(new Symbol("USD")); // Placeholder - not used by gateway
        cancel.set(new Side(Side.BUY));
        cancel.set(new TransactTime());

        Session.sendToTarget(cancel, sessionId);
    }

    /**
     * Send an order replace request.
     */
    public void sendReplaceRequest(String origClOrdId, String symbol, double newPrice, int newQty)
            throws SessionNotFound {
        OrderCancelReplaceRequest replace = new OrderCancelReplaceRequest();
        String clOrdId = "REPL-" + System.currentTimeMillis();

        replace.set(new ClOrdID(clOrdId));
        replace.set(new OrigClOrdID(origClOrdId));
        replace.set(new Symbol(symbol));
        replace.set(new Side(Side.BUY));
        replace.set(new OrdType(OrdType.LIMIT));
        replace.set(new Price(newPrice));
        replace.set(new OrderQty(newQty));
        replace.set(new TransactTime());

        Session.sendToTarget(replace, sessionId);
    }

    /**
     * Get received messages.
     */
    public ConcurrentLinkedQueue<Message> getReceivedMessages() {
        return receivedMessages;
    }

    /**
     * Get a message by ClOrdId.
     */
    public Message getMessageByClOrdId(String clOrdId) {
        return messagesByClOrdId.get(clOrdId);
    }

    /**
     * Store a received execution report.
     */
    void storeExecutionReport(Message message) {
        receivedMessages.offer(message);
        try {
            String clOrdId = message.getString(ClOrdID.FIELD);
            messagesByClOrdId.put(clOrdId, message);
        } catch (FieldNotFound e) {
            // Ignore
        }
    }

    /**
     * Inner class for FIX application logic.
     */
    private static class FIXClientApplication extends ApplicationAdapter {
        private final FixClientInitiator parent;

        FIXClientApplication(FixClientInitiator parent) {
            this.parent = parent;
        }

        @Override
        public void onLogon(SessionID sessionID) {
            System.out.println("[FIX] Logged in: " + sessionID);
        }

        @Override
        public void onLogout(SessionID sessionID) {
            System.out.println("[FIX] Logged out: " + sessionID);
        }

        @Override
        public void fromApp(Message message, SessionID sessionID) {
            if (message.getHeader().getString(MsgType.FIELD).equals(MsgType.EXECUTION_REPORT)) {
                parent.storeExecutionReport(message);
            }
        }

        @Override
        public void onException(Exception exception, SessionID sessionID) {
            exception.printStackTrace();
        }
    }
}
