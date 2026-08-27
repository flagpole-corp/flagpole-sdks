import { Pipe, PipeTransform } from '@angular/core';
import { FeatureFlagService } from '../services/feature-flag.service';

@Pipe({
  name: 'featureFlag',
  pure: false,
  standalone: false
})
export class FeatureFlagPipe implements PipeTransform {
  constructor(private featureFlagService: FeatureFlagService) {}

  transform(flagName: string): boolean {
    return this.featureFlagService.isFeatureEnabled(flagName);
  }
}