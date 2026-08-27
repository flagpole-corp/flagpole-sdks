import 'package:flagpole/flagpole.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('FeatureFlag.fromJson', () {
    test('maps _id, name and isEnabled', () {
      final flag = FeatureFlag.fromJson({
        '_id': 'abc123',
        'name': 'new-checkout',
        'description': 'The redesigned checkout',
        'isEnabled': true,
        'environments': ['production', 'staging'],
        'conditions': {'percentage': 25},
        'createdAt': '2026-01-02T03:04:05.000Z',
      });

      expect(flag.id, 'abc123');
      expect(flag.name, 'new-checkout');
      expect(flag.isEnabled, isTrue);
      expect(flag.environments, ['production', 'staging']);
      expect(flag.conditions['percentage'], 25);
      expect(flag.createdAt, isNotNull);
    });

    test('defaults missing fields safely', () {
      final flag = FeatureFlag.fromJson({'name': 'x'});

      expect(flag.id, '');
      expect(flag.isEnabled, isFalse);
      expect(flag.environments, isEmpty);
      expect(flag.conditions, isEmpty);
      expect(flag.createdAt, isNull);
    });

    test('treats a non-boolean isEnabled as false', () {
      expect(FeatureFlag.fromJson({'name': 'x', 'isEnabled': 'true'}).isEnabled,
          isFalse);
      expect(FeatureFlag.fromJson({'name': 'x', 'isEnabled': 1}).isEnabled,
          isFalse);
    });
  });
}
