import type { Logger } from '../types';

export class ConsoleLogger implements Logger {
  private prefix = '[FlagPole SDK]';

  debug(message: string, meta?: any): void {
    if (process.env.NODE_ENV === 'development' || process.env.FLAGPOLE_DEBUG) {
      console.debug(`${this.prefix} DEBUG: ${message}`, meta || '');
    }
  }

  info(message: string, meta?: any): void {
    console.info(`${this.prefix} INFO: ${message}`, meta || '');
  }

  warn(message: string, meta?: any): void {
    console.warn(`${this.prefix} WARN: ${message}`, meta || '');
  }

  error(message: string, meta?: any): void {
    console.error(`${this.prefix} ERROR: ${message}`, meta || '');
  }
}

export class NoOpLogger implements Logger {
  debug(): void {}
  info(): void {}
  warn(): void {}
  error(): void {}
}

export function createLogger(enableLogging: boolean = true): Logger {
  return enableLogging ? new ConsoleLogger() : new NoOpLogger();
}
