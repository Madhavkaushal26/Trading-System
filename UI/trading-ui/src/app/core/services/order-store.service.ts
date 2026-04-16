import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { TradeEvent } from '../models/trade-event.model';
import { OptionPriceEvent } from '../models/option-price-event.model';
import { MarketFeedService } from './market-feed.service';
import { ApiClientService } from './api-client.service';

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

  constructor(private marketFeed: MarketFeedService, private apiClient: ApiClientService) {
    this.initializeTodaysTrades();
    this.subscribeToMarketFeed();
  }

  /**
   * Fetch and initialize today's trades from the backend
   */
  private initializeTodaysTrades(): void {
    console.log('[OrderStore] Initializing today\'s trades...');
    this.apiClient.getTradesToday().subscribe({
      next: (trades) => {
        console.log('[OrderStore] API Response:', { count: trades?.length, sample: trades?.[0] });
        
        if (!trades || trades.length === 0) {
          console.warn('[OrderStore] No trades returned from API');
          this.recentTradesSubject.next([]);
          return;
        }

        // Convert backend Trade format to TradeEvent format with proper validation
        const tradeEvents: TradeEvent[] = trades
          .filter((trade, idx) => {
            const valid = trade && trade.execId;
            if (!valid) console.warn(`[OrderStore] Filtering out invalid trade at index ${idx}:`, trade);
            return valid;
          })
          .map((trade, idx) => {
            try {
              // Convert nanosecond timestamp to ISO string
              let matchedAtIso = '';
              if (trade.matchedAt) {
                console.log(`[OrderStore] Converting timestamp at index ${idx}:`, trade.matchedAt);
                if (typeof trade.matchedAt === 'string') {
                  // Check if it's a nanosecond timestamp (has decimal point)
                  if (trade.matchedAt.includes('.')) {
                    const parts = trade.matchedAt.split('.');
                    const seconds = parseInt(parts[0], 10);
                    const nanos = parts[1] || '0';
                    // Take first 6 digits after decimal for microseconds, convert to millis
                    const microsPart = nanos.substring(0, 6).padEnd(6, '0');
                    const micros = parseInt(microsPart, 10);
                    const millis = micros / 1000;
                    const timestampMs = seconds * 1000 + millis;
                    matchedAtIso = new Date(timestampMs).toISOString();
                    console.log(`[OrderStore] Converted nanosecond timestamp: ${trade.matchedAt} -> ${matchedAtIso}`);
                  } else {
                    // Try to parse as ISO string
                    matchedAtIso = trade.matchedAt;
                  }
                } else if (typeof trade.matchedAt === 'number') {
                  // Handle numeric timestamps
                  matchedAtIso = new Date(trade.matchedAt * 1000).toISOString();
                }
              }

              const execPrice = typeof trade.execPrice === 'string' ? parseFloat(trade.execPrice as any) : trade.execPrice;
              const execQty = typeof trade.execQty === 'string' ? parseFloat(trade.execQty as any) : trade.execQty;
              
              const tradeEvent: TradeEvent = {
                execId: trade.execId || '',
                buyOrderId: trade.buyOrderId || '',
                sellOrderId: trade.sellOrderId || '',
                symbol: trade.symbol || 'UNKNOWN',
                execPrice: !isNaN(execPrice) ? execPrice : 0,
                execQty: !isNaN(execQty) ? execQty : 0,
                matchedAt: matchedAtIso || new Date().toISOString(),
                side: 'MATCH',
                quantity: !isNaN(execQty) ? execQty : 0,
                price: !isNaN(execPrice) ? execPrice : 0,
                timestamp: matchedAtIso || new Date().toISOString()
              };
              
              if (idx < 3) {
                console.log(`[OrderStore] Converted trade ${idx}:`, tradeEvent);
              }
              
              return tradeEvent;
            } catch (err) {
              console.error(`[OrderStore] Error converting trade at index ${idx}:`, err, trade);
              throw err;
            }
          });

        console.log(`[OrderStore] Successfully converted ${tradeEvents.length} trades`);
        
        // Set the initial trades - GUARD: Filter out any null/undefined
        const finalTrades = tradeEvents
          .filter(t => t && t.execId)  // Defensive: ensure all trades are valid
          .slice(0, this.MAX_TRADES);
        console.log(`[OrderStore] Setting ${finalTrades.length} trades to subject (filtered from ${tradeEvents.length})`);
        this.recentTradesSubject.next(finalTrades);
      },
      error: (err) => {
        console.error('[OrderStore] Failed to load today\'s trades:', err);
      }
    });
  }

  private subscribeToMarketFeed(): void {
    // Subscribe to trades and maintain the recent trades list with deduplication
    this.marketFeed.trades$.subscribe(trade => {
      // GUARD: Only process valid trades
      if (!trade || !trade.execId) {
        console.warn('[OrderStore] Skipped invalid trade from WebSocket:', trade);
        return;
      }

      const currentTrades = this.recentTradesSubject.getValue();
      
      // Deduplicate by execId: remove any existing trade with same execId
      const filteredTrades = currentTrades.filter(t => t.execId !== trade.execId);
      
      // Add new trade at the front (trade is guaranteed valid by guard above)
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

