/**
 * Shimmer skeleton row — matches a table grid column pattern.
 * Import SkeletonRowsComponent into any page that needs a loading shimmer.
 *
 * Usage:
 *   <app-skeleton-rows [columns]="6" [rows]="8" [template]="'blotter'"></app-skeleton-rows>
 */
import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-skeleton-rows',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="skeleton-wrapper">
      <div class="skeleton-row" *ngFor="let r of rowArray; let i = index"
           [style.animation-delay]="(i * 60) + 'ms'">
        <div class="skeleton-cell" *ngFor="let c of colArray; let j = index"
             [class.skeleton-cell--wide]="j === 0"
             [class.skeleton-cell--narrow]="j === colArray.length - 1">
          <div class="skeleton-shimmer"></div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .skeleton-wrapper {
      display: flex;
      flex-direction: column;
      gap: 1px;
    }

    .skeleton-row {
      display: flex;
      gap: 12px;
      align-items: center;
      padding: 0 16px;
      height: 34px;
      border-bottom: 1px solid var(--border-subtle);
      animation: skeleton-fade-in 0.4s ease both;
    }

    .skeleton-cell {
      flex: 1;
      height: 10px;
      border-radius: 3px;
      overflow: hidden;
    }

    .skeleton-cell--wide   { flex: 2; }
    .skeleton-cell--narrow { flex: 0.6; }

    .skeleton-shimmer {
      width: 100%;
      height: 100%;
      background: linear-gradient(
        90deg,
        var(--surface-2) 0%,
        var(--surface-3) 40%,
        var(--surface-2) 80%
      );
      background-size: 200% 100%;
      animation: skeleton-sweep 1.6s ease-in-out infinite;
      border-radius: 3px;
    }

    @keyframes skeleton-sweep {
      0%   { background-position: 200% 0; }
      100% { background-position: -200% 0; }
    }

    @keyframes skeleton-fade-in {
      from { opacity: 0; }
      to   { opacity: 1; }
    }
  `]
})
export class SkeletonRowsComponent {
  @Input() rows    = 8;
  @Input() columns = 6;

  get rowArray(): number[] { return Array(this.rows).fill(0); }
  get colArray():  number[] { return Array(this.columns).fill(0); }
}
