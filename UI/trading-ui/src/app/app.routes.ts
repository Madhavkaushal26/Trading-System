import { Routes } from '@angular/router';
import { LiveOrderBlotterComponent } from './screens/live-order-blotter/live-order-blotter.component';
import { OptionsPricingComponent } from './screens/options-pricing/options-pricing.component';
import { AnalyticsComponent } from './screens/analytics/analytics.component';

export const routes: Routes = [
  { path: '', redirectTo: '/live', pathMatch: 'full' },
  { path: 'live', component: LiveOrderBlotterComponent },
  { path: 'options', component: OptionsPricingComponent },
  { path: 'analytics', component: AnalyticsComponent },
];
