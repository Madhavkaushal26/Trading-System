package com.trading.matching.domain;

import com.trading.events.TradeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * In-memory order book for a single symbol.
 * Thread-safe matching engine with price and time priority.
 *
 * Bids (Buy side): sorted HIGH→LOW (best bid first)
 * Asks (Sell side): sorted LOW→HIGH (best ask first)
 * Market orders: held in pending queues when no immediate liquidity
 */
public class OrderBook {

    private static final Logger logger = LoggerFactory.getLogger(OrderBook.class);

    private final String symbol;

    // Bids: price descending (highest price first)
    private final NavigableMap<BigDecimal, Deque<BookOrder>> bids = new ConcurrentSkipListMap<>(
            Comparator.reverseOrder());

    // Asks: price ascending (lowest price first)
    private final NavigableMap<BigDecimal, Deque<BookOrder>> asks = new ConcurrentSkipListMap<>();

    // Pending market orders when liquidity is unavailable
    private final Deque<BookOrder> pendingMarketBuys = new ArrayDeque<>();
    private final Deque<BookOrder> pendingMarketSells = new ArrayDeque<>();

    public OrderBook(String symbol) {
        this.symbol = symbol;
    }

    /**
     * Attempt to match an incoming order against the order book.
     * If no match: add to book. If partially filled: add remainder to book.
     *
     * @param incoming the incoming order to match
     * @return list of TradeEvents generated
     */
    public synchronized List<TradeEvent> match(BookOrder incoming) {
        List<TradeEvent> trades = new ArrayList<>();

        if (incoming.getOrdType() == '1') {
            // MARKET ORDER
            matchMarketOrder(incoming, trades);
        } else {
            // LIMIT ORDER
            matchLimitOrder(incoming, trades);

            // After inserting a limit order, try draining pending market orders
            if (incoming.getRemainingQty().signum() > 0) {
                drainPendingMarketOrders(trades);
            }
        }

        return trades;
    }

    /**
     * Match a market order immediately. If no liquidity, hold in pending queue.
     */
    private void matchMarketOrder(BookOrder incoming, List<TradeEvent> trades) {
        NavigableMap<BigDecimal, Deque<BookOrder>> oppositeSide = (incoming.getSide() == '1') ? asks : bids;

        // Attempt immediate match against available liquidity
        while (incoming.getRemainingQty().signum() > 0 && !oppositeSide.isEmpty()) {
            BigDecimal bestPrice = oppositeSide.firstKey();
            Deque<BookOrder> ordersAtPrice = oppositeSide.get(bestPrice);

            // CRITICAL FIX: Check if deque is empty (can happen with concurrent removals)
            if (ordersAtPrice.isEmpty()) {
                oppositeSide.remove(bestPrice);
                continue;
            }

            BookOrder resting = ordersAtPrice.peekFirst();
            if (resting == null) {
                // Defensive: should not happen after isEmpty() check, but handle it
                oppositeSide.remove(bestPrice);
                continue;
            }

            BigDecimal tradeQty = incoming.getRemainingQty().min(resting.getRemainingQty());

            // Update quantities BEFORE building trade event so cumQty/leavesQty are
            // post-fill
            incoming.setRemainingQty(incoming.getRemainingQty().subtract(tradeQty));
            resting.setRemainingQty(resting.getRemainingQty().subtract(tradeQty));

            // Build trade event (trade executes at resting price)
            TradeEvent trade = buildTradeEvent(incoming, resting, tradeQty, bestPrice);
            trades.add(trade);

            if (resting.getRemainingQty().signum() == 0) {
                ordersAtPrice.removeFirst();
                if (ordersAtPrice.isEmpty()) {
                    oppositeSide.remove(bestPrice);
                }
            }
        }

        // If still unfilled, hold in pending queue
        if (incoming.getRemainingQty().signum() > 0) {
            if (incoming.getSide() == '1') {
                pendingMarketBuys.addLast(incoming);
                logger.debug("Market buy order {} held in pending queue, remaining qty: {}",
                        incoming.getOrderId(), incoming.getRemainingQty());
            } else {
                pendingMarketSells.addLast(incoming);
                logger.debug("Market sell order {} held in pending queue, remaining qty: {}",
                        incoming.getOrderId(), incoming.getRemainingQty());
            }
        }
    }

