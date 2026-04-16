import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { OrderStoreService } from '../../core/services/order-store.service';
import { ApiClientService } from '../../core/services/api-client.service';
import { Subject, interval } from 'rxjs';
import { takeUntil, switchMap } from 'rxjs/operators';

interface Order {
  orderId: string;
  clOrdId?: string;
  symbol: string;
  side: string;
  quantity: number;
  price: number;
  status: 'NEW' | 'PARTIAL' | 'FILLED' | 'CANCELLED';
  filledQty: number;
  cumQty?: number;
  timestamp?: string;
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
            <option value="PARTIAL">Partially Filled</option>
            <option value="FILLED">Complete</option>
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
          <button class="tz-toggle" (click)="toggleTimezone()">🌍 {{ userTimezone }}</button>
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

    .tz-toggle {
      margin-left: 16px;
      padding: 6px 12px;
      background: #3498db;
      color: white;
      border: none;
      border-radius: 4px;
      font-size: 12px;
      font-weight: 600;
      cursor: pointer;
      transition: background 0.2s;
    }

    .tz-toggle:hover {
      background: #2980b9;
    }
  `]
})
export class OrdersComponent implements OnInit, OnDestroy {
  allOrders: Order[] = [];
  filteredOrders: Order[] = [];
  availableSymbols: string[] = [];
  selectedStatus: string = '';
  selectedSymbol: string = '';
  userTimezone: string = 'UTC';

  private destroy$ = new Subject<void>();

  constructor(
    private orderStore: OrderStoreService,
    private apiClient: ApiClientService
  ) {}

  ngOnInit(): void {
    // Initial load of orders
    this.loadOrders();

    // Set up periodic refresh every 5 seconds
    interval(5000)
      .pipe(
        switchMap(() => this.apiClient.getRecentOrders(200)),
        takeUntil(this.destroy$)
      )
      .subscribe(
        (orders) => {
          this.updateOrdersFromApi(orders);
        },
        (error) => {
          console.error('Error fetching orders:', error);
        }
      );
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private loadOrders(): void {
    this.apiClient.getRecentOrders(200).subscribe(
      (orders) => {
        this.updateOrdersFromApi(orders);
      },
      (error) => {
        console.error('Error loading orders:', error);
      }
    );
  }

  private updateOrdersFromApi(apiOrders: any[]): void {
    // Log raw API response to debug missing fields
    console.log('Raw API Response:', JSON.stringify(apiOrders, null, 2));
    
    // Map API orders to UI orders, preserving all data from backend
    this.allOrders = apiOrders.map(order => {
      console.log(`Order ${order.orderId}: lastExecTime=${order.lastExecTime}, timestamp=${order.timestamp}`);
      return {
        orderId: order.orderId || '',
        clOrdId: order.clOrdId || '',
        symbol: order.symbol || '',
        side: this.normalizeSide(order.side), // Ensure side is BUY or SELL
        quantity: order.quantity || 0,
        price: order.price || 0,
        status: this.mapBackendStatus(order.status, order.cumQty, order.quantity),
        filledQty: order.cumQty || 0,
        cumQty: order.cumQty || 0,
        timestamp: order.timestamp ,
        lastUpdated: order.lastExecTime || order.timestamp || new Date().toISOString()
      };
    }).sort(
      (a, b) => new Date(b.timestamp || '').getTime() - new Date(a.timestamp || '').getTime()
    );

    this.updateAvailableSymbols();
    this.applyFilters();
  }

  private normalizeSide(side: any): string {
    if (!side) return 'UNKNOWN';
    // Handle both string 'BUY'/'SELL' and character '1'/'2' from backend
    if (typeof side === 'string') {
      const upper = side.toUpperCase();
      if (upper === 'BUY' || side === '1') return 'BUY';
      if (upper === 'SELL' || side === '2') return 'SELL';
      return upper;
    }
    if (typeof side === 'number') {
      return side === 1 ? 'BUY' : side === 2 ? 'SELL' : 'UNKNOWN';
    }
    return String(side).toUpperCase();
  }

  private mapBackendStatus(backendStatus: string, cumQty: number, quantity: number): 'NEW' | 'PARTIAL' | 'FILLED' | 'CANCELLED' {
    if (!backendStatus) {
      // Infer from cumQty if status not provided
      if (cumQty === 0) return 'NEW';
      if (cumQty >= quantity) return 'FILLED';
      return 'PARTIAL';
    }

    const status = (backendStatus || '').toUpperCase();
    if (status.includes('CANCEL')) return 'CANCELLED';
    if (status === 'FILLED' || status.includes('FILL') && !status.includes('PARTIAL')) return 'FILLED';
    if (status.includes('PARTIAL')) return 'PARTIAL';
    if (status === 'NEW') return 'NEW';

    // Fallback: infer from quantities
    if (cumQty >= quantity && quantity > 0) return 'FILLED';
    if (cumQty > 0) return 'PARTIAL';
    return 'NEW';
  }

  getSideClass(side: string): string {
    const normalized = this.normalizeSide(side);
    return normalized === 'BUY' ? 'side-buy' : 'side-sell';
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

  formatPrice(price: number): string {
    return typeof price === 'number' ? price.toFixed(2) : '0.00';
  }

  formatTime(timeStr?: string): string {
    if (!timeStr) return '-';
    try {
      const date = new Date(timeStr);
      if (isNaN(date.getTime())) return '-';
      
      if (this.userTimezone === 'IST') {
        // Convert UTC to IST (UTC+5:30)
        const istTime = new Date(date.getTime() + (5.5 * 60 * 60 * 1000));
        const hours = String(istTime.getUTCHours()).padStart(2, '0');
        const minutes = String(istTime.getUTCMinutes()).padStart(2, '0');
        const seconds = String(istTime.getUTCSeconds()).padStart(2, '0');
        return `${hours}:${minutes}:${seconds} IST`;
      } else {
        // UTC (default)
        const hours = String(date.getUTCHours()).padStart(2, '0');
        const minutes = String(date.getUTCMinutes()).padStart(2, '0');
        const seconds = String(date.getUTCSeconds()).padStart(2, '0');
        return `${hours}:${minutes}:${seconds} UTC`;
      }
    } catch {
      return '-';
    }
  }

  getFillPercent(order: Order): number {
    if (order.quantity === 0) return 0;
    return Math.round((order.filledQty / order.quantity) * 100);
  }

  toggleTimezone(): void {
    this.userTimezone = this.userTimezone === 'UTC' ? 'IST' : 'UTC';
    // Trigger re-render of times
    this.applyFilters();
  }
}
