import 'package:flagpole/flagpole.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('each environment exposes an http and ws URL', () {
    for (final env in FlagpoleEnvironment.values) {
      expect(env.apiUrl, startsWith('http'));
      expect(env.socketUrl, anyOf(startsWith('ws://'), startsWith('wss://')));
    }
  });

  test('production points at the hosted API', () {
    expect(FlagpoleEnvironment.production.apiUrl,
        'https://useflagpole-api.onrender.com');
    expect(FlagpoleEnvironment.production.socketUrl,
        'wss://useflagpole-api.onrender.com');
  });

  test('kFlagpoleEnvironments lists the three known names', () {
    expect(kFlagpoleEnvironments, ['development', 'staging', 'production']);
  });
}
