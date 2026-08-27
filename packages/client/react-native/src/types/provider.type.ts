import { ReactNode } from "react";
import { EnvironmentConfig } from "./environment.type";

export interface FeatureFlagProviderProps {
  apiKey: string;
  environments?: EnvironmentConfig;
  children: ReactNode;
}
