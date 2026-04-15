import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { TradeEvent } from '../models/trade-event.model';
import { OptionPriceEvent } from '../models/option-price-event.model';
import { MarketFeedService } from './market-feed.service';

@Injectable({
  providedIn: 'root'
})
export class OrderStoreService {
  private readonly MAX_TRADES = 200;

  private recentTradesSubject = new BehaviorSubject<TradeEvent[]>([]);
  private latestOptionsSubject = new BehaviorSubject<Map<string, OptionPriceEvent>>(
    new Map()
  );

  recentTrades$ = this.recentTradesSubject.asObservable();
  latestOptions$ = this.latestOptionsSubject.asObservable();

  constructor(private marketFeed: MarketFeedService) {
    this.subscribeToMarketFeed();
  }

  private subscribeToMarketFeed(): void {
    // Subscribe to trades and maintain the recent trades list with deduplication
    this.marketFeed.trades$.subscribe(trade => {
      const currentTrades = this.recentTradesSubject.getValue();
      
      // Deduplicate by execId: remove any existing trade with same execId
      const filteredTrades = currentTrades.filter(t => t.execId !== trade.execId);
      
      // Add new trade at the front
      const updatedTrades = [trade, ...filteredTrades].slice(0, this.MAX_TRADES);
      this.recentTradesSubject.next(updatedTrades);
    });

    // Subscribe to option prices and maintain the latest per symbol
    this.marketFeed.options$.subscribe(optionPrice => {
      const currentOptions = new Map(this.latestOptionsSubject.getValue());
      currentOptions.set(optionPrice.contractId, optionPrice);
      this.latestOptionsSubject.next(currentOptions);
    });
  }

  getRecentTrades(): TradeEvent[] {
    return this.recentTradesSubject.getValue();
  }

  getLatestOptions(): Map<string, OptionPriceEvent> {
    return this.latestOptionsSubject.getValue();
  }

  getRecentTrades$(): Observable<TradeEvent[]> {
    return this.recentTrades$;
  }

  getLatestOptions$(): Observable<Map<string, OptionPriceEvent>> {
    return this.latestOptions$;
  }
}
