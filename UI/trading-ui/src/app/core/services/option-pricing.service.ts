import { Injectable } from '@angular/core';
import { OptionPriceEvent } from '../models/option-price-event.model';

export interface OrderForPricing {
  symbol: string;
  price: number;
  quantity: number;
  timestamp?: string;
}

/**
 * Service to calculate option prices from historical order data.
 * Uses order book history to derive spot price, volatility, and option values.
 * Generates multiple strike prices for each symbol.
 */
@Injectable({
  providedIn: 'root'
})
export class OptionPricingService {

  /**
   * Calculate option prices for all symbols based on order history.
   * Generates multiple strikes per symbol (ATM, OTM, ITM).
   * @param orders List of orders received today
   * @returns Map of contractId -> OptionPriceEvent (e.g., "AAPL_100_CALL" -> event)
   */
  calculateOptionPrices(orders: OrderForPricing[]): Map<string, OptionPriceEvent> {
    const pricesByContractId = new Map<string, OptionPriceEvent>();

    // Group orders by symbol
    const ordersBySymbol = new Map<string, OrderForPricing[]>();
    for (const order of orders) {
      if (!ordersBySymbol.has(order.symbol)) {
        ordersBySymbol.set(order.symbol, []);
      }
      ordersBySymbol.get(order.symbol)!.push(order);
    }

    // Calculate prices for each symbol with multiple strikes
    for (const [symbol, symbolOrders] of ordersBySymbol) {
      if (symbolOrders.length > 0) {
        const optionEvents = this.calculateMultipleStrikes(symbol, symbolOrders);
        optionEvents.forEach(event => {
          pricesByContractId.set(event.contractId, event);
        });
      }
    }

    return pricesByContractId;
  }

  /**
   * Calculate option prices for multiple strike levels for a single symbol.
   * Generates strikes: ATM, ±5%, ±10%, ±15%, ±20%
   */
  private calculateMultipleStrikes(symbol: string, orders: OrderForPricing[]): OptionPriceEvent[] {
    const spotPrice = this.calculateSpotPrice(orders);
    const volatility = this.calculateVolatility(orders);
    const timeToExpiry = 30 / 365; // 30 days in years
    const riskFreeRate = 0.05; // 5% annual

    const strikes: number[] = [];
    const strikeOffsets = [-20, -15, -10, -5, 0, 5, 10, 15, 20]; // Percentage offsets

    for (const offset of strikeOffsets) {
      const strikePrice = spotPrice * (1 + offset / 100);
      strikes.push(strikePrice);
    }

    const optionEvents: OptionPriceEvent[] = [];

    for (const strikePrice of strikes) {
      const callPrice = this.blackScholesCall(spotPrice, strikePrice, timeToExpiry, riskFreeRate, volatility);
      const putPrice = this.blackScholesPut(spotPrice, strikePrice, timeToExpiry, riskFreeRate, volatility);

      // Create call option
      const callContractId = `${symbol}_${Math.round(strikePrice)}_CALL`;
      optionEvents.push({
        eventId: `${callContractId}-${Date.now()}`,
        eventTime: new Date().toISOString(),
        symbol,
        contractId: callContractId,
        spotPrice,
        callPrice,
        putPrice: 0 // Not relevant for call display
      });

      // Create put option
      const putContractId = `${symbol}_${Math.round(strikePrice)}_PUT`;
      optionEvents.push({
        eventId: `${putContractId}-${Date.now()}`,
        eventTime: new Date().toISOString(),
        symbol,
        contractId: putContractId,
        spotPrice,
        callPrice: 0, // Not relevant for put display
        putPrice
      });
    }

    return optionEvents;
  }

  /**
   * Calculate weighted average spot price from orders.
   */
  private calculateSpotPrice(orders: OrderForPricing[]): number {
    if (orders.length === 0) return 0;

    let totalValue = 0;
    let totalQuantity = 0;

    for (const order of orders) {
      totalValue += order.price * order.quantity;
      totalQuantity += order.quantity;
    }

    return totalQuantity > 0 ? totalValue / totalQuantity : 0;
  }

