import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { trigger, transition, style, animate } from '@angular/animations';
import { OrderStoreService } from '../../core/services/order-store.service';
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
    private orderStore: OrderStoreService
  ) {}

  ngOnInit(): void {
    // Subscribe to live trades from WebSocket ONLY
    // (bootstrap orders are in-memory in matching engine, not executed trades)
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
    // Filter 1: Only show trades with complete data (not catch-up with null timestamps)
    const completeTrades = this.recentTrades.filter(trade => {
      const hasTimestamp = trade.matchedAt || trade.timestamp;
      const hasQty = trade.quantity !== null && trade.quantity !== undefined;
      const hasPrice = trade.price !== null && trade.price !== undefined;
      return hasTimestamp && hasQty && hasPrice;
    });

    // Filter 2: Apply symbol filter if selected
    if (this.selectedSymbol) {
      this.filteredTrades = completeTrades.filter(
        trade => trade.symbol === this.selectedSymbol
      );
    } else {
      this.filteredTrades = completeTrades;
    }
  }

  private updateAvailableSymbols(): void {
    const symbols = new Set(this.recentTrades.map(t => t.symbol));
    this.availableSymbols = Array.from(symbols).sort();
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
      
      // Use UTC methods to avoid browser timezone conversion
      const month = String(date.getUTCMonth() + 1).padStart(2, '0');
      const day = String(date.getUTCDate()).padStart(2, '0');
      const hours = String(date.getUTCHours()).padStart(2, '0');
      const minutes = String(date.getUTCMinutes()).padStart(2, '0');
      const seconds = String(date.getUTCSeconds()).padStart(2, '0');
      return `${month}/${day} ${hours}:${minutes}:${seconds}`;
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
      // Use UTC methods to avoid browser timezone conversion
      const hours = String(date.getUTCHours()).padStart(2, '0');
      const minutes = String(date.getUTCMinutes()).padStart(2, '0');
      const seconds = String(date.getUTCSeconds()).padStart(2, '0');
      return `${hours}:${minutes}:${seconds}`;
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
    if (!side) return '';
    const upper = side.toUpperCase();
    if (upper === 'BUY') return 'side-buy';
    if (upper === 'SELL') return 'side-sell';
    if (upper === 'MATCH') return 'side-match';
    return '';
  }
}
