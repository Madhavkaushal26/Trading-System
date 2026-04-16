import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ScrollingModule } from '@angular/cdk/scrolling';
import { trigger, transition, style, animate } from '@angular/animations';
import { OrderStoreService } from '../../core/services/order-store.service';
import { ApiClientService, Trade } from '../../core/services/api-client.service';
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
  private _filteredTrades: TradeEvent[] = [];
  availableSymbols: string[]   = [];
  selectedSymbol    = '';
  isPaused          = false;
  newRowIds         = new Set<string>();
  private readonly MAX_TRADES = 200;

  private destroy$ = new Subject<void>();

  constructor(
    private orderStore: OrderStoreService,
    private apiClient: ApiClientService
  ) {}

  /* SAFE GETTER: Always return a clean array, never undefined or with undefined items */
  get filteredTrades(): TradeEvent[] {
    if (!this._filteredTrades || !Array.isArray(this._filteredTrades)) {
      return [];
    }
    // Filter out any undefined items as final safeguard
    const clean = this._filteredTrades.filter(t => t && typeof t === 'object' && t.execId);
    return clean;
  }

  set filteredTrades(val: TradeEvent[]) {
    this._filteredTrades = val || [];
  }

  ngOnInit(): void {
    console.log('[LiveBlotter] Component initializing...');
    
    /* ═══════════════════════════════════════════════════════
       STEP 1: LOAD HISTORICAL TRADES (direct API call) ✅
       ═══════════════════════════════════════════════════════ */
    this.apiClient.getRecentTrades(500)
      .pipe(takeUntil(this.destroy$))
      .subscribe(
        (trades: Trade[]) => {
          console.log('[LiveBlotter] API Response:', { count: trades.length, sample: trades[0] });
          
          // Map Trade objects directly to TradeEvent
          const historicalTrades: TradeEvent[] = trades.map(trade => ({
            execId: trade.execId,
            buyOrderId: trade.buyOrderId || '',
            sellOrderId: trade.sellOrderId || '',
            symbol: trade.symbol,
            execPrice: trade.execPrice,
            execQty: trade.execQty,
            buyLeavesQty: trade.buyLeavesQty,
            sellLeavesQty: trade.sellLeavesQty,
            matchedAt: trade.matchedAt,
            side: 'MATCH',
            quantity: trade.execQty,
            price: trade.execPrice,
            orderId: trade.execId,
            timestamp: trade.matchedAt
          }));

          // Add historical trades to component
          const existingIds = new Set(this.recentTrades.map(t => t.execId));
          const newTrades = historicalTrades.filter(t => !existingIds.has(t.execId));
          this.recentTrades = [...newTrades, ...this.recentTrades].slice(0, this.MAX_TRADES);
          
          console.log('[LiveBlotter] Loaded historical trades:', { 
            count: this.recentTrades.length,
            sample: this.recentTrades[0]
          });
          
          this.updateFilteredTrades();
          this.updateAvailableSymbols();
        },
        error => {
          console.warn('[LiveBlotter] Could not load historical trades from API:', error);
          // Continue even if fails - live trades will still come through
        }
      );

    /* ═══════════════════════════════════════════════════════
       STEP 2: SUBSCRIBE TO LIVE TRADES (WebSocket via OrderStore) ✅
       ═══════════════════════════════════════════════════════ */
    this.orderStore.getRecentTrades$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(trades => {
        if (this.isPaused) return;
        
        if (!trades || !Array.isArray(trades)) {
          console.warn('[LiveBlotter] Invalid trades array:', trades);
          return;
        }
        
        console.log('[LiveBlotter] Live trades from OrderStore:', { 
          count: trades.length,
          sample: trades[0]
        });
        
        // Merge with existing trades, deduplicate by execId
        const existingIds = new Set(this.recentTrades.map(t => t.execId));
        const incomingTrades = trades.filter(t => !existingIds.has(t.execId));
        this.recentTrades = [...incomingTrades, ...this.recentTrades].slice(0, this.MAX_TRADES);
        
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
    /* Re-filter when symbol changes */
    this.updateFilteredTrades();
  }

  isNewRow(trade: TradeEvent | undefined): boolean {
    if (!trade) return false;
    return this.newRowIds.has(this.getTradeId(trade));
  }

  private updateFilteredTrades(): void {
    /* Filter: Only show trades with complete data (same as old component) */
    const completeTrades = this.recentTrades.filter(trade => {
      const hasTimestamp = trade.matchedAt !== null && trade.matchedAt !== undefined;
      const hasQty = trade.execQty !== null && trade.execQty !== undefined;
      const hasPrice = trade.execPrice !== null && trade.execPrice !== undefined;
      return hasTimestamp && hasQty && hasPrice;
    });

    /* Apply symbol filter if selected */
    if (this.selectedSymbol) {
      this.filteredTrades = completeTrades.filter(
        trade => trade.symbol === this.selectedSymbol
      );
    } else {
      this.filteredTrades = completeTrades;
    }

    console.log('[updateFilteredTrades] Result:', { 
      selectedSymbol: this.selectedSymbol,
      completeTrades: completeTrades.length,
      filteredCount: this.filteredTrades.length,
      sample: this.filteredTrades[0]
    });
  }

  private updateAvailableSymbols(): void {
    const symbols = new Set(this.recentTrades.map(t => t.symbol));
    this.availableSymbols = Array.from(symbols).sort();
    
    console.log('[updateAvailableSymbols] Available symbols:', this.availableSymbols);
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

  getQty(t: TradeEvent | undefined):    number | string { return t?.execQty   ?? t?.quantity ?? '-'; }
  getPrice(t: TradeEvent | undefined):  number | string { return t?.execPrice ?? t?.price    ?? 0; }
  getTime(t: TradeEvent | undefined):   string          { return t?.matchedAt ?? t?.timestamp ?? ''; }
  getTradeId(t: TradeEvent | undefined):string          { return t?.execId    ?? t?.orderId   ?? ''; }
  trackByTradeId(_index: number, trade: TradeEvent | undefined): string {
    if (!trade) {
      console.warn(`[trackByTradeId] Undefined item at index ${_index}`);
      return `undefined-${_index}`;
    }
    return trade.execId || `fallback-${_index}`;
  }

  getTradeSide(t: TradeEvent | undefined): string {
    if (!t) return 'MATCH';
    const s = (t.side ?? '').toUpperCase();
    return s || 'MATCH';
  }

  getSideClass(side: string): string {
    const u = side.toUpperCase();
    if (u === 'BUY')  return 'side-buy';
    if (u === 'SELL') return 'side-sell';
    return 'side-match';
  }

  getTradeValue(t: TradeEvent | undefined): string {
    if (!t) return '0';
    const price = +(t.execPrice ?? t.price ?? 0);
    const qty   = +(t.execQty  ?? t.quantity ?? 0);
    return (price * qty).toFixed(0);
  }
}
