import type { FeatureFlag, CacheEntry, Logger } from '../types';

export class MemoryCache {
  private cache: Map<string, CacheEntry> = new Map();
  private defaultTtl: number;
  private logger: Logger;

  constructor(defaultTtl: number = 300, logger: Logger) {
    this.defaultTtl = defaultTtl;
    this.logger = logger;

    // Clean up expired entries every minute
    setInterval(() => this.cleanup(), 60000);
  }

  set(key: string, value: FeatureFlag, ttl?: number): void {
    const expiresAt = Date.now() + (ttl || this.defaultTtl) * 1000;
    this.cache.set(key, { value, expiresAt });
    this.logger.debug(
      `Cached flag: ${key}, expires at: ${new Date(expiresAt).toISOString()}`
    );
  }

  get(key: string): FeatureFlag | null {
    const entry = this.cache.get(key);

    if (!entry) {
      this.logger.debug(`Cache miss for flag: ${key}`);
      return null;
    }

    if (Date.now() > entry.expiresAt) {
      this.cache.delete(key);
      this.logger.debug(`Cache expired for flag: ${key}`);
      return null;
    }

    this.logger.debug(`Cache hit for flag: ${key}`);
    return entry.value;
  }

  delete(key: string): boolean {
    const deleted = this.cache.delete(key);
    if (deleted) {
      this.logger.debug(`Removed flag from cache: ${key}`);
    }
    return deleted;
  }

  clear(): void {
    this.cache.clear();
    this.logger.debug('Cache cleared');
  }

  has(key: string): boolean {
    const entry = this.cache.get(key);
    if (!entry) return false;

    if (Date.now() > entry.expiresAt) {
      this.cache.delete(key);
      return false;
    }

    return true;
  }

  size(): number {
    return this.cache.size;
  }

  private cleanup(): void {
    const now = Date.now();
    let cleanedCount = 0;

    for (const [key, entry] of this.cache.entries()) {
      if (now > entry.expiresAt) {
        this.cache.delete(key);
        cleanedCount++;
      }
    }

    if (cleanedCount > 0) {
      this.logger.debug(`Cleaned up ${cleanedCount} expired cache entries`);
    }
  }
}
