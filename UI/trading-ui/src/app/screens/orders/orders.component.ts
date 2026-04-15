import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { OrderStoreService } from '../../core/services/order-store.service';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

interface Order {
  orderId: string;
  symbol: string;
  side: string;
  quantity: number;
  price: number;
  status: 'NEW' | 'PARTIAL' | 'FILLED' | 'CANCELLED';
  filledQty: number;
  createdAt?: string;
  lastUpdated?: string;
}

@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [CommonModule, ScrollingModule],
  template: `
    <div class="orders-container">
      <div class="orders-header">
        <div class="header-controls">
          <h2>Orders for Today</h2>
          <select class="filter-dropdown" (change)="filterByStatus($event)">
            <option value="">All Status</option>
            <option value="NEW">New</option>
            <option value="PARTIAL">Partial</option>
            <option value="FILLED">Filled</option>
            <option value="CANCELLED">Cancelled</option>
          </select>
          <select class="filter-dropdown" (change)="filterBySymbol($event)">
            <option value="">All Symbols</option>
            <option *ngFor="let symbol of availableSymbols" [value]="symbol">
              {{ symbol }}
            </option>
          </select>
        </div>
        <div class="order-count">
          Total: {{ allOrders.length }} | Showing: {{ filteredOrders.length }}
        </div>
      </div>

      <div class="table-wrapper">
        <table class="orders-table">
          <thead>
            <tr>
              <th class="col-id">Order ID</th>
              <th class="col-symbol">Symbol</th>
              <th class="col-side">Side</th>
              <th class="col-qty">Order Qty</th>
              <th class="col-filled">Filled Qty</th>
              <th class="col-price">Price</th>
              <th class="col-status">Status</th>
              <th class="col-time">Last Updated</th>
            </tr>
          </thead>
        </table>

        <cdk-virtual-scroll-viewport itemSize="32" class="orders-viewport">
          <table class="orders-table">
            <tbody>
              <tr
                *cdkVirtualFor="let order of filteredOrders"
                class="order-row"
                [class]="'status-' + order.status.toLowerCase()"
              >
                <td class="col-id">{{ order.orderId }}</td>
                <td class="col-symbol">{{ order.symbol }}</td>
                <td class="col-side" [ngClass]="getSideClass(order.side)">
                  {{ order.side }}
                </td>
                <td class="col-qty">{{ order.quantity }}</td>
                <td class="col-filled">
                  {{ order.filledQty }} 
                  <span class="fill-pct">({{ getFillPercent(order) }}%)</span>
                </td>
                <td class="col-price">\${{ formatPrice(order.price) }}</td>
                <td class="col-status">
                  <span class="status-badge" [class]="'badge-' + order.status.toLowerCase()">
                    {{ order.status }}
                  </span>
                </td>
                <td class="col-time">{{ formatTime(order.lastUpdated) }}</td>
              </tr>
            </tbody>
          </table>
        </cdk-virtual-scroll-viewport>
      </div>
    </div>
  `,
  styles: [`
    .orders-container {
      height: 100%;
      display: flex;
      flex-direction: column;
      background: #f5f5f5;
      padding: 8px;
    }

    .orders-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 12px;
      background: white;
      padding: 12px;
      border-radius: 4px;
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
    }

    .header-controls {
      display: flex;
      gap: 12px;
      align-items: center;
    }

    .header-controls h2 {
      margin: 0;
      font-size: 16px;
      color: #333;
    }

    .filter-dropdown {
      padding: 6px 10px;
      border: 1px solid #ddd;
      border-radius: 4px;
      font-size: 12px;
      background: white;
      cursor: pointer;
    }

    .filter-dropdown:hover {
      border-color: #999;
    }

    .order-count {
      font-size: 12px;
      color: #666;
      font-weight: 500;
    }

    .table-wrapper {
      flex: 1;
      display: flex;
      flex-direction: column;
      background: white;
      border-radius: 4px;
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
      overflow: hidden;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: 12px;
    }

    thead tr {
      background: #f0f0f0;
      border-bottom: 2px solid #ddd;
      font-weight: 600;
      color: #333;
      position: sticky;
      top: 0;
    }

    th {
      padding: 8px;
      text-align: left;
      border-right: 1px solid #eee;
    }

    td {
      padding: 8px;
      border-right: 1px solid #eee;
      border-bottom: 1px solid #f0f0f0;
    }

    .order-row {
      transition: background-color 0.2s;
    }

    .order-row:hover {
      background: #f9f9f9;
    }

    .order-row.status-filled {
      opacity: 0.7;
    }

    .order-row.status-cancelled {
      opacity: 0.5;
    }

    .col-id { width: 15%; }
    .col-symbol { width: 10%; }
    .col-side { width: 8%; }
    .col-qty { width: 8%; text-align: right; }
    .col-filled { width: 12%; text-align: right; }
    .col-price { width: 10%; text-align: right; }
    .col-status { width: 10%; text-align: center; }
    .col-time { width: 15%; }

    .side-buy {
      color: #2ecc71;
      font-weight: 600;
    }

    .side-sell {
      color: #e74c3c;
      font-weight: 600;
    }

    .fill-pct {
      color: #999;
      font-size: 11px;
    }

    .status-badge {
      display: inline-block;
      padding: 2px 6px;
      border-radius: 3px;
      font-weight: 600;
      font-size: 11px;
    }

    .badge-new {
      background: #3498db;
      color: white;
    }

    .badge-partial {
      background: #f39c12;
      color: white;
    }

    .badge-filled {
      background: #2ecc71;
      color: white;
    }

    .badge-cancelled {
      background: #95a5a6;
      color: white;
    }

    .orders-viewport {
      flex: 1;
      overflow-y: auto;
    }
  `]
})
export class OrdersComponent implements OnInit, OnDestroy {
  allOrders: Order[] = [];
  filteredOrders: Order[] = [];
  availableSymbols: string[] = [];
  selectedStatus: string = '';
  selectedSymbol: string = '';

