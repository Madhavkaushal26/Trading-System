import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { OrderStoreService } from '../../core/services/order-store.service';
import { ApiClientService } from '../../core/services/api-client.service';
import { SkeletonRowsComponent } from '../../core/components/skeleton-rows/skeleton-rows.component';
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
  imports: [CommonModule, ScrollingModule, SkeletonRowsComponent],
  templateUrl: './orders.component.html',
  styleUrls: ['./orders.component.css']
})
export class OrdersComponent implements OnInit, OnDestroy {
  allOrders:      Order[] = [];
  filteredOrders: Order[] = [];
  availableSymbols: string[] = [];
  selectedStatus = '';
  selectedSymbol = '';
  userTimezone   = 'UTC';

  private destroy$ = new Subject<void>();

  constructor(
    private orderStore: OrderStoreService,
    private apiClient: ApiClientService
  ) {}

  ngOnInit(): void {
    this.loadOrders();

    interval(5000)
      .pipe(
        switchMap(() => this.apiClient.getRecentOrders(200)),
        takeUntil(this.destroy$)
      )
      .subscribe(
        orders => this.updateOrdersFromApi(orders),
        err    => console.error('Error fetching orders:', err)
      );
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private loadOrders(): void {
    this.apiClient.getRecentOrders(200).subscribe(
      orders => this.updateOrdersFromApi(orders),
      err    => console.error('Error loading orders:', err)
    );
  }

  private updateOrdersFromApi(apiOrders: any[]): void {
    this.allOrders = apiOrders.map(o => ({
      orderId:     o.orderId   || '',
      clOrdId:     o.clOrdId  || '',
      symbol:      o.symbol   || '',
      side:        this.normalizeSide(o.side),
      quantity:    o.quantity || 0,
      price:       o.price    || 0,
      status:      this.mapBackendStatus(o.status, o.cumQty, o.quantity),
      filledQty:   o.cumQty   || 0,
      cumQty:      o.cumQty   || 0,
      timestamp:   o.timestamp,
      lastUpdated: o.lastExecTime || o.timestamp || new Date().toISOString()
    })).sort((a, b) =>
      new Date(b.timestamp || '').getTime() - new Date(a.timestamp || '').getTime()
    );

    this.updateAvailableSymbols();
    this.applyFilters();
  }

  private normalizeSide(side: any): string {
    if (!side) return 'UNKNOWN';
    if (typeof side === 'string') {
      const u = side.toUpperCase();
      if (u === 'BUY' || side === '1') return 'BUY';
      if (u === 'SELL' || side === '2') return 'SELL';
      return u;
    }
    if (typeof side === 'number') return side === 1 ? 'BUY' : side === 2 ? 'SELL' : 'UNKNOWN';
    return String(side).toUpperCase();
  }

  private mapBackendStatus(bs: string, cumQty: number, qty: number): 'NEW' | 'PARTIAL' | 'FILLED' | 'CANCELLED' {
    if (!bs) {
      if (cumQty === 0)  return 'NEW';
      if (cumQty >= qty) return 'FILLED';
      return 'PARTIAL';
    }
    const s = (bs || '').toUpperCase();
    if (s.includes('CANCEL'))                              return 'CANCELLED';
    if (s === 'FILLED' || (s.includes('FILL') && !s.includes('PARTIAL'))) return 'FILLED';
    if (s.includes('PARTIAL'))                             return 'PARTIAL';
    if (s === 'NEW')                                       return 'NEW';
    if (cumQty >= qty && qty > 0)                          return 'FILLED';
    if (cumQty > 0)                                        return 'PARTIAL';
    return 'NEW';
  }

  getSideClass(side: string): string {
    const n = this.normalizeSide(side);
    return n === 'BUY' ? 'side-buy' : 'side-sell';
  }

  private updateAvailableSymbols(): void {
    this.availableSymbols = Array.from(new Set(this.allOrders.map(o => o.symbol))).sort();
  }

  filterByStatus(event: Event): void {
    this.selectedStatus = (event.target as HTMLSelectElement).value;
    this.applyFilters();
  }

  filterBySymbol(event: Event): void {
    this.selectedSymbol = (event.target as HTMLSelectElement).value;
    this.applyFilters();
  }

  private applyFilters(): void {
    let f = this.allOrders;
    if (this.selectedStatus) f = f.filter(o => o.status === this.selectedStatus);
    if (this.selectedSymbol) f = f.filter(o => o.symbol === this.selectedSymbol);
    this.filteredOrders = f;
  }

  formatPrice(price: number): string {
    return typeof price === 'number' ? price.toFixed(2) : '0.00';
  }

  formatTime(timeStr?: string): string {
    if (!timeStr) return '-';
    try {
      const d = new Date(timeStr);
      if (isNaN(d.getTime())) return '-';
      if (this.userTimezone === 'IST') {
        const ist = new Date(d.getTime() + 5.5 * 60 * 60 * 1000);
        return `${String(ist.getUTCHours()).padStart(2,'0')}:${String(ist.getUTCMinutes()).padStart(2,'0')}:${String(ist.getUTCSeconds()).padStart(2,'0')} IST`;
      }
      return `${String(d.getUTCHours()).padStart(2,'0')}:${String(d.getUTCMinutes()).padStart(2,'0')}:${String(d.getUTCSeconds()).padStart(2,'0')} UTC`;
    } catch { return '-'; }
  }

  getFillPercent(o: Order): number {
    if (o.quantity === 0) return 0;
    return Math.round((o.filledQty / o.quantity) * 100);
  }

  trackByOrderId(_index: number, o: Order): string { return o.orderId; }

  toggleTimezone(): void {
    this.userTimezone = this.userTimezone === 'UTC' ? 'IST' : 'UTC';
    this.applyFilters();
  }

  getStatusBadgeClass(status: string): string {
    switch (status) {
      case 'NEW':       return 'badge-new';
      case 'PARTIAL':   return 'badge-partial';
      case 'FILLED':    return 'badge-filled';
      case 'CANCELLED': return 'badge-cancelled';
      default:          return '';
    }
  }
}
