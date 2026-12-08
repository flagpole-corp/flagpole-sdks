import { readFileSync } from 'fs';
import { join } from 'path';
import { evaluateConditions, fnv1a32 } from './evaluate';

interface Vectors {
  specVersion: number;
  defaultNow: string;
  fnv1a32: Array<{
    input: string;
    expected?: number;
    expected_mod_10000?: number;
  }>;
  cases: Array<{
    name: string;
    flag?: string;
    conditions: unknown;
    context: Record<string, unknown>;
    now?: string;
    expected: boolean;
  }>;
}

const vectors: Vectors = JSON.parse(
  readFileSync(
    join(__dirname, '../../../../../spec/evaluation-vectors.json'),
    'utf8',
  ),
);

describe('fnv1a32 (spec/evaluation.md)', () => {
  it.each(vectors.fnv1a32.map((v) => [v.input, v] as const))(
    'hashes %j',
    (_input, v) => {
      const hash = fnv1a32(v.input);
      if (v.expected !== undefined) expect(hash).toBe(v.expected);
      if (v.expected_mod_10000 !== undefined)
        expect(hash % 10000).toBe(v.expected_mod_10000);
    },
  );
});

describe(`evaluateConditions: shared vectors v${vectors.specVersion}`, () => {
  it.each(vectors.cases.map((c) => [c.name, c] as const))('%s', (_name, c) => {
    const now = new Date(c.now ?? vectors.defaultNow);
    expect(
      evaluateConditions(
        { name: c.flag ?? 'rollout', conditions: c.conditions },
        c.context,
        now,
      ),
    ).toBe(c.expected);
  });
});

describe('evaluateConditions: robustness', () => {
  it('treats an undefined context like an empty one', () => {
    expect(
      evaluateConditions({
        name: 'f',
        conditions: {
          operator: 'AND',
          conditions: [{ type: 'user', rules: { tenantId: ['a'] } }],
        },
      }),
    ).toBe(false);
  });

  it('keeps a user in the same bucket as the percentage grows', () => {
    const enabledAt = (p: number): boolean =>
      evaluateConditions(
        {
          name: 'grow',
          conditions: { conditions: [{ type: 'percentage', value: p }] },
        },
        { userId: 'u-77' },
      );
    const firstOn = [5, 10, 25, 50, 75, 100].findIndex(enabledAt);
    for (const p of [5, 10, 25, 50, 75, 100].slice(firstOn))
      expect(enabledAt(p)).toBe(true);
  });
});
