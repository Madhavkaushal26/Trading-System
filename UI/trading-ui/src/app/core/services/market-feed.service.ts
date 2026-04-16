import { Injectable, isDevMode } from '@angular/core';
import { RxStomp } from '@stomp/rx-stomp';
import { Observable, BehaviorSubject, ReplaySubject } from 'rxjs';
import { TradeEvent } from '../models/trade-event.model';
import { OptionPriceEvent } from '../models/option-price-event.model';
import SockJS from 'sockjs-client';

@Injectable({
  providedIn: 'root'
})
export class MarketFeedService {
  private rxStomp: RxStomp;
  private connectionStatusSubject = new BehaviorSubject<string>('DISCONNECTED');
  /* TD-02: ReplaySubject(1) — any late subscriber gets the last emission immediately */
  private tradesSubject  = new ReplaySubject<TradeEvent>(1);
  private optionsSubject = new ReplaySubject<OptionPriceEvent>(1);

  trades$: Observable<TradeEvent>;
  options$: Observable<OptionPriceEvent>;
  connectionStatus$ = this.connectionStatusSubject.asObservable();

  constructor() {
    this.rxStomp = new RxStomp();
    this.trades$ = this.tradesSubject.asObservable();
    this.options$ = this.optionsSubject.asObservable();
    this.initializeStompClient();
  }

  private initializeStompClient(): void {
    this.rxStomp.configure({
      webSocketFactory: () => new SockJS('http://localhost:8085/ws'),
      reconnectDelay: 5000,
      heartbeatIncoming: 4000,
      heartbeatOutgoing: 4000,
      debug: (msg: string) => { if (isDevMode()) console.log('[STOMP]', msg); }
    });

    this.rxStomp.activate();

    this.rxStomp.connected$.subscribe(() => {
      this.connectionStatusSubject.next('CONNECTED');
      this.subscribeToTopics();
    });
  }

  private subscribeToTopics(): void {
    // Subscribe to catch-up data when client first connects
    this.rxStomp.watch('/topic/catchup').subscribe((msg: any) => {
      try {
        const catchUpData = JSON.parse(msg.body);
        if (catchUpData.trades && Array.isArray(catchUpData.trades)) {
          // Send each catch-up trade with a marker to identify them
          catchUpData.trades.forEach((trade: any) => {
            trade._isCatchUp = true; // Mark for deduplication
            this.tradesSubject.next(trade as TradeEvent);
          });
          console.log(`[STOMP] Received catch-up data: ${catchUpData.trades.length} trades`);
        }
      } catch (e) {
        console.error('Error parsing catch-up message:', e);
      }
    });

    this.rxStomp.watch('/topic/trades').subscribe((msg: any) => {
      try {
        const trade = JSON.parse(msg.body) as TradeEvent;
        this.tradesSubject.next(trade);
      } catch (e) {
        console.error('Error parsing trade message:', e);
      }
    });

    this.rxStomp.watch('/topic/options').subscribe((msg: any) => {
      try {
        const option = JSON.parse(msg.body) as OptionPriceEvent;
        this.optionsSubject.next(option);
      } catch (e) {
        console.error('Error parsing option message:', e);
      }
    });
  }

  getConnectionStatus(): Observable<string> {
    return this.connectionStatus$;
  }

  disconnect(): void {
    this.rxStomp.deactivate();
    this.connectionStatusSubject.next('DISCONNECTED');
  }
}