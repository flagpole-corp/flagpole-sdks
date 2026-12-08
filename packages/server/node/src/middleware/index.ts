import type { Request, Response, NextFunction } from 'express';
import { FlagpoleClient } from '../lib/FlagpoleClient';
import type { EvaluationContext } from '../types';

// Extend Express Request interface
declare global {
  // eslint-disable-next-line @typescript-eslint/no-namespace -- Express type augmentation requires a namespace
  namespace Express {
    interface Request {
      flagpole?: {
        client: FlagpoleClient;
        isFeatureEnabled: (
          flagName: string,
          context?: EvaluationContext
        ) => Promise<boolean>;
        getFlag: (flagName: string) => Promise<any>;
        getAllFlags: () => Promise<Record<string, any>>;
      };
    }
  }
}

/**
 * Express middleware for Flagpole feature flags
 */
export function flagpoleMiddleware(client: FlagpoleClient) {
  return async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      // Create evaluation context from request
      const context: EvaluationContext = {
        userId: req.headers['x-user-id'] as string,
        userType: req.headers['x-user-type'] as string,
        tenantId: req.headers['x-tenant-id'] as string,
        email: req.headers['x-user-email'] as string,
        country: req.headers['x-user-country'] as string,
        browser: req.headers['user-agent'],
        // Add IP address
        ip: req.ip || req.connection.remoteAddress,
        // Add any custom headers
        ...extractCustomHeaders(req),
      };

      // Attach Flagpole methods to request
      req.flagpole = {
        client,
        isFeatureEnabled: (
          flagName: string,
          customContext?: EvaluationContext
        ) =>
          client.isFeatureEnabled(flagName, { ...context, ...customContext }),
        getFlag: (flagName: string) => client.getFlag(flagName),
        getAllFlags: () => client.getAllFlags(),
      };

      next();
    } catch (error) {
      console.error('[FlagPole Middleware] Error:', error);
      next(); // Continue without feature flags
    }
  };
}

/**
 * Extract custom headers for evaluation context
 */
function extractCustomHeaders(req: Request): Record<string, any> {
  const customHeaders: Record<string, any> = {};

  for (const [key, value] of Object.entries(req.headers)) {
    if (key.startsWith('x-flagpole-')) {
      const contextKey = key.replace('x-flagpole-', '');
      customHeaders[contextKey] = value;
    }
  }

  return customHeaders;
}

/**
 * Route guard middleware for protecting routes with feature flags
 */
export function requireFeatureFlag(
  flagName: string,
  options: {
    fallbackUrl?: string;
    fallbackStatus?: number;
    fallbackMessage?: string;
    context?: EvaluationContext;
  } = {}
) {
  return async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      if (!req.flagpole) {
        throw new Error(
          'Flagpole middleware not found. Make sure to use flagpoleMiddleware before requireFeatureFlag.'
        );
      }

      const isEnabled = await req.flagpole.isFeatureEnabled(
        flagName,
        options.context
      );

      if (isEnabled) {
        next();
      } else {
        if (options.fallbackUrl) {
          res.redirect(options.fallbackUrl);
        } else {
          res.status(options.fallbackStatus || 404).json({
            error:
              options.fallbackMessage ||
              `Feature '${flagName}' is not available`,
            code: 'FEATURE_NOT_AVAILABLE',
          });
        }
      }
    } catch (error) {
      console.error('[FlagPole Guard] Error:', error);
      res.status(500).json({
        error: 'Internal server error',
        code: 'FEATURE_FLAG_ERROR',
      });
    }
  };
}

/**
 * Conditional middleware - only apply middleware if feature flag is enabled
 */
export function conditionalMiddleware(
  flagName: string,
  middleware: (req: Request, res: Response, next: NextFunction) => void,
  context?: EvaluationContext
) {
  return async (
    req: Request,
    res: Response,
    next: NextFunction
  ): Promise<void> => {
    try {
      if (!req.flagpole) {
        next();
        return;
      }

      const isEnabled = await req.flagpole.isFeatureEnabled(flagName, context);

      if (isEnabled) {
        middleware(req, res, next);
      } else {
        next();
      }
    } catch (error) {
      console.error('[FlagPole Conditional Middleware] Error:', error);
      next();
    }
  };
}
