import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { trigger, transition, style, animate } from '@angular/animations';
import { OrderStoreService } from '../../core/services/order-store.service';
import { ApiClientService } from '../../core/services/api-client.service';
import { TradeEvent } from '../../core/models/trade-event.model';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-live-order-blotter',
  standalone: true,
  imports: [CommonModule, ScrollingModule],
  templateUrl: './live-order-blotter.component.html',
  styleUrls: ['./live-order-blotter.component.css'],
  animations: [
    trigger('slideIn', [
      transition(':enter', [
        style({ transform: 'translateY(-20px)', opacity: 0 }),
        animate('300ms ease-out', style({ transform: 'translateY(0)', opacity: 1 }))
      ])
    ])
  ]
})
export class LiveOrderBlotterComponent implements OnInit, OnDestroy {
  recentTrades: TradeEvent[] = [];
  filteredTrades: TradeEvent[] = [];
  availableSymbols: string[] = [];
  selectedSymbol: string = '';
  isPaused: boolean = false;

  private destroy$ = new Subject<void>();

  constructor(
    private orderStore: OrderStoreService,
    private apiClient: ApiClientService
  ) {}

  ngOnInit(): void {
    // Load existing orders from database on startup
    this.loadExistingOrders();

    // Subscribe to live trades from WebSocket
    this.orderStore.getRecentTrades$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(trades => {
        if (!this.isPaused) {
          this.recentTrades = trades;
          this.updateFilteredTrades();
          this.updateAvailableSymbols();
        }
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  togglePause(): void {
    this.isPaused = !this.isPaused;
  }

  onSymbolChange(event: any): void {
    const value = (event.target as HTMLSelectElement).value;
    this.selectedSymbol = value;
    this.updateFilteredTrades();
  }

  private updateFilteredTrades(): void {
    if (this.selectedSymbol) {
      this.filteredTrades = this.recentTrades.filter(
        trade => trade.symbol === this.selectedSymbol
      );
    } else {
      this.filteredTrades = this.recentTrades;
    }
  }

  private updateAvailableSymbols(): void {
    const symbols = new Set(this.recentTrades.map(t => t.symbol));
    this.availableSymbols = Array.from(symbols).sort();
  }

  /**
   * Load existing orders from database on component initialization
   */
  private loadExistingOrders(): void {
    this.apiClient.getRecentOrders(100)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (orders) => {
          // Convert orders to trade events for display
          const trades: TradeEvent[] = orders.map(order => ({
            symbol: order.symbol,
            side: order.side === '1' ? 'BUY' : 'SELL',
            quantity: order.quantity,
            price: order.price,
            timestamp: order.timestamp || new Date().toISOString(),
            clOrdId: order.clOrdId,
            orderId: order.orderId,
            status: order.status,
            cumQty: order.cumQty || 0,
            leavesQty: order.leavesQty || order.quantity,
            avgPx: order.avgPx || 0
          }));

          // Prepend existing orders to recent trades (existing orders come first)
          const currentTrades = this.recentTrades;
          this.recentTrades = [...trades, ...currentTrades].slice(0, 200);
          this.updateFilteredTrades();
          this.updateAvailableSymbols();
        },
        error: (err) => {
          console.warn('Failed to load existing orders from database:', err);
          // Continue without existing orders - live orders will still work
        }
      });
  }

  formatDateTime(timeStr: string): string {
    if (!timeStr) return '-';
    try {
      // Handle ISO-8601 format strings (e.g., "2026-04-14T08:02:28.123456Z")
      const date = new Date(timeStr);
      
      // Check if date is valid
      if (isNaN(date.getTime())) {
        // Fallback: extract date and time from ISO string
        return timeStr.split('T').join(' ').split('.')[0] || timeStr;
      }
      
      const dateStr = date.toLocaleDateString('en-US', { month: '2-digit', day: '2-digit' });
      const timeStr2 = date.toLocaleTimeString('en-US', { 
        hour12: false, 
        hour: '2-digit', 
        minute: '2-digit', 
        second: '2-digit' 
      });
      return `${dateStr} ${timeStr2}`;
    } catch {
      // Last resort fallback
      return timeStr.split('T').join(' ').split('.')[0] || timeStr;
    }
  }

  formatTime(timeStr: string): string {
    if (!timeStr) return '-';
    try {
      const date = new Date(timeStr);
      if (isNaN(date.getTime())) {
        const timePart = timeStr.split('T')[1]?.split('.')[0];
        return timePart || timeStr;
      }
      return date.toLocaleTimeString('en-US', { 
        hour12: false, 
        hour: '2-digit', 
        minute: '2-digit', 
        second: '2-digit' 
      });
    } catch {
      const timePart = timeStr.split('T')[1]?.split('.')[0];
      return timePart || timeStr;
    }
  }

  formatPrice(price: number | string): string {
    if (!price && price !== 0) return '-';
    const numPrice = typeof price === 'string' ? parseFloat(price) : price;
    if (isNaN(numPrice)) return '-';
    return numPrice.toFixed(2);
  }

  getQty(trade: any): number | string {
    return trade.execQty ?? trade.quantity ?? '-';
  }

  getPrice(trade: any): number | string {
    return trade.execPrice ?? trade.price ?? 0;
  }

  getTime(trade: any): string {
    return trade.matchedAt ?? trade.timestamp ?? '';
  }

  getTradeId(trade: any): string {
    return trade.execId ?? trade.orderId ?? '';
  }

  getSideClass(side: string): string {
    return side === 'BUY' ? 'side-buy' : 'side-sell';
  }
}
