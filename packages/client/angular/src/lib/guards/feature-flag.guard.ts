import { Injectable } from "@angular/core";
import {
  CanActivate,
  ActivatedRouteSnapshot,
  RouterStateSnapshot,
  Router,
} from "@angular/router";
import { Observable, map } from "rxjs";
import { FeatureFlagService } from "../services/feature-flag.service";

@Injectable({
  providedIn: "root",
})
export class FeatureFlagGuard implements CanActivate {
  constructor(
    private featureFlagService: FeatureFlagService,
    private router: Router
  ) {}

  canActivate(
    route: ActivatedRouteSnapshot,
    _state: RouterStateSnapshot
  ): Observable<boolean> | Promise<boolean> | boolean {
    const flagName = route.data["featureFlag"] as string;
    const redirectTo = route.data["redirectTo"] as string;

    if (!flagName) {
      return true;
    }

    return this.featureFlagService.flags$.pipe(
      map(() => {
        const isEnabled = this.featureFlagService.isFeatureEnabled(flagName);

        if (!isEnabled && redirectTo) {
          this.router.navigate([redirectTo]);
          return false;
        }

        return isEnabled;
      })
    );
  }
}
