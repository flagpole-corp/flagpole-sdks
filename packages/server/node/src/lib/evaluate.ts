/**
 * Targeting-rule evaluation, implementing spec/evaluation.md (version 1).
 * Pure and synchronous: no I/O, never throws.
 */
import type { EvaluationContext } from '../types';

type Json = Record<string, unknown>;

const HAS_OFFSET = /(Z|[+-]\d{2}:?\d{2})$/i;
const WEEKDAYS: Record<string, number> = {
  Sun: 0,
  Mon: 1,
  Tue: 2,
  Wed: 3,
  Thu: 4,
  Fri: 5,
  Sat: 6,
};

/** 32-bit FNV-1a over the UTF-8 bytes of `input`. */
export function fnv1a32(input: string): number {
  let hash = 0x811c9dc5;
  for (const byte of new TextEncoder().encode(input)) {
    hash ^= byte;
    hash = Math.imul(hash, 0x01000193) >>> 0;
  }
  return hash >>> 0;
}

const isObject = (v: unknown): v is Json =>
  typeof v === 'object' && v !== null && !Array.isArray(v);

/** A context value as a string, or undefined when missing/null/empty. */
const ctxString = (
  context: EvaluationContext,
  key: string,
): string | undefined => {
  const value = context[key];
  if (value === undefined || value === null) return undefined;
  const s = String(value);
  return s === '' ? undefined : s;
};

/** Normalized list: string entries, trimmed, non-empty. Undefined when nothing is left (= not specified). */
const list = (value: unknown): string[] | undefined => {
  if (!Array.isArray(value)) return undefined;
  const out = value
    .filter((v): v is string => typeof v === 'string')
    .map((v) => v.trim())
    .filter(Boolean);
  return out.length ? out : undefined;
};

const numberList = (value: unknown): number[] | undefined => {
  if (!Array.isArray(value)) return undefined;
  const out = value.filter(
    (v): v is number => typeof v === 'number' && Number.isFinite(v),
  );
  return out.length ? out : undefined;
};

function evalPercentage(
  flagName: string,
  condition: Json,
  context: EvaluationContext,
): boolean {
  const value = condition.value;
  if (typeof value !== 'number' || Number.isNaN(value)) return false;
  if (value <= 0) return false;
  if (value >= 100) return true;
  const attribute =
    typeof condition.attribute === 'string' && condition.attribute !== ''
      ? condition.attribute
      : 'userId';
  const key = ctxString(context, attribute);
  if (key === undefined) return false;
  const bucket = fnv1a32(`${flagName}.${key}`) % 10000;
  return bucket < value * 100;
}

function evalUser(rules: Json, context: EvaluationContext): boolean {
  const email = ctxString(context, 'email');

  const emails = list(rules.email);
  if (emails) {
    if (!email || !emails.some((e) => e.toLowerCase() === email.toLowerCase()))
      return false;
  }

  const domains = list(rules.emailDomain);
  if (domains) {
    const at = email?.lastIndexOf('@') ?? -1;
    if (!email || at < 0) return false;
    const domain = email.slice(at + 1).toLowerCase();
    if (!domains.some((d) => d.replace(/^@/, '').toLowerCase() === domain))
      return false;
  }

  for (const field of ['userId', 'userType', 'tenantId'] as const) {
    const allowed = list(rules[field]);
    if (!allowed) continue;
    const actual = ctxString(context, field);
    if (actual === undefined || !allowed.includes(actual)) return false;
  }
  return true;
}

function evalTime(rules: Json, now: Date): boolean {
  const parse = (v: unknown): Date | null | undefined => {
    if (v === undefined || v === null || v === '') return undefined;
    if (typeof v !== 'string' && !(v instanceof Date)) return null;
    // A date-time without an offset means UTC (JS would otherwise read it as local time).
    let text = v;
    if (typeof v === 'string') {
      text = v.trim();
      if (text.includes('T') && !HAS_OFFSET.test(text)) text = `${text}Z`;
    }
    const d = new Date(text);
    return Number.isNaN(d.getTime()) ? null : d;
  };
  const start = parse(rules.startDate);
  const end = parse(rules.endDate);
  if (start === null || end === null) return false;
  if (start && now.getTime() < start.getTime()) return false;
  if (end && now.getTime() >= end.getTime()) return false;

  const days = numberList(rules.daysOfWeek);
  const hours = numberList(rules.hours);
  if (!days && !hours) return true;

  const timeZone =
    typeof rules.timeZone === 'string' && rules.timeZone !== ''
      ? rules.timeZone
      : 'UTC';
  let weekday: number;
  let hour: number;
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone,
      weekday: 'short',
      hour: 'numeric',
      hourCycle: 'h23',
    }).formatToParts(now);
    weekday = WEEKDAYS[parts.find((p) => p.type === 'weekday')?.value ?? ''];
    hour = Number(parts.find((p) => p.type === 'hour')?.value);
  } catch {
    return false; // unknown time zone
  }
  if (days && !days.includes(weekday)) return false;
  if (hours && !hours.includes(hour)) return false;
  return true;
}

function evalGeo(rules: Json, context: EvaluationContext): boolean {
  const countries = list(rules.countries);
  const regions = list(rules.regions);
  if (!countries && !regions) return true;

  let inList = true;
  for (const [allowed, key] of [
    [countries, 'country'],
    [regions, 'region'],
  ] as const) {
    if (!allowed) continue;
    const actual = ctxString(context, key);
    if (actual === undefined) return false;
    if (!allowed.some((a) => a.toLowerCase() === actual.toLowerCase()))
      inList = false;
  }
  return rules.allowList === false ? !inList : inList;
}

function evalDevice(rules: Json, context: EvaluationContext): boolean {
  for (const [field, key, ignoreCase] of [
    ['browsers', 'browser', true],
    ['os', 'os', true],
    ['versions', 'version', false],
  ] as const) {
    const allowed = list(rules[field]);
    if (!allowed) continue;
    const actual = ctxString(context, key);
    if (actual === undefined) return false;
    const match = ignoreCase
      ? allowed.some((a) => a.toLowerCase() === actual.toLowerCase())
      : allowed.includes(actual);
    if (!match) return false;
  }
  if (rules.mobile === true && context.mobile !== true) return false;
  return true;
}

function evalCondition(
  flagName: string,
  condition: unknown,
  context: EvaluationContext,
  now: Date,
): boolean {
  if (!isObject(condition)) return false;
  const rules = isObject(condition.rules) ? condition.rules : {};
  switch (condition.type) {
    case 'percentage':
      return evalPercentage(flagName, condition, context);
    case 'user':
      return evalUser(rules, context);
    case 'time':
      return evalTime(rules, now);
    case 'geo':
      return evalGeo(rules, context);
    case 'device':
      return evalDevice(rules, context);
    default:
      return false; // unknown types, including "custom", fail closed
  }
}

/**
 * Applies a flag's targeting conditions (spec steps 3–4). Callers handle
 * `isEnabled` and the environment check first.
 */
export function evaluateConditions(
  flag: { name: string; conditions?: unknown },
  context: EvaluationContext = {},
  now: Date = new Date(),
): boolean {
  try {
    const conditions = flag.conditions;
    if (
      !isObject(conditions) ||
      !Array.isArray(conditions.conditions) ||
      conditions.conditions.length === 0
    ) {
      return true;
    }
    const results = conditions.conditions.map((c) =>
      evalCondition(flag.name, c, context ?? {}, now),
    );
    return conditions.operator === 'OR'
      ? results.some(Boolean)
      : results.every(Boolean);
  } catch {
    return false;
  }
}
