import fetch from 'node-fetch';
import type { Logger } from '../types';

export interface HttpClientOptions {
  timeout?: number;
  retries?: number;
  logger?: Logger;
}

export class HttpClient {
  private timeout: number;
  private retries: number;
  private logger: Logger;

  constructor(options: HttpClientOptions = {}) {
    this.timeout = options.timeout || 5000;
    this.retries = options.retries || 3;
    this.logger = options.logger || {
      debug: () => {},
      info: () => {},
      warn: () => {},
      error: () => {},
    };
  }

  async get<T>(url: string, headers: Record<string, string> = {}): Promise<T> {
    return this.request<T>(url, {
      method: 'GET',
      headers,
    });
  }

  async post<T>(
    url: string,
    body: any,
    headers: Record<string, string> = {}
  ): Promise<T> {
    return this.request<T>(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...headers,
      },
      body: JSON.stringify(body),
    });
  }

  private async request<T>(url: string, options: any): Promise<T> {
    let lastError: Error;

    for (let attempt = 1; attempt <= this.retries; attempt++) {
      try {
        this.logger.debug(
          `HTTP ${options.method} ${url} (attempt ${attempt}/${this.retries})`
        );

        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), this.timeout);

        const response = await fetch(url, {
          ...options,
          signal: controller.signal,
        });

        clearTimeout(timeoutId);

        if (!response.ok) {
          throw new Error(`HTTP ${response.status}: ${response.statusText}`);
        }

        const data = (await response.json()) as T;
        this.logger.debug(`HTTP ${options.method} ${url} - Success`);
        return data;
      } catch (error) {
        lastError = error as Error;
        this.logger.warn(
          `HTTP ${options.method} ${url} - Attempt ${attempt} failed: ${lastError.message}`
        );

        if (attempt === this.retries) {
          break;
        }

        // Exponential backoff
        const delay = Math.min(1000 * Math.pow(2, attempt - 1), 10000);
        await new Promise((resolve) => setTimeout(resolve, delay));
      }
    }

    this.logger.error(`HTTP ${options.method} ${url} - All attempts failed`);
    throw lastError!;
  }
}
