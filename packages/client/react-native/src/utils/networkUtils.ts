export const fetchWithTimeout = async (
  url: string,
  options: RequestInit & { timeout?: number } = {}
): Promise<Response> => {
  const { timeout = 10000, ...fetchOptions } = options;

  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), timeout);

  try {
    const response = await fetch(url, {
      ...fetchOptions,
      signal: controller.signal,
    });
    clearTimeout(timeoutId);
    return response;
  } catch (error) {
    clearTimeout(timeoutId);
    throw error;
  }
};

export class ApiClient {
  private baseURL: string;
  private headers: Record<string, string>;

  constructor(baseURL: string, apiKey: string) {
    this.baseURL = baseURL;
    this.headers = {
      "Content-Type": "application/json",
      "x-api-key": apiKey,
    };
  }

  async get<T>(endpoint: string): Promise<T> {
    return (await this.getWithHeaders<T>(endpoint)).data;
  }

  /** Like get(), but also returns the response headers. */
  async getWithHeaders<T>(
    endpoint: string
  ): Promise<{ data: T; headers: Headers }> {
    const response = await fetchWithTimeout(`${this.baseURL}${endpoint}`, {
      method: "GET",
      headers: this.headers,
    });

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`);
    }

    return { data: (await response.json()) as T, headers: response.headers };
  }
}
