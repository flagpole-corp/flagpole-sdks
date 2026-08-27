import { NgModule, ModuleWithProviders } from "@angular/core";
import { CommonModule } from "@angular/common";
import { HttpClientModule } from "@angular/common/http";
import { FeatureFlagService } from "./services/feature-flag.service";
import { FeatureFlagDirective } from "./directives/feature-flag.directive";
import { FeatureFlagPipe } from "./pipes/feature-flag.pipe";
import { FeatureFlagGuard } from "./guards/feature-flag.guard";
import {
  FEATURE_FLAG_CONFIG,
  FeatureFlagConfig,
} from "./tokens/feature-flag.token";

@NgModule({
  declarations: [FeatureFlagDirective, FeatureFlagPipe],
  imports: [CommonModule, HttpClientModule],
  exports: [FeatureFlagDirective, FeatureFlagPipe],
  providers: [FeatureFlagService, FeatureFlagGuard],
})
export class FeatureFlagModule {
  static forRoot(
    config: FeatureFlagConfig
  ): ModuleWithProviders<FeatureFlagModule> {
    return {
      ngModule: FeatureFlagModule,
      providers: [
        {
          provide: FEATURE_FLAG_CONFIG,
          useValue: config,
        },
      ],
    };
  }
}
