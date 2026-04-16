import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule, AsyncPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { NgxEchartsDirective } from 'ngx-echarts';
import { Subject, Observable } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { OrderStoreService } from '../../core/services/order-store.service';
import { ApiClientService } from '../../core/services/api-client.service';
import { MarketFeedService } from '../../core/services/market-feed.service';
import { TradeEvent } from '../../core/models/trade-event.model';
import { OptionPriceEvent } from '../../core/models/option-price-event.model';
import { ObsidianRevealDirective } from '../../core/directives/obsidian-reveal.directive';
import { SkeletonRowsComponent } from '../../core/components/skeleton-rows/skeleton-rows.component';
import type { EChartsOption } from 'echarts';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink, NgxEchartsDirective, ObsidianRevealDirective, SkeletonRowsComponent],
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.css']
})
export class DashboardComponent implements OnInit, OnDestroy {
  /* ── Live data ── */
  previewTrades: TradeEvent[]        = [];
  previewOptions: OptionPriceEvent[] = [];

  /* ── Order stats ── */
  orderStats = { total: 0, filled: 0, partial: 0, cancelled: 0, newest: 0 };

  /* ── Dynamic connection status for hero badge ── */
  connectionStatus$!: Observable<string>;

  /* ── Sparkline (mini chart in Analytics card) ── */
  sparklineSymbol = '';
  sparklineOption: EChartsOption = this.buildSparklineOption([]);
  sparklineMerge:  EChartsOption = {};

  private destroy$ = new Subject<void>();

  constructor(
    private orderStore: OrderStoreService,
    private apiClient: ApiClientService,
    private marketFeed: MarketFeedService
  ) {}


  ngOnInit(): void {
    this.connectionStatus$ = this.marketFeed.getConnectionStatus();
    /* ── Live trade stream → blotter preview + sparkline ── */
    this.orderStore.getRecentTrades$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(trades => {
        this.previewTrades = trades
          .filter(t => (t.matchedAt || t.timestamp) && t.price)
          .slice(0, 7);

        if (trades.length > 0 && !this.sparklineSymbol) {
          this.sparklineSymbol = trades[0].symbol;
        }

        const sparkData = trades
          .filter(t => t.symbol === this.sparklineSymbol && (t.execPrice ?? t.price))
          .slice(0, 40)
          .reverse();

        this.sparklineMerge = {
          xAxis:  { data: sparkData.map((_, i) => i) },
          series: [{ data: sparkData.map(t => +(t.execPrice ?? t.price ?? 0)) }]
        };
      });

    /* ── Options stream → pricing preview ── */
    this.orderStore.getLatestOptions$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(options => {
        this.previewOptions = Array.from(options.values()).slice(0, 5);
      });

    /* ── REST orders → status counts ── */
    this.apiClient.getRecentOrders(200)
      .pipe(takeUntil(this.destroy$))
      .subscribe(orders => {
        const filled    = orders.filter(o => o.status === 'FILLED').length;
        const cancelled = orders.filter(o => (o.status ?? '').toUpperCase().includes('CANCEL')).length;
        const partial   = orders.filter(o =>
          (o.cumQty ?? 0) > 0 &&
          (o.cumQty ?? 0) < (o.quantity ?? 1) &&
          !(o.status ?? '').toUpperCase().includes('CANCEL')
        ).length;

        this.orderStats = {
          total:     orders.length,
          filled,
          partial,
          cancelled,
          newest: orders.filter(o => o.status === 'NEW').length
        };
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  /* ── Helpers ── */
  getTradeTime(t: TradeEvent): string {
    const raw = t.matchedAt ?? t.timestamp ?? '';
    if (!raw) return '-';
    try {
      const d = new Date(raw);
      if (isNaN(d.getTime())) return raw.split('T')[1]?.split('.')[0] ?? '-';
      return `${String(d.getUTCHours()).padStart(2,'0')}:${String(d.getUTCMinutes()).padStart(2,'0')}:${String(d.getUTCSeconds()).padStart(2,'0')}`;
    } catch { return '-'; }
  }

  getTradePrice(t: TradeEvent): string {
    const v = t.execPrice ?? t.price ?? 0;
    return (+v).toFixed(2);
  }

  getTradeQty(t: TradeEvent): number | string {
    return t.execQty ?? t.quantity ?? '-';
  }

  getTradeValue(t: TradeEvent): string {
    const price = +(t.execPrice ?? t.price ?? 0);
    const qty   = +(t.execQty  ?? t.quantity ?? 0);
    return (price * qty).toFixed(0);
  }

  formatPrice(n: number): string {
    return n.toFixed(2);
  }

  getSymbolLabel(s: OptionPriceEvent): string {
    return s.symbol ?? s.contractId?.split('_')[0] ?? '-';
  }

  /* ── ECharts sparkline factory ── */
  private buildSparklineOption(data: number[]): EChartsOption {
    return {
      animation: true,
      backgroundColor: 'transparent',
      grid: { top: 2, right: 2, bottom: 2, left: 2 },
      xAxis:  { type: 'category', show: false, data: data.map((_,i) => i) },
      yAxis:  { type: 'value',    show: false, scale: true },
      series: [{
        type: 'line',
        smooth: 0.5,
        data,
        symbol: 'none',
        lineStyle: { color: '#10B981', width: 2 },
        areaStyle: {
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(16,185,129,0.3)' },
              { offset: 1, color: 'rgba(16,185,129,0.0)' }
            ]
          }
        }
      }]
    };
  }
}
