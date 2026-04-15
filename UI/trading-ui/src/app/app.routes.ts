import { Routes } from '@angular/router';
import { LiveOrderBlotterComponent } from './screens/live-order-blotter/live-order-blotter.component';
import { OptionsPricingComponent } from './screens/options-pricing/options-pricing.component';
import { AnalyticsComponent } from './screens/analytics/analytics.component';
import { OrdersComponent } from './screens/orders/orders.component';

export const routes: Routes = [
  { path: '', redirectTo: '/live', pathMatch: 'full' },
  { path: 'live', component: LiveOrderBlotterComponent },
  { path: 'orders', component: OrdersComponent },
  { path: 'options', component: OptionsPricingComponent },
  { path: 'analytics', component: AnalyticsComponent },
];
