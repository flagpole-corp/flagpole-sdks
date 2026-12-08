package flagpole

import (
	"fmt"
	"hash/fnv"
	"math"
	"regexp"
	"strconv"
	"strings"
	"time"
)

// EvalContext describes who is asking for a flag. Targeting rules match against
// it. Recognized keys: userId, tenantId, email, userType, country, region,
// browser, os, version and mobile (bool). Any other key can be used as a
// percentage bucketing attribute. See spec/evaluation.md.
type EvalContext map[string]any

var hasOffset = regexp.MustCompile(`(?i)(Z|[+-]\d{2}:?\d{2})$`)

// FNV1a32 is the 32-bit FNV-1a hash of s's UTF-8 bytes, used for percentage
// bucketing.
func FNV1a32(s string) uint32 {
	h := fnv.New32a()
	_, _ = h.Write([]byte(s))
	return h.Sum32()
}

// EvaluateConditions applies a flag's targeting conditions (spec steps 3-4) for
// ctx at instant now. Callers handle IsEnabled and the environment check first.
// It never panics.
func EvaluateConditions(flagName string, conditions map[string]any, ctx EvalContext, now time.Time) (result bool) {
	defer func() {
		if recover() != nil {
			result = false
		}
	}()
	if conditions == nil {
		return true
	}
	items, ok := conditions["conditions"].([]any)
	if !ok || len(items) == 0 {
		return true
	}
	if ctx == nil {
		ctx = EvalContext{}
	}
	orMode := conditions["operator"] == "OR"
	for _, item := range items {
		matched := evalCondition(flagName, item, ctx, now)
		if orMode && matched {
			return true
		}
		if !orMode && !matched {
			return false
		}
	}
	return !orMode
}

func evalCondition(flagName string, raw any, ctx EvalContext, now time.Time) bool {
	cond, ok := raw.(map[string]any)
	if !ok {
		return false
	}
	rules, ok := cond["rules"].(map[string]any)
	if !ok {
		rules = map[string]any{}
	}
	switch cond["type"] {
	case "percentage":
		return evalPercentage(flagName, cond, ctx)
	case "user":
		return evalUser(rules, ctx)
	case "time":
		return evalTime(rules, now)
	case "geo":
		return evalGeo(rules, ctx)
	case "device":
		return evalDevice(rules, ctx)
	default:
		return false // unknown types, including "custom", fail closed
	}
}

// ctxString returns a context value as a string; ok is false when it is
// missing, nil or empty.
func ctxString(ctx EvalContext, key string) (string, bool) {
	v, present := ctx[key]
	if !present || v == nil {
		return "", false
	}
	var s string
	switch t := v.(type) {
	case string:
		s = t
	case bool:
		s = strconv.FormatBool(t)
	case float64:
		if t == math.Trunc(t) && math.Abs(t) < 1e15 {
			s = strconv.FormatInt(int64(t), 10)
		} else {
			s = strconv.FormatFloat(t, 'f', -1, 64)
		}
	case float32:
		s = strconv.FormatFloat(float64(t), 'f', -1, 32)
	default:
		s = fmt.Sprint(t)
	}
	return s, s != ""
}

// stringList normalizes a rule list: string entries, trimmed, non-empty. A nil
// result means "not specified".
func stringList(v any) []string {
	arr, ok := v.([]any)
	if !ok {
		if strs, ok := v.([]string); ok {
			arr = make([]any, len(strs))
			for i, s := range strs {
				arr[i] = s
			}
		} else {
			return nil
		}
	}
	var out []string
	for _, e := range arr {
		if s, ok := e.(string); ok {
			if s = strings.TrimSpace(s); s != "" {
				out = append(out, s)
			}
		}
	}
	return out
}

func intList(v any) []int {
	arr, ok := v.([]any)
	if !ok {
		return nil
	}
	var out []int
	for _, e := range arr {
		switch n := e.(type) {
		case float64:
			out = append(out, int(n))
		case int:
			out = append(out, n)
		}
	}
	return out
}

func containsFold(list []string, s string) bool {
	for _, e := range list {
		if strings.EqualFold(e, s) {
			return true
		}
	}
	return false
}

func containsExact(list []string, s string) bool {
	for _, e := range list {
		if e == s {
			return true
		}
	}
	return false
}

func containsInt(list []int, n int) bool {
	for _, e := range list {
		if e == n {
			return true
		}
	}
	return false
}

func evalPercentage(flagName string, cond map[string]any, ctx EvalContext) bool {
	value, ok := cond["value"].(float64)
	if !ok || math.IsNaN(value) {
		return false
	}
	if value <= 0 {
		return false
	}
	if value >= 100 {
		return true
	}
	attribute, _ := cond["attribute"].(string)
	if attribute == "" {
		attribute = "userId"
	}
	key, ok := ctxString(ctx, attribute)
	if !ok {
		return false
	}
	bucket := FNV1a32(flagName+"."+key) % 10000
	return float64(bucket) < value*100
}

