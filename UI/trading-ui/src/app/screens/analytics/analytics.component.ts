import { Component, OnInit, OnDestroy, ViewChild, NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NgChartsModule } from 'ng2-charts';
import { ChartConfiguration } from 'chart.js';
import { OrderStoreService } from '../../core/services/order-store.service';
import { TradeEvent } from '../../core/models/trade-event.model';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-analytics',
  standalone: true,
  imports: [CommonModule, NgChartsModule],
  templateUrl: './analytics.component.html',
  styleUrls: ['./analytics.component.css']
})
export class AnalyticsComponent implements OnInit, OnDestroy {
  @ViewChild('lineChart') lineChart: any;
  @ViewChild('barChart') barChart: any;

  recentTrades: TradeEvent[] = [];
  availableSymbols: string[] = [];
  selectedSymbol: string = '';

  lineChartData: any;
  lineChartOptions: ChartConfiguration['options'];

  barChartData: any;
  barChartOptions: ChartConfiguration['options'];

  private destroy$ = new Subject<void>();

  constructor(private orderStore: OrderStoreService) {
    this.initializeChartOptions();
  }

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
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  onSymbolChange(event: any): void {
    const value = (event.target as HTMLSelectElement).value;
    this.selectedSymbol = value;
    this.updateCharts();
  }

  private updateAvailableSymbols(): void {
    const symbols = new Set(this.recentTrades.map(t => t.symbol));
    this.availableSymbols = Array.from(symbols).sort();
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

    const labels = last50.map((t, i) => i + 1);
    const prices = last50.map(t => t.price);  // Use 'price' not 'execPrice'

    this.lineChartData = {
      labels,
      datasets: [
        {
          label: `${this.selectedSymbol} Price`,
          data: prices,
          borderColor: '#00d4aa',
          backgroundColor: 'rgba(0, 212, 170, 0.05)',
          borderWidth: 1.5,
          fill: true,
          tension: 0.3,
          pointRadius: 2,
          pointBackgroundColor: '#00d4aa',
          pointBorderColor: '#00d4aa'
        }
      ]
    };

    if (this.lineChart) {
      this.lineChart.chart?.update();
    }
  }

  private updateBarChart(): void {
    const volumeBySymbol: { [key: string]: number } = {};

    this.recentTrades.forEach(trade => {
      if (!volumeBySymbol[trade.symbol]) {
        volumeBySymbol[trade.symbol] = 0;
      }
      volumeBySymbol[trade.symbol] += (trade.quantity || 0);  // Use 'quantity' not 'execQty'
    });

    const symbols = Object.keys(volumeBySymbol).sort();
    const volumes = symbols.map(s => volumeBySymbol[s]);

    this.barChartData = {
      labels: symbols,
      datasets: [
        {
          label: 'Trade Volume',
          data: volumes,
          backgroundColor: symbols.map(s => s === this.selectedSymbol ? '#00d4aa' : '#a0a0a0'),
          borderColor: '#1a1a1a',
          borderWidth: 1
        }
      ]
    };

    if (this.barChart) {
      this.barChart.chart?.update();
    }
  }

  private initializeChartOptions(): void {
    const commonOptions = {
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: {
          display: true,
          labels: {
            color: '#e0e0e0',
            font: { family: "'Roboto Mono', monospace", size: 11 }
          }
        },
        tooltip: {
          backgroundColor: 'rgba(0, 0, 0, 0.8)',
          titleColor: '#00d4aa',
          bodyColor: '#e0e0e0',
          borderColor: '#00d4aa',
          borderWidth: 1
        }
      },
      scales: {
        x: {
          ticks: { color: '#a0a0a0', font: { family: "'Roboto Mono', monospace", size: 10 } },
          grid: { color: 'rgba(255, 255, 255, 0.05)' }
        },
        y: {
          ticks: { color: '#a0a0a0', font: { family: "'Roboto Mono', monospace", size: 10 } },
          grid: { color: 'rgba(255, 255, 255, 0.05)' }
        }
      }
    };

    this.lineChartOptions = { ...commonOptions } as ChartConfiguration['options'];
    this.barChartOptions = { ...commonOptions } as ChartConfiguration['options'];
  }
}
