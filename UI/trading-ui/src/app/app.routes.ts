import { Routes } from '@angular/router';
import { DashboardComponent } from './screens/dashboard/dashboard.component';
import { LiveOrderBlotterComponent } from './screens/live-order-blotter/live-order-blotter.component';
import { OptionsPricingComponent } from './screens/options-pricing/options-pricing.component';
import { AnalyticsComponent } from './screens/analytics/analytics.component';
import { OrdersComponent } from './screens/orders/orders.component';

export const routes: Routes = [
  { path: '',        redirectTo: '/home', pathMatch: 'full' },
  { path: 'home',    component: DashboardComponent,        data: { animation: 'home' } },
  { path: 'live',    component: LiveOrderBlotterComponent, data: { animation: 'live' } },
  { path: 'orders',  component: OrdersComponent,           data: { animation: 'orders' } },
  { path: 'options', component: OptionsPricingComponent,   data: { animation: 'options' } },
  { path: 'analytics', component: AnalyticsComponent,     data: { animation: 'analytics' } },
];