  /**
   * Calculate implied volatility from price variations in order history.
   * Uses standard deviation of returns as proxy for volatility.
   */
  private calculateVolatility(orders: OrderForPricing[]): number {
    if (orders.length < 2) return 0.20; // Default 20% if insufficient data

    // Sort by timestamp if available
    const sorted = [...orders].sort((a, b) => {
      const timeA = a.timestamp ? new Date(a.timestamp).getTime() : 0;
      const timeB = b.timestamp ? new Date(b.timestamp).getTime() : 0;
      return timeA - timeB;
    });

    // Calculate returns (price changes)
    const returns: number[] = [];
    for (let i = 1; i < sorted.length; i++) {
      const prevPrice = sorted[i - 1].price;
      const currPrice = sorted[i].price;
      if (prevPrice > 0) {
        const returnValue = Math.log(currPrice / prevPrice);
        returns.push(returnValue);
      }
    }

    if (returns.length === 0) return 0.20; // Default if no returns calculated

    // Calculate standard deviation (annualized)
    const mean = returns.reduce((a, b) => a + b, 0) / returns.length;
    const variance = returns.reduce((sum, r) => sum + Math.pow(r - mean, 2), 0) / returns.length;
    const stdDev = Math.sqrt(variance);

    // Annualize volatility (assuming returns are from intraday orders, scale up)
    // Using simplified scaling: daily vol * sqrt(252 trading days)
    const annualizedVolatility = stdDev * Math.sqrt(252);

    // Cap volatility between 5% and 300%
    return Math.min(Math.max(annualizedVolatility, 0.05), 3.0);
  }

  /**
   * Black-Scholes Call Option Price.
   * C = S * N(d1) - K * e^(-rT) * N(d2)
   */
  private blackScholesCall(S: number, K: number, T: number, r: number, sigma: number): number {
    if (sigma <= 0 || S <= 0 || K <= 0 || T <= 0) return 0;

    const d1 = (Math.log(S / K) + (r + 0.5 * sigma * sigma) * T) / (sigma * Math.sqrt(T));
    const d2 = d1 - sigma * Math.sqrt(T);

    const Nd1 = this.cumulativeNormalDistribution(d1);
    const Nd2 = this.cumulativeNormalDistribution(d2);

    const callPrice = S * Nd1 - K * Math.exp(-r * T) * Nd2;
    return Math.max(callPrice, 0); // Option price cannot be negative
  }

  /**
   * Black-Scholes Put Option Price.
   * P = K * e^(-rT) * N(-d2) - S * N(-d1)
   */
  private blackScholesPut(S: number, K: number, T: number, r: number, sigma: number): number {
    if (sigma <= 0 || S <= 0 || K <= 0 || T <= 0) return 0;

    const d1 = (Math.log(S / K) + (r + 0.5 * sigma * sigma) * T) / (sigma * Math.sqrt(T));
    const d2 = d1 - sigma * Math.sqrt(T);

    const Nd1 = this.cumulativeNormalDistribution(d1);
    const Nd2 = this.cumulativeNormalDistribution(d2);

    const putPrice = K * Math.exp(-r * T) * (1 - Nd2) - S * (1 - Nd1);
    return Math.max(putPrice, 0); // Option price cannot be negative
  }

  /**
   * Cumulative Normal Distribution function using Abramowitz and Stegun approximation.
   * Error < 7.5e-8
   */
  private cumulativeNormalDistribution(z: number): number {
    const p = 0.2316419;
    const b1 = 0.319381530;
    const b2 = -0.356563782;
    const b3 = 1.781477937;
    const b4 = -1.821255978;
    const b5 = 1.330274429;

    const t = 1.0 / (1.0 + p * Math.abs(z));
    const phi = 1.0 / Math.sqrt(2.0 * Math.PI) * Math.exp(-0.5 * z * z);
    const cdf = phi * (b1 * t + b2 * t * t + b3 * t * t * t + b4 * t * t * t * t + b5 * t * t * t * t * t);

    return z >= 0 ? 1.0 - cdf : cdf;
  }
}
