import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Order {
  orderId: string;
  clOrdId: string;
  symbol: string;
  side: string;
  quantity: number;
  price: number;
  status: string;
  timestamp?: string;
  lastExecTime?: string;
  lastExecId?: string;
  execType?: string;
  cumQty?: number;
  leavesQty?: number;
  avgPx?: number;
}

export interface Trade {
  execId: string;
  buyOrderId: string;
  sellOrderId: string;
  symbol: string;
  execQty: number;
  execPrice: number;
  buyLeavesQty?: number;
  sellLeavesQty?: number;
  matchedAt: string;
}

@Injectable({
  providedIn: 'root'
})
export class ApiClientService {
  private apiUrl = 'http://localhost:8081';
  private executionServiceUrl = 'http://localhost:8083'; // Execution service for trades

  constructor(private http: HttpClient) {}

  /**
   * Fetch recent orders from Order Service
   * @param limit maximum number of orders to return
   * @returns Observable of orders
   */
  getRecentOrders(limit: number = 100): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.apiUrl}/api/orders?limit=${limit}`);
  }

  /**
   * Fetch all orders received today from Order Service
   * Used for historical analysis and option pricing
   * @returns Observable of all today's orders
   */
  getTodaysOrders(): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.apiUrl}/api/orders/today`);
  }

  /**
   * Fetch orders by symbol
   * @param symbol ticker symbol
   * @returns Observable of orders for the symbol
   */
  getOrdersBySymbol(symbol: string): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.apiUrl}/api/orders/symbol/${symbol}`);
  }

  /**
   * Fetch order by ID
   * @param orderId order ID
   * @returns Observable of single order
   */
  getOrderById(orderId: string): Observable<Order> {
    return this.http.get<Order>(`${this.apiUrl}/api/orders/${orderId}`);
  }

  /**
   * Fetch orders by status
   * @param status order status (NEW, FILLED, CANCELLED, etc)
   * @returns Observable of orders with given status
   */
  getOrdersByStatus(status: string): Observable<Order[]> {
    return this.http.get<Order[]>(`${this.apiUrl}/api/orders/status/${status}`);
  }

  /**
   * Fetch all trades for today from Execution Service
   * @returns Observable of today's trades
   */
  getTradesToday(): Observable<Trade[]> {
    return this.http.get<Trade[]>(`${this.executionServiceUrl}/api/trades/today`);
  }

  /**
   * Fetch recent trades from Execution Service
   * @param limit maximum number of trades to return
   * @returns Observable of recent trades
   */
  getRecentTrades(limit: number = 100): Observable<Trade[]> {
    return this.http.get<Trade[]>(`${this.executionServiceUrl}/api/trades/recent?limit=${limit}`);
  }

  /**
   * Fetch trades by symbol from Execution Service
   * @param symbol trading symbol
   * @returns Observable of trades for the symbol
   */
  getTradesBySymbol(symbol: string): Observable<Trade[]> {
    return this.http.get<Trade[]>(`${this.executionServiceUrl}/api/trades/symbol/${symbol}`);
  }
}
