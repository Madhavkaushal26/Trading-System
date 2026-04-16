import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { trigger, transition, style, animate } from '@angular/animations';
import { OrderStoreService } from '../../core/services/order-store.service';
import { TradeEvent } from '../../core/models/trade-event.model';
import { SkeletonRowsComponent } from '../../core/components/skeleton-rows/skeleton-rows.component';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-live-order-blotter',
  standalone: true,
  imports: [CommonModule, ScrollingModule, SkeletonRowsComponent],
  templateUrl: './live-order-blotter.component.html',
  styleUrls: ['./live-order-blotter.component.css'],
  animations: [
    trigger('rowEnter', [
      transition(':enter', [
        style({
          opacity: 0,
          transform: 'translateY(-8px)',
          boxShadow: '0 0 0 0 rgba(16,185,129,0)'
        }),
        animate('320ms cubic-bezier(0.16,1,0.3,1)', style({
          opacity: 1,
          transform: 'translateY(0)',
          boxShadow: '0 0 20px 0 rgba(16,185,129,0)'
        }))
      ])
    ])
  ]
})
export class LiveOrderBlotterComponent implements OnInit, OnDestroy {
  recentTrades:   TradeEvent[] = [];
  filteredTrades: TradeEvent[] = [];
  availableSymbols: string[]   = [];
  selectedSymbol    = '';
  isPaused          = false;
  newRowIds         = new Set<string>();

  private destroy$ = new Subject<void>();

  constructor(private orderStore: OrderStoreService) {}

  ngOnInit(): void {
    this.orderStore.getRecentTrades$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(trades => {
        if (this.isPaused) return;
        /* Flash newest row */
        if (trades.length > 0 && this.filteredTrades.length > 0) {
          const newId = this.getTradeId(trades[0]);
          const oldId = this.getTradeId(this.filteredTrades[0]);
          if (newId && newId !== oldId) {
            this.newRowIds.add(newId);
            setTimeout(() => this.newRowIds.delete(newId), 800);
          }
        }
        this.recentTrades = trades;
        this.updateFilteredTrades();
        this.updateAvailableSymbols();
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  togglePause(): void { this.isPaused = !this.isPaused; }

  onSymbolChange(event: Event): void {
    this.selectedSymbol = (event.target as HTMLSelectElement).value;
    this.updateFilteredTrades();
  }

  isNewRow(trade: TradeEvent): boolean {
    return this.newRowIds.has(this.getTradeId(trade));
  }

  private updateFilteredTrades(): void {
    const complete = this.recentTrades.filter(t =>
      (t.matchedAt || t.timestamp) &&
      t.quantity != null &&
      t.price    != null
    );
    this.filteredTrades = this.selectedSymbol
      ? complete.filter(t => t.symbol === this.selectedSymbol)
      : complete;
  }

  private updateAvailableSymbols(): void {
    this.availableSymbols = Array.from(new Set(this.recentTrades.map(t => t.symbol))).sort();
  }

  formatTime(timeStr: string): string {
    if (!timeStr) return '-';
    try {
      const d = new Date(timeStr);
      if (isNaN(d.getTime())) return timeStr.split('T')[1]?.split('.')[0] ?? timeStr;
      const ms = String(d.getUTCMilliseconds()).padStart(3, '0');
      return `${String(d.getUTCHours()).padStart(2,'0')}:${String(d.getUTCMinutes()).padStart(2,'0')}:${String(d.getUTCSeconds()).padStart(2,'0')}.${ms}`;
    } catch { return '-'; }
  }

  formatPrice(price: number | string): string {
    const n = typeof price === 'string' ? parseFloat(price) : price;
    return isNaN(n) ? '-' : n.toFixed(2);
  }

  getQty(t: TradeEvent):    number | string { return t.execQty   ?? t.quantity ?? '-'; }
  getPrice(t: TradeEvent):  number | string { return t.execPrice ?? t.price    ?? 0; }
  getTime(t: TradeEvent):   string          { return t.matchedAt ?? t.timestamp ?? ''; }
  getTradeId(t: TradeEvent):string          { return t.execId    ?? t.orderId   ?? ''; }
  trackByTradeId(_index: number, t: TradeEvent): string { return this.getTradeId(t); }

  getTradeSide(t: TradeEvent): string {
    const s = (t.side ?? '').toUpperCase();
    return s || 'MATCH';
  }

  getSideClass(side: string): string {
    const u = side.toUpperCase();
    if (u === 'BUY')  return 'side-buy';
    if (u === 'SELL') return 'side-sell';
    return 'side-match';
  }

  getTradeValue(t: TradeEvent): string {
    const price = +(t.execPrice ?? t.price ?? 0);
    const qty   = +(t.execQty  ?? t.quantity ?? 0);
    return (price * qty).toFixed(0);
  }
}
