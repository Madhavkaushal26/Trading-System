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

@Injectable({
  providedIn: 'root'
})
export class ApiClientService {
  private apiUrl = 'http://localhost:8081';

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
}
