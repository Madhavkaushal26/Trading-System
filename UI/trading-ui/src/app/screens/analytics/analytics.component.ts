import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NgxEchartsDirective } from 'ngx-echarts';
import { OrderStoreService } from '../../core/services/order-store.service';
import { TradeEvent } from '../../core/models/trade-event.model';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import type { EChartsOption } from 'echarts';

@Component({
  selector: 'app-analytics',
  standalone: true,
  imports: [CommonModule, NgxEchartsDirective],
  templateUrl: './analytics.component.html',
  styleUrls: ['./analytics.component.css']
})
export class AnalyticsComponent implements OnInit, OnDestroy {
  recentTrades:     TradeEvent[] = [];
  availableSymbols: string[]     = [];
  selectedSymbol    = '';

  /* ECharts base options — styling defined once */
  lineChartOption: EChartsOption = this.buildLineOption();
  barChartOption:  EChartsOption = this.buildBarOption();

  /* ECharts merge patches — data updated on every tick */
  lineChartMerge: EChartsOption = {};
  barChartMerge:  EChartsOption = {};

  /* KPI summary tiles */
  kpi = { totalTrades: 0, totalVolume: 0, avgPrice: 0, maxPrice: 0 };

  private destroy$ = new Subject<void>();

  constructor(private orderStore: OrderStoreService) {}

  ngOnInit(): void {
    this.orderStore.getRecentTrades$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(trades => {
        this.recentTrades = trades;
        this.updateAvailableSymbols();
        if (!this.selectedSymbol && this.availableSymbols.length > 0) {
          this.selectedSymbol = this.availableSymbols[0];
        }
        this.updateCharts();
        this.updateKpi();
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  onSymbolChange(event: Event): void {
    this.selectedSymbol = (event.target as HTMLSelectElement).value;
    this.updateCharts();
    this.updateKpi();
  }

  private updateAvailableSymbols(): void {
    this.availableSymbols = Array.from(new Set(this.recentTrades.map(t => t.symbol))).sort();
  }

  private updateCharts(): void {
    this.updateLineChart();
    this.updateBarChart();
  }

  private updateLineChart(): void {
    const last50 = this.recentTrades
      .filter(t => t.symbol === this.selectedSymbol)
      .slice(0, 50)
      .reverse();

    this.lineChartMerge = {
      xAxis:  { data: last50.map((_, i) => i + 1) },
      series: [{ data: last50.map(t => +(t.price ?? 0)) }]
    };
  }

  private updateBarChart(): void {
    const volBySymbol: Record<string, number> = {};
    this.recentTrades.forEach(t => {
      volBySymbol[t.symbol] = (volBySymbol[t.symbol] ?? 0) + +(t.quantity ?? 0);
    });

    const symbols = Object.keys(volBySymbol).sort();
    const volumes = symbols.map(s => volBySymbol[s]);

    this.barChartMerge = {
      yAxis:  { data: symbols },
      series: [{
        data: volumes,
        itemStyle: {
          color: (p: any) => p.name === this.selectedSymbol
            ? '#10B981'
            : 'rgba(255,255,255,0.12)'
        }
      }]
    };
  }

  private updateKpi(): void {
    const symbolTrades = this.recentTrades.filter(t => t.symbol === this.selectedSymbol);
    const prices = symbolTrades.map(t => +(t.price ?? t.execPrice ?? 0)).filter(p => p > 0);
    this.kpi = {
      totalTrades: symbolTrades.length,
      totalVolume: symbolTrades.reduce((s, t) => s + +(t.quantity ?? 0), 0),
      avgPrice:    prices.length ? prices.reduce((a, b) => a + b, 0) / prices.length : 0,
      maxPrice:    prices.length ? Math.max(...prices) : 0
    };
  }

  /* ─── ECharts Factory ─────────────────────────────────── */
  private buildLineOption(): EChartsOption {
    return {
      animation: true,
      animationDuration: 200,
      backgroundColor: 'transparent',
      grid: { left: 52, right: 12, top: 12, bottom: 32 },
      xAxis: {
        type: 'category',
        data: [],
        axisTick:  { show: false },
        axisLine:  { lineStyle: { color: 'rgba(255,255,255,0.06)' } },
        axisLabel: { color: '#3F3F46', fontFamily: 'JetBrains Mono', fontSize: 10 },
        splitLine: { show: false }
      },
      yAxis: {
        type: 'value',
        position: 'right',
        axisTick:  { show: false },
        axisLine:  { show: false },
        axisLabel: { color: '#3F3F46', fontFamily: 'JetBrains Mono', fontSize: 10, formatter: '{value}' },
        splitLine: { lineStyle: { color: 'rgba(255,255,255,0.04)', type: 'dashed' } }
      },
      series: [{
        type: 'line',
        smooth: 0.4,
        data: [],
        symbol: 'none',
        lineStyle: { color: '#10B981', width: 1.8 },
        itemStyle: { color: '#10B981' },
        areaStyle: {
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(16,185,129,0.25)' },
              { offset: 1, color: 'rgba(16,185,129,0.00)' }
            ]
          }
        }
      }],
      tooltip: {
        trigger: 'axis',
        backgroundColor: 'rgba(17,17,19,0.95)',
        borderColor:     'rgba(255,255,255,0.10)',
        borderWidth: 1,
        textStyle: { color: '#F4F4F5', fontFamily: 'JetBrains Mono', fontSize: 11 },
        axisPointer: { lineStyle: { color: 'rgba(16,185,129,0.4)' } }
      }
    };
  }

  private buildBarOption(): EChartsOption {
    return {
      animation: true,
      animationDuration: 300,
      backgroundColor: 'transparent',
      grid: { left: 80, right: 16, top: 8, bottom: 24 },
      xAxis: {
        type: 'value',
        axisTick:  { show: false },
        axisLine:  { show: false },
        axisLabel: { color: '#3F3F46', fontFamily: 'JetBrains Mono', fontSize: 10 },
        splitLine: { lineStyle: { color: 'rgba(255,255,255,0.04)', type: 'dashed' } }
      },
      yAxis: {
        type: 'category',
        data: [],
        axisTick:  { show: false },
        axisLine:  { show: false },
        axisLabel: { color: '#71717A', fontFamily: 'JetBrains Mono', fontSize: 11 }
      },
      series: [{
        type: 'bar',
        data: [],
        barMaxWidth: 18,
        itemStyle: { color: 'rgba(255,255,255,0.12)', borderRadius: [0, 4, 4, 0] as any }
      }],
      tooltip: {
        trigger: 'axis',
        backgroundColor: 'rgba(17,17,19,0.95)',
        borderColor:     'rgba(255,255,255,0.10)',
        borderWidth: 1,
        textStyle: { color: '#F4F4F5', fontFamily: 'JetBrains Mono', fontSize: 11 }
      }
    };
  }
}