    /**
     * Match a limit order against the order book.
     * Continues across multiple price levels until filled or no eligible levels.
     */
    private void matchLimitOrder(BookOrder incoming, List<TradeEvent> trades) {
        NavigableMap<BigDecimal, Deque<BookOrder>> oppositeSide = (incoming.getSide() == '1') ? asks : bids;

        // Greedy matching across price levels
        while (incoming.getRemainingQty().signum() > 0 && !oppositeSide.isEmpty()) {
            BigDecimal bestPrice = oppositeSide.firstKey();

            // Price check: can this order execute at this level?
            if (incoming.getSide() == '1' && incoming.getPrice().compareTo(bestPrice) < 0) {
                // Buy order can't afford this ask price
                break;
            }
            if (incoming.getSide() == '2' && incoming.getPrice().compareTo(bestPrice) > 0) {
                // Sell order won't accept this bid price
                break;
            }

            Deque<BookOrder> ordersAtPrice = oppositeSide.get(bestPrice);

            // CRITICAL FIX: Check if deque is empty (can happen with concurrent removals)
            // Map might not be empty but deque at this price could be (cleaned up after
            // last order removed)
            if (ordersAtPrice.isEmpty()) {
                oppositeSide.remove(bestPrice);
                continue;
            }

            BookOrder resting = ordersAtPrice.peekFirst();
            if (resting == null) {
                // Defensive: should not happen after isEmpty() check, but handle it
                oppositeSide.remove(bestPrice);
                continue;
            }

            BigDecimal tradeQty = incoming.getRemainingQty().min(resting.getRemainingQty());

            // Update quantities BEFORE building trade event so cumQty/leavesQty are
            // post-fill
            incoming.setRemainingQty(incoming.getRemainingQty().subtract(tradeQty));
            resting.setRemainingQty(resting.getRemainingQty().subtract(tradeQty));

            // Build trade event (trade executes at RESTING price, not incoming price)
            TradeEvent trade = buildTradeEvent(incoming, resting, tradeQty, bestPrice);
            trades.add(trade);

            if (resting.getRemainingQty().signum() == 0) {
                ordersAtPrice.removeFirst();
                if (ordersAtPrice.isEmpty()) {
                    oppositeSide.remove(bestPrice);
                }
            }
        }

        // Add unfilled portion to book
        if (incoming.getRemainingQty().signum() > 0) {
            addToBook(incoming);
        }
    }

    /**
     * Add an order to the order book at its price level.
     * Orders are added to the back of the deque (FIFO within price level = time
     * priority).
     */
    private void addToBook(BookOrder order) {
        NavigableMap<BigDecimal, Deque<BookOrder>> side = (order.getSide() == '1') ? bids : asks;
        order.setArrivedAt(Instant.now());
        side.computeIfAbsent(order.getPrice(), k -> new ArrayDeque<>()).addLast(order);
        logger.debug("Order {} added to {} book at price {}, qty: {}",
                order.getOrderId(), order.getSide() == '1' ? "buy" : "sell",
                order.getPrice(), order.getRemainingQty());
    }

