import { Component, OnDestroy } from '@angular/core';
import { RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { trigger, transition, style, animate, query, sequence } from '@angular/animations';
import { MarketFeedService } from './core/services/market-feed.service';
import { Observable } from 'rxjs';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, CommonModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
  animations: [
    trigger('routeAnim', [
      transition('* <=> *', [
        sequence([
          query(':leave', [
            animate('90ms ease', style({ opacity: 0, transform: 'translateY(-4px)' }))
          ], { optional: true }),
          query(':enter', [
            style({ opacity: 0, transform: 'translateY(8px)' }),
            animate('220ms cubic-bezier(0.16,1,0.3,1)', style({ opacity: 1, transform: 'translateY(0)' }))
          ], { optional: true })
        ])
      ])
    ])
  ]
})
export class AppComponent implements OnDestroy {
  connectionStatus$: Observable<string>;

  constructor(private marketFeed: MarketFeedService) {
    this.connectionStatus$ = this.marketFeed.getConnectionStatus();
  }

  ngOnDestroy(): void {
    this.marketFeed.disconnect();
  }

  getStatusClass(status: string | null): string {
    if (status === 'CONNECTED')  return 'hb--connected';
    if (status === 'CONNECTING') return 'hb--connecting';
    return 'hb--disconnected';
  }

  prepareRoute(outlet: RouterOutlet): string {
    return outlet?.activatedRouteData?.['animation'] ?? '';
  }
}