func evalUser(rules map[string]any, ctx EvalContext) bool {
	email, hasEmail := ctxString(ctx, "email")

	if emails := stringList(rules["email"]); emails != nil {
		if !hasEmail || !containsFold(emails, email) {
			return false
		}
	}

	if domains := stringList(rules["emailDomain"]); domains != nil {
		at := strings.LastIndex(email, "@")
		if !hasEmail || at < 0 {
			return false
		}
		domain := email[at+1:]
		matched := false
		for _, d := range domains {
			if strings.EqualFold(strings.TrimPrefix(d, "@"), domain) {
				matched = true
				break
			}
		}
		if !matched {
			return false
		}
	}

	for _, field := range []string{"userId", "userType", "tenantId"} {
		allowed := stringList(rules[field])
		if allowed == nil {
			continue
		}
		actual, ok := ctxString(ctx, field)
		if !ok || !containsExact(allowed, actual) {
			return false
		}
	}
	return true
}

// parseDate returns (zero, true) when not specified and ok=false when unparseable.
func parseDate(v any) (t time.Time, specified bool, ok bool) {
	if v == nil {
		return time.Time{}, false, true
	}
	s, isString := v.(string)
	if !isString {
		return time.Time{}, true, false
	}
	s = strings.TrimSpace(s)
	if s == "" {
		return time.Time{}, false, true
	}
	if strings.Contains(s, "T") {
		if !hasOffset.MatchString(s) {
			s += "Z" // no offset means UTC
		}
		parsed, err := time.Parse(time.RFC3339Nano, normalizeOffset(s))
		if err != nil {
			return time.Time{}, true, false
		}
		return parsed, true, true
	}
	parsed, err := time.Parse("2006-01-02", s)
	if err != nil {
		return time.Time{}, true, false
	}
	return parsed, true, true
}

// normalizeOffset turns a trailing "+0100" into "+01:00" for RFC 3339 parsing.
func normalizeOffset(s string) string {
	n := len(s)
	if n >= 5 && (s[n-5] == '+' || s[n-5] == '-') && !strings.Contains(s[n-5:], ":") {
		return s[:n-2] + ":" + s[n-2:]
	}
	return s
}

func evalTime(rules map[string]any, now time.Time) bool {
	start, hasStart, ok := parseDate(rules["startDate"])
	if !ok {
		return false
	}
	end, hasEnd, ok := parseDate(rules["endDate"])
	if !ok {
		return false
	}
	if hasStart && now.Before(start) {
		return false
	}
	if hasEnd && !now.Before(end) {
		return false
	}

	days := intList(rules["daysOfWeek"])
	hours := intList(rules["hours"])
	if days == nil && hours == nil {
		return true
	}

	tzName, _ := rules["timeZone"].(string)
	if tzName == "" {
		tzName = "UTC"
	}
	loc, err := time.LoadLocation(tzName)
	if err != nil {
		return false
	}
	local := now.In(loc)
	if days != nil && !containsInt(days, int(local.Weekday())) {
		return false
	}
	if hours != nil && !containsInt(hours, local.Hour()) {
		return false
	}
	return true
}

func evalGeo(rules map[string]any, ctx EvalContext) bool {
	countries := stringList(rules["countries"])
	regions := stringList(rules["regions"])
	if countries == nil && regions == nil {
		return true
	}
	inList := true
	checks := []struct {
		allowed []string
		key     string
	}{
		{countries, "country"},
		{regions, "region"},
	}
	for _, c := range checks {
		if c.allowed == nil {
			continue
		}
		actual, ok := ctxString(ctx, c.key)
		if !ok {
			return false
		}
		if !containsFold(c.allowed, actual) {
			inList = false
		}
	}
	if allow, ok := rules["allowList"].(bool); ok && !allow {
		return !inList
	}
	return inList
}

func evalDevice(rules map[string]any, ctx EvalContext) bool {
	checks := []struct {
		field      string
		key        string
		ignoreCase bool
	}{
		{"browsers", "browser", true},
		{"os", "os", true},
		{"versions", "version", false},
	}
	for _, c := range checks {
		allowed := stringList(rules[c.field])
		if allowed == nil {
			continue
		}
		actual, ok := ctxString(ctx, c.key)
		if !ok {
			return false
		}
		if c.ignoreCase && !containsFold(allowed, actual) {
			return false
		}
		if !c.ignoreCase && !containsExact(allowed, actual) {
			return false
		}
	}
	if mobile, ok := rules["mobile"].(bool); ok && mobile {
		if isMobile, ok := ctx["mobile"].(bool); !ok || !isMobile {
			return false
		}
	}
	return true
}