  private destroy$ = new Subject<void>();
  private mockOrders: Order[] = []; // In-memory store for orders

  constructor(private orderStore: OrderStoreService) {}

  ngOnInit(): void {
    // Subscribe to trades to build order status
    this.orderStore.getRecentTrades$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(trades => {
        this.updateOrdersFromTrades(trades);
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private updateOrdersFromTrades(trades: any[]): void {
    // Build order map from trades
    const orderMap = new Map<string, Order>();

    // Initialize with bootstrap orders (from matching engine startup)
    // For now, we simulate; in production this would come from order service

    // Update with executed trades
    trades.forEach(trade => {
      // Update buy-side order
      if (trade.buyOrderId) {
        const buyOrder = orderMap.get(trade.buyOrderId) || {
          orderId: trade.buyOrderId,
          symbol: trade.symbol,
          side: 'BUY',
          quantity: trade.quantity || 0,
          price: trade.price || 0,
          filledQty: 0,
          status: 'NEW',
          lastUpdated: new Date().toISOString()
        };
        buyOrder.filledQty = (buyOrder.filledQty || 0) + (trade.quantity || 0);
        buyOrder.status = buyOrder.filledQty >= buyOrder.quantity ? 'FILLED' : 'PARTIAL';
        buyOrder.lastUpdated = trade.timestamp || new Date().toISOString();
        orderMap.set(trade.buyOrderId, buyOrder);
      }

      // Update sell-side order
      if (trade.sellOrderId) {
        const sellOrder = orderMap.get(trade.sellOrderId) || {
          orderId: trade.sellOrderId,
          symbol: trade.symbol,
          side: 'SELL',
          quantity: trade.quantity || 0,
          price: trade.price || 0,
          filledQty: 0,
          status: 'NEW',
          lastUpdated: new Date().toISOString()
        };
        sellOrder.filledQty = (sellOrder.filledQty || 0) + (trade.quantity || 0);
        sellOrder.status = sellOrder.filledQty >= sellOrder.quantity ? 'FILLED' : 'PARTIAL';
        sellOrder.lastUpdated = trade.timestamp || new Date().toISOString();
        orderMap.set(trade.sellOrderId, sellOrder);
      }
    });

    this.allOrders = Array.from(orderMap.values()).sort(
      (a, b) => new Date(b.lastUpdated || '').getTime() - new Date(a.lastUpdated || '').getTime()
    );

    this.updateAvailableSymbols();
    this.applyFilters();
  }

  private updateAvailableSymbols(): void {
    const symbols = new Set(this.allOrders.map(o => o.symbol));
    this.availableSymbols = Array.from(symbols).sort();
  }

  filterByStatus(event: any): void {
    this.selectedStatus = (event.target as HTMLSelectElement).value;
    this.applyFilters();
  }

  filterBySymbol(event: any): void {
    this.selectedSymbol = (event.target as HTMLSelectElement).value;
    this.applyFilters();
  }

  private applyFilters(): void {
    let filtered = this.allOrders;

    if (this.selectedStatus) {
      filtered = filtered.filter(o => o.status === this.selectedStatus);
    }

    if (this.selectedSymbol) {
      filtered = filtered.filter(o => o.symbol === this.selectedSymbol);
    }

    this.filteredOrders = filtered;
  }

  getSideClass(side: string): string {
    return side.toUpperCase() === 'BUY' ? 'side-buy' : 'side-sell';
  }

  formatPrice(price: number): string {
    return typeof price === 'number' ? price.toFixed(2) : '0.00';
  }

  formatTime(timeStr?: string): string {
    if (!timeStr) return '-';
    try {
      const date = new Date(timeStr);
      if (isNaN(date.getTime())) return '-';
      return date.toLocaleTimeString('en-US', { hour12: false, hour: '2-digit', minute: '2-digit', second: '2-digit' });
    } catch {
      return '-';
    }
  }

  getFillPercent(order: Order): number {
    if (order.quantity === 0) return 0;
    return Math.round((order.filledQty / order.quantity) * 100);
  }
}
