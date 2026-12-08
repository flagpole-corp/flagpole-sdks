import { request } from 'https';
import { request as httpRequest } from 'http';
import { URL } from 'url';
import type { IncomingHttpHeaders } from 'http';
import type { Logger } from '../types';

export interface HttpResponse<T> {
  data: T;
  headers: IncomingHttpHeaders;
}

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
    return (await this.getWithHeaders<T>(url, headers)).data;
  }

  /** Like get(), but also returns the response headers. */
  async getWithHeaders<T>(
    url: string,
    headers: Record<string, string> = {}
  ): Promise<HttpResponse<T>> {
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
    const response = await this.request<T>(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...headers,
      },
      body: JSON.stringify(body),
    });
    return response.data;
  }

  private async request<T>(url: string, options: any): Promise<HttpResponse<T>> {
    let lastError: Error;

    for (let attempt = 1; attempt <= this.retries; attempt++) {
      try {
        this.logger.debug(
          `HTTP ${options.method} ${url} (attempt ${attempt}/${this.retries})`
        );

        const response = await this.makeRequest<T>(url, options);
        this.logger.debug(`HTTP ${options.method} ${url} - Success`);
        return response;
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

  private makeRequest<T>(url: string, options: any): Promise<HttpResponse<T>> {
    return new Promise((resolve, reject) => {
      const parsedUrl = new URL(url);
      const isHttps = parsedUrl.protocol === 'https:';
      const requestFn = isHttps ? request : httpRequest;

      const requestOptions = {
        hostname: parsedUrl.hostname,
        port: parsedUrl.port || (isHttps ? 443 : 80),
        path: parsedUrl.pathname + parsedUrl.search,
        method: options.method || 'GET',
        headers: options.headers || {},
        timeout: this.timeout,
      };

      const req = requestFn(requestOptions, (res) => {
        let data = '';

        res.on('data', (chunk) => {
          data += chunk;
        });

        res.on('end', () => {
          try {
            if (
              res.statusCode &&
              res.statusCode >= 200 &&
              res.statusCode < 300
            ) {
              const parsed = JSON.parse(data);
              resolve({ data: parsed, headers: res.headers });
            } else {
              reject(new Error(`HTTP ${res.statusCode}: ${res.statusMessage}`));
            }
          } catch (error) {
            reject(error);
          }
        });
      });

      req.on('error', (error) => {
        reject(error);
      });

      req.on('timeout', () => {
        req.destroy();
        reject(new Error('Request timeout'));
      });

      if (options.body) {
        req.write(options.body);
      }

      req.end();
    });
  }
}
