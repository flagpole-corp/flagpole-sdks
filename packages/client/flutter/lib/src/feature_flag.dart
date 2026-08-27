/// A single feature flag as returned by the Flagpole API.
class FeatureFlag {
  const FeatureFlag({
    required this.id,
    required this.name,
    required this.isEnabled,
    this.description = '',
    this.project = '',
    this.organization = '',
    this.conditions = const {},
    this.environments = const [],
    this.createdAt,
    this.updatedAt,
  });

  /// The flag's database id (`_id` in the API payload).
  final String id;

  /// The unique flag key used with [FlagpoleClient.isEnabled].
  final String name;

  final String description;

  /// Whether the flag is switched on. Note this is the raw value — use
  /// [FlagpoleClient.isEnabled] to also apply environment targeting.
  final bool isEnabled;

  final String project;
  final String organization;

  /// Targeting rules (percentage rollouts, user rules, …). Shape is
  /// intentionally loose; read specific keys as needed.
  final Map<String, dynamic> conditions;

  /// Environments this flag applies to. An empty list means "all".
  final List<String> environments;

  final DateTime? createdAt;
  final DateTime? updatedAt;

  factory FeatureFlag.fromJson(Map<String, dynamic> json) {
    return FeatureFlag(
      id: (json['_id'] ?? json['id'] ?? '').toString(),
      name: (json['name'] ?? '').toString(),
      description: (json['description'] ?? '').toString(),
      isEnabled: json['isEnabled'] == true,
      project: (json['project'] ?? '').toString(),
      organization: (json['organization'] ?? '').toString(),
      conditions: json['conditions'] is Map
          ? Map<String, dynamic>.from(json['conditions'] as Map)
          : const {},
      environments: json['environments'] is List
          ? List<String>.from(
              (json['environments'] as List).map((e) => e.toString()))
          : const [],
      createdAt: _parseDate(json['createdAt']),
      updatedAt: _parseDate(json['updatedAt']),
    );
  }

  static DateTime? _parseDate(dynamic value) {
    if (value is String && value.isNotEmpty) {
      return DateTime.tryParse(value);
    }
    return null;
  }

  @override
  String toString() => 'FeatureFlag($name, isEnabled: $isEnabled)';
}
