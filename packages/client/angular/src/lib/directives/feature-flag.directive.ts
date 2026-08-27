import {
  Directive,
  Input,
  TemplateRef,
  ViewContainerRef,
  OnInit,
  OnDestroy,
} from "@angular/core";
import { Subject, takeUntil } from "rxjs";
import { FeatureFlagService } from "../services/feature-flag.service";

@Directive({
  selector: "[flagpoleFeature]",
  standalone: false,
})
export class FeatureFlagDirective implements OnInit, OnDestroy {
  private destroy$ = new Subject<void>();
  private hasView = false;

  @Input() flagpoleFeature!: string;
  @Input() flagpoleFeatureElse?: TemplateRef<any>;

  constructor(
    private templateRef: TemplateRef<any>,
    private viewContainer: ViewContainerRef,
    private featureFlagService: FeatureFlagService
  ) {}

  ngOnInit(): void {
    this.featureFlagService.flags$
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.updateView();
      });
  }

  private updateView(): void {
    const isEnabled = this.featureFlagService.isFeatureEnabled(
      this.flagpoleFeature
    );

    if (isEnabled && !this.hasView) {
      this.viewContainer.createEmbeddedView(this.templateRef);
      this.hasView = true;
    } else if (!isEnabled && this.hasView) {
      this.viewContainer.clear();
      this.hasView = false;

      if (this.flagpoleFeatureElse) {
        this.viewContainer.createEmbeddedView(this.flagpoleFeatureElse);
      }
    } else if (!isEnabled && !this.hasView && this.flagpoleFeatureElse) {
      this.viewContainer.createEmbeddedView(this.flagpoleFeatureElse);
    }
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
