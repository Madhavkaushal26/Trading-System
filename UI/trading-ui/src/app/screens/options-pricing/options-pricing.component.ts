import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { trigger, transition, style, animate } from '@angular/animations';
import { OrderStoreService } from '../../core/services/order-store.service';
import { ApiClientService } from '../../core/services/api-client.service';
import { OptionPricingService } from '../../core/services/option-pricing.service';
import { OptionPriceEvent } from '../../core/models/option-price-event.model';
import { Subject, timer, interval } from 'rxjs';
import { take, takeUntil, switchMap } from 'rxjs/operators';

@Component({
  selector: 'app-options-pricing',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './options-pricing.component.html',
  styleUrls: ['./options-pricing.component.css'],
  animations: [
    trigger('cardEnter', [
      transition(':enter', [
        style({ opacity: 0, transform: 'translateY(12px) scale(0.98)' }),
        animate('340ms cubic-bezier(0.16,1,0.3,1)', style({ opacity: 1, transform: 'translateY(0) scale(1)' }))
      ])
    ])
  ]
})
export class OptionsPricingComponent implements OnInit, OnDestroy {
  optionsBySymbol: Map<string, OptionPriceEvent> = new Map();
  sortedSymbols:   string[] = [];
  recentUpdates:   Set<string> = new Set();
  priceDeltas:     Map<string, { call: number; put: number; spot: number }> = new Map();
  isLoading: boolean = true;

  private destroy$ = new Subject<void>();

  constructor(
    private orderStore: OrderStoreService,
    private apiClient: ApiClientService,
    private optionPricing: OptionPricingService
  ) {}

  ngOnInit(): void {
    // Load today's orders and calculate option prices
    this.loadAndCalculateOptions();

    // Refresh prices every 30 seconds based on updated order data
    interval(30000)
      .pipe(
        switchMap(() => this.apiClient.getTodaysOrders()),
        takeUntil(this.destroy$)
      )
      .subscribe(orders => {
        this.updateOptionsFromOrders(orders);
      });
  }

  /**
   * Load today's orders and calculate option prices from them.
   */
  private loadAndCalculateOptions(): void {
    this.isLoading = true;
    this.apiClient.getTodaysOrders()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (orders) => {
          this.updateOptionsFromOrders(orders);
          this.isLoading = false;
        },
        error: (err) => {
          // Fallback to WebSocket if API fails
          this.subscribeToWebSocketPrices();
          this.isLoading = false;
        }
      });
  }

  /**
   * Update option prices based on order history.
   */
  private updateOptionsFromOrders(orders: any[]): void {
    // Convert orders to format needed by pricing service
    const ordersForPricing = orders.map(o => ({
      symbol: o.symbol,
      price: typeof o.price === 'number' ? o.price : parseFloat(o.price),
      quantity: typeof o.quantity === 'number' ? o.quantity : parseFloat(o.quantity),
      timestamp: o.timestamp
    }));

    // Calculate option prices
    const calculatedPrices = this.optionPricing.calculateOptionPrices(ordersForPricing);

    // Update display with calculated prices
    calculatedPrices.forEach((option, contractId) => {
      const old = this.optionsBySymbol.get(contractId);
      if (old) {
        if (old.callPrice !== option.callPrice ||
            old.putPrice  !== option.putPrice  ||
            old.spotPrice !== option.spotPrice) {
          this.triggerPulse(contractId);
          this.priceDeltas.set(contractId, {
            call: option.callPrice - old.callPrice,
            put:  option.putPrice  - old.putPrice,
            spot: option.spotPrice - old.spotPrice
          });
        }
      } else {
        this.triggerPulse(contractId);
      }
      this.optionsBySymbol.set(contractId, option);
    });

    this.updateSortedSymbols();
  }

  /**
   * Fallback: Subscribe to WebSocket prices if API loading fails.
   */
  private subscribeToWebSocketPrices(): void {
    this.orderStore.getLatestOptions$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(options => {
        options.forEach((option, key) => {
          const old = this.optionsBySymbol.get(key);
          if (old) {
            if (old.callPrice !== option.callPrice ||
                old.putPrice  !== option.putPrice  ||
                old.spotPrice !== option.spotPrice) {
              this.triggerPulse(key);
              this.priceDeltas.set(key, {
                call: option.callPrice - old.callPrice,
                put:  option.putPrice  - old.putPrice,
                spot: option.spotPrice - old.spotPrice
              });
            }
          } else {
            this.triggerPulse(key);
          }
        });
        this.optionsBySymbol = new Map(options);
        this.updateSortedSymbols();
      });
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private updateSortedSymbols(): void {
    this.sortedSymbols = Array.from(this.optionsBySymbol.keys()).sort();
  }

  /* Fixed: use RxJS timer instead of setTimeout (zone-aware) */
  private triggerPulse(key: string): void {
    this.recentUpdates.add(key);
    timer(700).pipe(take(1)).subscribe(() => this.recentUpdates.delete(key));
  }

  hasPulse(key: string):     boolean { return this.recentUpdates.has(key); }
  getOptionData(s: string):  OptionPriceEvent | undefined { return this.optionsBySymbol.get(s); }

  formatPrice(price: number): string { return (+price).toFixed(2); }

  getDelta(key: string, field: 'call' | 'put' | 'spot'): number {
    return this.priceDeltas.get(key)?.[field] ?? 0;
  }

  getDeltaClass(v: number): string {
    if (v > 0) return 'delta-up';
    if (v < 0) return 'delta-down';
    return '';
  }

  getDeltaArrow(v: number): string {
    if (v > 0) return '▲';
    if (v < 0) return '▼';
    return '–';
  }

  formatTime(timeStr: string): string {
    if (!timeStr) return '-';
    try {
      const d = new Date(timeStr);
      if (isNaN(d.getTime())) return timeStr.split('T')[1]?.split('.')[0] ?? '-';
      return `${String(d.getUTCHours()).padStart(2,'0')}:${String(d.getUTCMinutes()).padStart(2,'0')}:${String(d.getUTCSeconds()).padStart(2,'0')}`;
    } catch { return '-'; }
  }

  getContractType(symbol: string): string {
    if (symbol.includes('CALL')) return 'CALL';
    if (symbol.includes('PUT'))  return 'PUT';
    return '—';
  }

  getStrike(symbol: string): string {
    const parts = symbol.split('_');
    return parts.length > 1 ? parts[1] : '—';
  }
}
