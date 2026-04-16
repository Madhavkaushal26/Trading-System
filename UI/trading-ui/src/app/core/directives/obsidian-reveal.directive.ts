import { Directive, ElementRef, Input, OnInit, OnDestroy, Renderer2 } from '@angular/core';

/**
 * [obsidianReveal] — Intersection Observer scroll-reveal directive.
 *
 * Adds `.reveal--visible` to the host element when it enters the viewport.
 * The host element should start with `.reveal` class so it has initial hidden state.
 * Stagger delay is controlled by [revealDelay] (ms).
 *
 * Usage:
 *   <div class="bento-card" obsidianReveal [revealDelay]="200">...</div>
 */
@Directive({
  selector: '[obsidianReveal]',
  standalone: true
})
export class ObsidianRevealDirective implements OnInit, OnDestroy {
  @Input() revealDelay = 0;

  private observer!: IntersectionObserver;

  constructor(private el: ElementRef, private renderer: Renderer2) {}

  ngOnInit(): void {
    /* Baseline state: invisible, shifted down */
    this.renderer.setStyle(this.el.nativeElement, 'opacity', '0');
    this.renderer.setStyle(this.el.nativeElement, 'transform', 'translateY(24px)');
    this.renderer.setStyle(this.el.nativeElement, 'transition',
      `opacity 0.55s cubic-bezier(0.16,1,0.3,1) ${this.revealDelay}ms, ` +
      `transform 0.55s cubic-bezier(0.16,1,0.3,1) ${this.revealDelay}ms`
    );

    this.observer = new IntersectionObserver(
      (entries) => {
        entries.forEach(entry => {
          if (entry.isIntersecting) {
            this.renderer.setStyle(this.el.nativeElement, 'opacity', '1');
            this.renderer.setStyle(this.el.nativeElement, 'transform', 'translateY(0)');
            /* Once revealed, stop observing */
            this.observer.unobserve(this.el.nativeElement);
          }
        });
      },
      { threshold: 0.1, rootMargin: '0px 0px -40px 0px' }
    );

    this.observer.observe(this.el.nativeElement);
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }
}
