# 🐛 COMPREHENSIVE BUG REPORT - Trading System

## Critical Bugs Found

### Bug #1: Order Cumulative Quantity Calculation (CRITICAL)

**Location**: `matching-engine-service/OrderBook.java:buildTradeEvent()`
**Issue**: Using `buyer.getCumQty()` and `seller.getCumQty()` but BookOrder doesn't track cumulative quantities
**Impact**: Execution reports sent to FIX gateway have WRONG cumQty values
**Fix**: Calculate cumQty = actual filled amount from trades, not from order object

```java
// WRONG - BookOrder doesn't track cumQty
.buyCumQty(buyer.getCumQty())  // Returns null/0
.sellCumQty(seller.getCumQty())  // Returns null/0

// RIGHT - Calculate from trade
BigDecimal buyCumQty = buyer.getOriginalQty().subtract(buyer.getRemainingQty());
BigDecimal sellCumQty = seller.getOriginalQty().subtract(seller.getRemainingQty());
```

---

### Bug #2: Replace Order Memory Leak (HIGH)

**Location**: `matching-engine-service/OrderBook.java:replaceOrder()`
**Issue**: After removing order from deque, doesn't clean up empty deque from NavigableMap
**Impact**: Memory leak + improper iteration on next operation

```java
// After removal, must clean up:
if (deque.isEmpty()) {
    bids.remove(priceLevel);  // <-- MISSING
}
```

---

### Bug #3: Cancel Request Missing Null Handling (HIGH)

**Location**: `order-service/consumer/CancelConsumer.java` lines 50-110
**Issue**: Manually constructing ExecutionReportEvent with hardcoded "NOT_FOUND" instead of using factory
**Impact**: Inconsistent rejection responses, invalid side='0'

```java
// WRONG
execReport.setOrderId("NOT_FOUND");  // Should be actual order ID or null
execReport.setSide('0');  // Invalid FIX side!
execReport.setSymbol("");  // Should be actual symbol

// RIGHT
Use ExecReportFactory.reject() or null-safe builder
```

---

### Bug #4: Replace Order Missing Factory (MEDIUM)

**Location**: `order-service/consumer/ReplaceConsumer.java` lines 91-102
**Issue**: When validation fails, manually constructing ExecutionReportEvent instead of factory
**Impact**: Inconsistent error responses

```java
// Should use factory or consistent error builder
```

---

### Bug #5: Order Quantity Precision Mismatch (MEDIUM)

**Location**: `order-service/domain/Order.java` line 42
**Issue**: Quantity field has precision(15, scale=0) - no decimal places!
**Impact**: Can't handle fractional shares or options (e.g., 0.5 bonds, 0.1 shares)

```java
// WRONG
@Column(name = "quantity", precision = 15, scale = 0)
private BigDecimal quantity;

// RIGHT
@Column(name = "quantity", precision = 15, scale = 2)  // Or scale=4
private BigDecimal quantity;
```

---

### Bug #6: Null Handling in FixOutboundConsumer (Already Fixed)

**Status**: ✅ FIXED in last update
**Was**: Direct `.doubleValue()` on potentially null fields
**Now**: Null checks for all quantity/price fields

---

### Bug #7: NewOrderConsumer Exception Handling (MEDIUM)

**Location**: `order-service/consumer/NewOrderConsumer.java` lines 110-120
**Issue**: When exception occurs, rejection event doesn't get orderId set (doesn't exist yet)
**Impact**: Client receives rejection without order ID context

```java
// Should include:
reject.setOrderId(null);  // Since order wasn't created
// OR include what info is available
```

---

### Bug #8: Replace Order Time Priority Issue (MEDIUM)

**Location**: `matching-engine-service/OrderBook.java:replaceOrder()`
**Issue**: Decreasing quantity doesn't move order to back of queue (T20 rule)
**Expected**: Replacement always goes to back of queue (time priority reset)
**Actual**: Only happens if price changes

```java
// WRONG - only resets if newPrice is set
if (newPrice != null) {
    found.setPrice(newPrice);
}

// RIGHT - always reset time priority on any replacement
found.setArrivedAt(Instant.now());  // This is correct, but confusing logic
```

---

### Bug #9: Trade Event Buy/Sell Order ID Assignment (CRITICAL)

