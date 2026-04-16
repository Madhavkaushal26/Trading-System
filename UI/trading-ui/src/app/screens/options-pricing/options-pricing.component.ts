import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { trigger, transition, style, animate } from '@angular/animations';
import { OrderStoreService } from '../../core/services/order-store.service';
import { OptionPriceEvent } from '../../core/models/option-price-event.model';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

@Component({
  selector: 'app-options-pricing',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './options-pricing.component.html',
  styleUrls: ['./options-pricing.component.css'],
  animations: [
    trigger('pulse', [
      transition(':enter', [
        style({ backgroundColor: '#ffeb3b' }),
        animate('500ms ease-out', style({ backgroundColor: 'var(--bg-secondary)' }))
      ])
    ])
  ]
})
export class OptionsPricingComponent implements OnInit, OnDestroy {
  optionsBySymbol: Map<string, OptionPriceEvent> = new Map();
  sortedSymbols: string[] = [];
  recentUpdates: Set<string> = new Set();

  private destroy$ = new Subject<void>();

  constructor(private orderStore: OrderStoreService) {}

  ngOnInit(): void {
    this.orderStore.getLatestOptions$()
      .pipe(takeUntil(this.destroy$))
      .subscribe(options => {
        options.forEach((option, key) => {
          if (this.optionsBySymbol.has(key)) {
            const oldOption = this.optionsBySymbol.get(key);
            if (oldOption && (
              oldOption.callPrice !== option.callPrice ||
              oldOption.putPrice !== option.putPrice ||
              oldOption.spotPrice !== option.spotPrice
            )) {
              this.triggerPulse(key);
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

  private triggerPulse(key: string): void {
    this.recentUpdates.add(key);
    setTimeout(() => this.recentUpdates.delete(key), 600);
  }

  hasPulse(key: string): boolean {
    return this.recentUpdates.has(key);
  }

  formatPrice(price: number): string {
    return price.toFixed(2);
  }

  getOptionData(symbol: string): OptionPriceEvent | undefined {
    return this.optionsBySymbol.get(symbol);
  }

  formatDateTime(timeStr: string): string {
    if (!timeStr) return '-';
    try {
      const date = new Date(timeStr);
      if (isNaN(date.getTime())) {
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
      return timeStr.split('T').join(' ').split('.')[0] || timeStr;
    }
  }

  formatTime(timeStr: string): string {
    if (!timeStr) return '-';
    try {
      // Handle ISO-8601 format strings (e.g., "2026-04-14T08:02:28.123456Z")
      const date = new Date(timeStr);
      
      // Check if date is valid
      if (isNaN(date.getTime())) {
        // Fallback: extract time portion from ISO string
        const timePart = timeStr.split('T')[1]?.split('.')[0];
        return timePart || timeStr;
      }
      
      // Use UTC methods to avoid browser timezone conversion
      const hours = String(date.getUTCHours()).padStart(2, '0');
      const minutes = String(date.getUTCMinutes()).padStart(2, '0');
      const seconds = String(date.getUTCSeconds()).padStart(2, '0');
      return `${hours}:${minutes}:${seconds}`;
    } catch {
      // Last resort fallback
      const timePart = timeStr.split('T')[1]?.split('.')[0];
      return timePart || timeStr;
    }
  }
}
