import { Component, OnInit, OnDestroy } from '@angular/core';
import { RouterOutlet, RouterLink, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { MarketFeedService } from './core/services/market-feed.service';
import { OrderStoreService } from './core/services/order-store.service';
import { Observable } from 'rxjs';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, CommonModule, RouterLink],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent implements OnInit, OnDestroy {
  title = 'Trading System UI';
  connectionStatus$: Observable<string>;
  currentRoute = '';

  constructor(
    private marketFeed: MarketFeedService,
    private orderStore: OrderStoreService,
    private router: Router
  ) {
    this.connectionStatus$ = this.marketFeed.getConnectionStatus();
  }

  ngOnInit(): void {
    this.router.events.subscribe(() => {
      this.currentRoute = this.router.url;
    });
  }

  ngOnDestroy(): void {
    this.marketFeed.disconnect();
  }

  getStatusColor(status: string | null): string {
    switch (status) {
      case 'CONNECTED':
        return '#22c55e'; // Green
      case 'CONNECTING':
        return '#eab308'; // Yellow
      case 'DISCONNECTED':
      default:
        return '#ef4444'; // Red
    }
  }

  isActive(route: string): boolean {
    return this.currentRoute === route;
  }
}


