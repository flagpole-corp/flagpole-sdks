import 'dart:convert';

import 'package:http/http.dart' as http;

import 'feature_flag.dart';

/// Thrown when the Flagpole REST API returns a non-2xx response.
class FlagpoleApiException implements Exception {
  FlagpoleApiException(this.statusCode, this.body);

  final int statusCode;
  final String body;

  @override
  String toString() => 'FlagpoleApiException($statusCode): $body';
}

/// The flags of one fetch, plus the API key's environment when the key is
/// scoped to one (`null` for a legacy project-wide key or an API without the
/// header).
class FlagSet {
  const FlagSet(this.flags, this.environment);

  final List<FeatureFlag> flags;
  final String? environment;
}

/// Minimal REST client for the Flagpole SDK endpoint.
class FlagpoleApiClient {
  FlagpoleApiClient({
    required this.baseUrl,
    required this.apiKey,
    this.timeout = const Duration(seconds: 10),
    http.Client? httpClient,
  }) : _http = httpClient ?? http.Client();

  final String baseUrl;
  final String apiKey;
  final Duration timeout;
  final http.Client _http;

  Map<String, String> get _headers => {
        'Content-Type': 'application/json',
        'x-api-key': apiKey,
      };

  /// Response header naming the API key's environment (spec/evaluation.md).
  static const environmentHeader = 'x-flagpole-environment';

  /// `GET /api/feature-flags/sdk` — the full flag set for this API key,
  /// optionally filtered server-side by [environments].
  Future<List<FeatureFlag>> fetchFlags({List<String>? environments}) async =>
      (await fetchFlagSet(environments: environments)).flags;

  /// Like [fetchFlags], plus the API key's environment from the
  /// `X-Flagpole-Environment` response header.
  Future<FlagSet> fetchFlagSet({List<String>? environments}) async {
    final query = <String, String>{};
    if (environments != null && environments.isNotEmpty) {
      query['environments'] = environments.join(',');
    }

    final uri = Uri.parse('$baseUrl/api/feature-flags/sdk')
        .replace(queryParameters: query.isEmpty ? null : query);

    final response = await _http.get(uri, headers: _headers).timeout(timeout);

    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw FlagpoleApiException(response.statusCode, response.body);
    }

    final decoded = jsonDecode(response.body);
    if (decoded is! List) {
      throw FlagpoleApiException(
        response.statusCode,
        'Expected a JSON array, got ${decoded.runtimeType}',
      );
    }

    final flags = decoded
        .whereType<Map>()
        .map((e) => FeatureFlag.fromJson(Map<String, dynamic>.from(e)))
        .toList(growable: false);
    return FlagSet(flags, scopedEnvironment(response.headers[environmentHeader]));
  }

  /// An environment key, or `null` for `*`, blank or a missing header.
  static String? scopedEnvironment(String? header) {
    final value = header?.trim() ?? '';
    return value.isEmpty || value == '*' ? null : value;
  }

  void close() => _http.close();
}
