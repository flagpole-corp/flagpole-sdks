import { FlagpoleClient } from './FlagpoleClient';
import { HttpClient } from '../utils/httpClient';
import { NoOpLogger } from '../utils/logger';
import type { FeatureFlag } from '../types';

jest.mock('socket.io-client', () => ({
  io: jest.fn(() => ({ on: jest.fn(), disconnect: jest.fn(), close: jest.fn() })),
}));

const flag = (name: string, environments: string[]): FeatureFlag =>
  ({
    _id: name,
    name,
    description: '',
    isEnabled: true,
    project: 'p',
    organization: 'o',
    conditions: {},
    environments,
    createdAt: '',
    updatedAt: '',
  }) as unknown as FeatureFlag;

const respond = (flags: FeatureFlag[], environmentHeader?: string) =>
  jest.spyOn(HttpClient.prototype, 'getWithHeaders').mockResolvedValue({
    data: flags,
    headers: environmentHeader
      ? { 'x-flagpole-environment': environmentHeader }
      : {},
  } as never);

const newClient = () =>
  new FlagpoleClient({
    apiKey: 'fp_live_test',
    cache: { enabled: false },
    logger: new NoOpLogger(),
  });

describe('FlagpoleClient environment from X-Flagpole-Environment', () => {
  afterEach(() => jest.restoreAllMocks());

  it('uses the key environment even when the configured filter lacks it', async () => {
    respond([flag('sit-only', ['sit1']), flag('everywhere', [])], 'sit1');
    const client = newClient(); // default filter: development, staging, production

    expect(await client.isFeatureEnabled('sit-only')).toBe(true);
    expect(await client.isFeatureEnabled('everywhere')).toBe(true);
    expect(client.environments).toEqual(['sit1']);
  });

  it('keeps the configured filter for legacy keys ("*")', async () => {
    respond([flag('sit-only', ['sit1']), flag('dev-only', ['development'])], '*');
    const client = newClient();

    expect(await client.isFeatureEnabled('sit-only')).toBe(false);
    expect(await client.isFeatureEnabled('dev-only')).toBe(true);
    expect(client.environments).toEqual(['development', 'staging', 'production']);
  });

  it('keeps the configured filter when the API sends no header', async () => {
    respond([flag('dev-only', ['development'])]);
    const client = newClient();

    expect(await client.isFeatureEnabled('dev-only')).toBe(true);
    expect(client.environments).toEqual(['development', 'staging', 'production']);
  });
});