    /**
     * Drain pending market orders and attempt to match them.
     * Called after a new limit order is added to the book.
     */
    private void drainPendingMarketOrders(List<TradeEvent> trades) {
        // Try to match pending market sells against new bids
        Iterator<BookOrder> sellIter = pendingMarketSells.iterator();
        while (sellIter.hasNext()) {
            BookOrder pendingSell = sellIter.next();
            if (pendingSell.getRemainingQty().signum() > 0 && !bids.isEmpty()) {
                BigDecimal bestBidPrice = bids.firstKey();
                Deque<BookOrder> bidOrders = bids.get(bestBidPrice);

                // CRITICAL FIX: Defensive checks for empty deques
                if (bidOrders.isEmpty()) {
                    bids.remove(bestBidPrice);
                    continue;
                }

                BookOrder buyer = bidOrders.peekFirst();
                if (buyer == null) {
                    bids.remove(bestBidPrice);
                    continue;
                }

                BigDecimal tradeQty = pendingSell.getRemainingQty().min(buyer.getRemainingQty());

                // Update quantities BEFORE building trade event
                buyer.setRemainingQty(buyer.getRemainingQty().subtract(tradeQty));
                pendingSell.setRemainingQty(pendingSell.getRemainingQty().subtract(tradeQty));

                TradeEvent trade = buildTradeEvent(buyer, pendingSell, tradeQty, bestBidPrice);
                trades.add(trade);

                if (buyer.getRemainingQty().signum() == 0) {
                    bidOrders.removeFirst();
                    if (bidOrders.isEmpty()) {
                        bids.remove(bestBidPrice);
                    }
                }

                if (pendingSell.getRemainingQty().signum() == 0) {
                    sellIter.remove();
                }
            } else {
                break; // No more liquidity or no more qty
            }
        }

        // Try to match pending market buys against new asks
        Iterator<BookOrder> buyIter = pendingMarketBuys.iterator();
        while (buyIter.hasNext()) {
            BookOrder pendingBuy = buyIter.next();
            if (pendingBuy.getRemainingQty().signum() > 0 && !asks.isEmpty()) {
                BigDecimal bestAskPrice = asks.firstKey();
                Deque<BookOrder> askOrders = asks.get(bestAskPrice);

                // CRITICAL FIX: Defensive checks for empty deques
                if (askOrders.isEmpty()) {
                    asks.remove(bestAskPrice);
                    continue;
                }

                BookOrder seller = askOrders.peekFirst();
                if (seller == null) {
                    asks.remove(bestAskPrice);
                    continue;
                }

                BigDecimal tradeQty = pendingBuy.getRemainingQty().min(seller.getRemainingQty());

                // Update quantities BEFORE building trade event
                pendingBuy.setRemainingQty(pendingBuy.getRemainingQty().subtract(tradeQty));
                seller.setRemainingQty(seller.getRemainingQty().subtract(tradeQty));

                TradeEvent trade = buildTradeEvent(pendingBuy, seller, tradeQty, bestAskPrice);
                trades.add(trade);

                if (seller.getRemainingQty().signum() == 0) {
                    askOrders.removeFirst();
                    if (askOrders.isEmpty()) {
                        asks.remove(bestAskPrice);
                    }
                }

                if (pendingBuy.getRemainingQty().signum() == 0) {
                    buyIter.remove();
                }
            } else {
                break;
            }
        }
    }

    /**
     * Cancel an order from the book or pending queue.
     *
     * @param orderId the order ID to cancel
     * @return true if found and cancelled, false if not found
     */
    public synchronized boolean cancelOrder(String orderId) {
        // Check bids
        for (Deque<BookOrder> deque : bids.values()) {
            if (deque.removeIf(o -> o.getOrderId().equals(orderId))) {
                logger.debug("Cancelled order {} from bids", orderId);
                return true;
            }
        }

        // Check asks
        for (Deque<BookOrder> deque : asks.values()) {
            if (deque.removeIf(o -> o.getOrderId().equals(orderId))) {
                logger.debug("Cancelled order {} from asks", orderId);
                return true;
            }
        }

        // Check pending market orders
        if (pendingMarketBuys.removeIf(o -> o.getOrderId().equals(orderId))) {
            logger.debug("Cancelled pending market buy order {}", orderId);
            return true;
        }

        if (pendingMarketSells.removeIf(o -> o.getOrderId().equals(orderId))) {
            logger.debug("Cancelled pending market sell order {}", orderId);
            return true;
        }

        logger.debug("Order {} not found in book for cancellation", orderId);
        return false;
    }

    /**
     * Replace an order: remove it from current position, update params, re-insert
     * at back.
     * This implements T20: order goes to back of queue even if price unchanged.
     *
     * @param orderId  the order ID to replace
     * @param newPrice the new limit price (null if no change)
     * @param newQty   the new quantity
     * @return true if found and replaced, false if not found
     */
    public synchronized boolean replaceOrder(String orderId, BigDecimal newPrice, BigDecimal newQty) {
        BookOrder found = null;
        BigDecimal priceLevel = null;

        // Search and remove from bids
        for (BigDecimal price : bids.keySet()) {
            Deque<BookOrder> deque = bids.get(price);
            for (BookOrder order : deque) {
                if (order.getOrderId().equals(orderId)) {
                    found = order;
                    priceLevel = price;
                    deque.remove(order);
                    // Clean up empty deque (Bug #2 fix)
                    if (deque.isEmpty()) {
                        bids.remove(price);
                    }
                    break;
                }
            }
            if (found != null)
                break;
        }

        // Search and remove from asks
        if (found == null) {
            for (BigDecimal price : asks.keySet()) {
                Deque<BookOrder> deque = asks.get(price);
                for (BookOrder order : deque) {
                    if (order.getOrderId().equals(orderId)) {
                        found = order;
                        priceLevel = price;
                        deque.remove(order);
                        // Clean up empty deque (Bug #2 fix)
                        if (deque.isEmpty()) {
                            asks.remove(price);
                        }
                        break;
                    }
                }
                if (found != null)
                    break;
            }
        }

        if (found == null) {
            logger.debug("Order {} not found for replacement", orderId);
            return false;
        }

        // Apply updates
        if (newPrice != null) {
            found.setPrice(newPrice);
        }
        if (newQty != null) {
            found.setRemainingQty(newQty);
            found.setOriginalQty(newQty);
        }

        // Reset time priority (goes to back of queue)
        found.setArrivedAt(Instant.now());

        // Re-insert at back of queue at updated price level
        addToBook(found);
        logger.debug("Order {} replaced with new price={}, qty={}", orderId, newPrice, newQty);

        return true;
    }

