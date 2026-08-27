import { InjectionToken } from "@angular/core";
import { Environment } from "../types";

export interface FeatureFlagConfig {
  apiKey: string;
  environments?: Environment[];
}

export const FEATURE_FLAG_CONFIG = new InjectionToken<FeatureFlagConfig>(
  "FEATURE_FLAG_CONFIG"
);