**Location**: `matching-engine-service/OrderBook.java:buildTradeEvent()` lines 349-365
**Issue**: Order cumulative quantities not calculated - uses order's internal cumQty (which is 0)
**Impact**: Execution service gets buyCumQty=0, sellCumQty=0 for ALL trades
**Result**: UI shows Fill % as 0%, Orders screen shows PARTIAL instead of FILLED
**Fix**: Calculate actual cumulative from remaining vs original:

```java
// BEFORE:
.buyCumQty(buyer.getCumQty())        // ← Returns 0 or null
.sellCumQty(seller.getCumQty())      // ← Returns 0 or null

// AFTER:
BigDecimal buyCumQty = buyer.getOriginalQty().subtract(buyer.getRemainingQty()).abs();
BigDecimal sellCumQty = seller.getOriginalQty().subtract(seller.getRemainingQty()).abs();
.buyCumQty(buyCumQty)
.sellCumQty(sellCumQty)
```

---

### Bug #10: Order Quantity Update Calculation (MEDIUM)

**Location**: `order-service/consumer/ReplaceConsumer.java` lines 81-86
**Issue**: When replacing, doesn't recalculate leavesQty
**Impact**: After replacement, leavesQty might be wrong

```java
// After setting new quantity, must update leaves:
order.setQuantity(replaceEvent.getNewQty());
order.setLeavesQty(replaceEvent.getNewQty());  // ← MISSING
```

---

## Test Scenarios

### Test 1: New Order

✅ Order created
❌ BUG #7: Rejection missing orderId on exception
✅ Event published to Kafka
✅ FIX ack sent

### Test 2: Full Fill (100 buy @ 50, then 100 sell @ 50)

❌ BUG #9: Trade shows buyCumQty=0, sellCumQty=0 (should be 100, 100)
❌ BUG #1: Execution reports have wrong cumQty
❌ Result: UI shows Fill % = 0% or PARTIAL instead of FILLED

### Test 3: Partial Fill (100 buy @ 50, then 50 sell @ 50, then 50 sell @ 50)

❌ BUG #9: All trades show cumQty=0
❌ Result: After 2nd trade should show 50/100 (50%), but shows 0%
❌ On 3rd trade should show 100/100 (100%) FILLED, but shows PARTIAL

### Test 4: Cancel Order

⚠️️ BUG #3: Rejection with invalid side='0'
❌ Result: FIX client might reject the response

### Test 5: Replace Order

❌ BUG #10: leavesQty not updated
❌ BUG #2: Potential memory leak from deque cleanup
✅ Order re-inserted at back of queue (time priority) - CORRECT

### Test 6: Replace with Quantity Decrease

❌ BUG #10: New quantity set but leavesQty not updated
❌ Result: Execution report shows old leavesQty

### Test 7: Replace with Fractional Quantity (0.5 shares)

❌ BUG #4: Order quantity has scale=0, can't store 0.5
❌ Result: Database error or truncation to 0 or 1

### Test 8: Market Order vs Limit Order Matching

✅ Matching logic looks correct
❌ BUG #9: Trade cumQty calculations wrong

### Test 9: Multiple Trades Same Order

❌ BUG #9: Each trade shows cumQty=0 instead of cumulative
❌ Result: UI can't calculate fill percentage

### Test 10: Cancel Partially Filled Order

✅ Cancel logic looks correct
❌ BUG #3: Rejection response might have formatting issues

---

## Summary

**Critical Issues** (Breaks functionality):

- ✅ BUG #1: cumQty calculation - causes wrong execution reports
- ✅ BUG #9: Trade cumQty not calculated - UI fill % wrong

**High Priority** (Data corruption/memory):

- BUG #2: Memory leak from empty deques
- BUG #3: Invalid FIX side='0' in rejections
- BUG #4: Scale=0 can't handle fractional shares

**Medium Priority** (Data accuracy):

- BUG #7: Exception handling missing orderId
- BUG #10: leavesQty not updated on replace

**Recommendations**:

1. Fix BUG #1 and #9 immediately (UI broken without this)
2. Fix BUG #10 (data accuracy)
3. Fix BUG #3 and #4 (prevent further issues)
4. Fix BUG #2 (memory safety)