    /**
     * Build a TradeEvent from two matching orders.
     * Trade price is ALWAYS the resting order's price.
     * cumQty is calculated from original - remaining quantity.
     */
    private TradeEvent buildTradeEvent(BookOrder incoming, BookOrder resting,
            BigDecimal tradeQty, BigDecimal tradePrice) {
        BookOrder buyer = (incoming.getSide() == '1') ? incoming : resting;
        BookOrder seller = (incoming.getSide() == '1') ? resting : incoming;

        // Calculate cumulative quantities from original vs remaining
        BigDecimal buyCumQty = buyer.getOriginalQty().subtract(buyer.getRemainingQty());
        BigDecimal sellCumQty = seller.getOriginalQty().subtract(seller.getRemainingQty());

        // VALIDATION: Prevent overbilling (e.g., 70 qty order filled for 100)
        if (buyCumQty.compareTo(buyer.getOriginalQty()) > 0) {
            logger.error("CRITICAL: Buy order {} would exceed original qty! cumQty={}, originalQty={}",
                    buyer.getOrderId(), buyCumQty, buyer.getOriginalQty());
        }
        if (sellCumQty.compareTo(seller.getOriginalQty()) > 0) {
            logger.error("CRITICAL: Sell order {} would exceed original qty! cumQty={}, originalQty={}",
                    seller.getOrderId(), sellCumQty, seller.getOriginalQty());
        }

        var trade = TradeEvent.builder()
                .execId(UUID.randomUUID().toString())
                .symbol(symbol)
                .buyOrderId(buyer.getOrderId())
                .buyClOrdId(buyer.getClOrdId())
                .sellOrderId(seller.getOrderId())
                .sellClOrdId(seller.getClOrdId())
                .execPrice(tradePrice)
                .execQty(tradeQty)
                .matchedAt(Instant.now().toString())
                .buyLeavesQty(buyer.getRemainingQty())
                .buyCumQty(buyCumQty)
                .sellLeavesQty(seller.getRemainingQty())
                .sellCumQty(sellCumQty)
                .build();

        // Set inherited BaseEvent fields (not part of TradeEvent builder due to Lombok
        // limitation)
        trade.setEventId(UUID.randomUUID().toString());
        trade.setEventTime(Instant.now().toString());
        trade.setEventType("TRADE_EXECUTED");

        return trade;
    }

    /**
     * Add a bid order directly to the order book without attempting to match.
     * Used during bootstrap to load historical orders from database.
     *
     * @param order the order to add to the bid side
     */
    public synchronized void addBidOrder(BookOrder order) {
        bids.computeIfAbsent(order.getPrice(), k -> new ArrayDeque<>()).addLast(order);
        logger.debug("Bootstrapped BID order {} at price {} for {} qty",
                order.getOrderId(), order.getPrice(), order.getRemainingQty());
    }

    /**
     * Add an ask order directly to the order book without attempting to match.
     * Used during bootstrap to load historical orders from database.
     *
     * @param order the order to add to the ask side
     */
    public synchronized void addAskOrder(BookOrder order) {
        asks.computeIfAbsent(order.getPrice(), k -> new ArrayDeque<>()).addLast(order);
        logger.debug("Bootstrapped ASK order {} at price {} for {} qty",
                order.getOrderId(), order.getPrice(), order.getRemainingQty());
    }
}
