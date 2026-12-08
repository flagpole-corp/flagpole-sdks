import 'dart:convert';

import 'package:flagpole/flagpole.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

FlagpoleClient _client(
  List<Map<String, dynamic>> flags, {
  List<String>? environments,
  int status = 200,
}) {
  final mock = MockClient((_) async => http.Response(jsonEncode(flags), status));
  return FlagpoleClient(
    apiKey: 'fp_test',
    environment: FlagpoleEnvironment.production,
    environments: environments,
    enableRealtime: false,
    httpClient: mock,
  );
}

void main() {
  test('initialize loads flags and clears the loading state', () async {
    final client = _client([
      {'_id': '1', 'name': 'a', 'isEnabled': true, 'environments': <String>[]},
    ]);
    addTearDown(client.dispose);

    expect(client.isLoading, isTrue);
    await client.initialize();

    expect(client.isLoading, isFalse);
    expect(client.error, isNull);
    expect(client.flags.keys, ['a']);
    expect(client.isEnabled('a'), isTrue);
  });

  test('isEnabled is false for unknown flags', () async {
    final client = _client(const []);
    addTearDown(client.dispose);
    await client.initialize();

    expect(client.isEnabled('missing'), isFalse);
    expect(client.flag('missing'), isNull);
  });

  test('a disabled flag evaluates to false even when loaded', () async {
    final client = _client([
      {'_id': '1', 'name': 'a', 'isEnabled': false, 'environments': <String>[]},
    ]);
    addTearDown(client.dispose);
    await client.initialize();

    expect(client.flag('a'), isNotNull);
    expect(client.isEnabled('a'), isFalse);
  });

  test('environment targeting filters flags out', () async {
    final client = _client(
      [
        {
          '_id': '1',
          'name': 'prod-only',
          'isEnabled': true,
          'environments': ['production'],
        },
        {
          '_id': '2',
          'name': 'dev-only',
          'isEnabled': true,
          'environments': ['development'],
        },
      ],
      environments: ['production'],
    );
    addTearDown(client.dispose);
    await client.initialize();

    expect(client.isEnabled('prod-only'), isTrue);
    expect(client.isEnabled('dev-only'), isFalse);
    expect(client.flags.containsKey('dev-only'), isFalse);
  });

  test('captures API errors without throwing', () async {
    final client = _client(const [], status: 500);
    addTearDown(client.dispose);
    await client.initialize();

    expect(client.error, isA<FlagpoleApiException>());
    expect(client.isLoading, isFalse);
  });

  test('applyFlagUpdate upserts and notifies', () async {
    final client = _client(const []);
    addTearDown(client.dispose);
    await client.initialize();

    var notified = 0;
    client.addListener(() => notified++);

    client.applyFlagUpdate(const FeatureFlag(
      id: '9',
      name: 'live',
      isEnabled: true,
    ));

    expect(client.isEnabled('live'), isTrue);
    expect(notified, 1);
  });

  test('applyFlagDelete removes by id', () async {
    final client = _client([
      {'_id': '1', 'name': 'a', 'isEnabled': true, 'environments': <String>[]},
    ]);
    addTearDown(client.dispose);
    await client.initialize();

    client.applyFlagDelete('1');
    expect(client.flags, isEmpty);

    // Unknown id is a no-op.
    client.applyFlagDelete('nope');
    expect(client.flags, isEmpty);
  });

  test('refresh re-reads the current flag set', () async {
    var payload = [
      {'_id': '1', 'name': 'a', 'isEnabled': true, 'environments': <String>[]},
    ];
    final mock = MockClient((_) async => http.Response(jsonEncode(payload), 200));
    final client = FlagpoleClient(
      apiKey: 'fp_test',
      environment: FlagpoleEnvironment.production,
      enableRealtime: false,
      httpClient: mock,
    );
    addTearDown(client.dispose);

    await client.initialize();
    expect(client.isEnabled('a'), isTrue);

    payload = [
      {'_id': '1', 'name': 'a', 'isEnabled': false, 'environments': <String>[]},
    ];
    await client.refresh();
    expect(client.isEnabled('a'), isFalse);
  });

  group('X-Flagpole-Environment', () => {
    final scoped = [
      {'_id': '1', 'name': 'sit-only', 'isEnabled': true, 'environments': ['sit1']},
      {'_id': '2', 'name': 'prod-only', 'isEnabled': true, 'environments': ['production']},
    ];

    FlagpoleClient scopedClient(String header) {
      final mock = MockClient(
        (_) async => http.Response(
          jsonEncode(scoped),
          200,
          headers: {'x-flagpole-environment': header},
        ),
      );
      return FlagpoleClient(
        apiKey: 'fp_test',
        environment: FlagpoleEnvironment.production,
        environments: const ['production'],
        enableRealtime: false,
        httpClient: mock,
      );
    }

    test('a key environment replaces the configured environments', () async {
      final client = scopedClient('sit1');
      addTearDown(client.dispose);
      await client.initialize();

      expect(client.environments, ['sit1']);
      expect(client.isEnabled('sit-only'), isTrue);
      expect(client.isEnabled('prod-only'), isFalse);
    });

    test('a legacy key keeps the configured environments', () async {
      final client = scopedClient('*');
      addTearDown(client.dispose);
      await client.initialize();

      expect(client.environments, ['production']);
      expect(client.isEnabled('sit-only'), isFalse);
      expect(client.isEnabled('prod-only'), isTrue);
    });
  });
}
