import 'package:flutter/widgets.dart';

import 'flagpole_client.dart';
import 'flagpole_config.dart';

/// Provides a [FlagpoleClient] to the widget subtree and rebuilds dependents
/// whenever flags change.
///
/// The default constructor creates and owns the client (fetching flags and
/// opening the live-updates socket on mount, disposing on unmount):
///
/// ```dart
/// FlagpoleScope(
///   apiKey: 'fp_live_your_api_key',
///   environments: ['production'],
///   child: MyApp(),
/// )
/// ```
///
/// Use [FlagpoleScope.value] to share a client you manage yourself (e.g. in
/// tests, or when the client outlives the widget tree).
class FlagpoleScope extends StatefulWidget {
  const FlagpoleScope({
    super.key,
    required this.apiKey,
    this.environment,
    this.environments,
    this.autoInitialize = true,
    required this.child,
  }) : client = null;

  const FlagpoleScope.value({
    super.key,
    required FlagpoleClient this.client,
    required this.child,
  })  : apiKey = '',
        environment = null,
        environments = null,
        autoInitialize = false;

  /// API key from the Flagpole dashboard. Ignored when using [FlagpoleScope.value].
  final String apiKey;

  /// Which Flagpole backend to use. Defaults to production in release builds,
  /// development otherwise.
  final FlagpoleEnvironment? environment;

  /// Flag environments to load. Defaults to all.
  final List<String>? environments;

  /// Whether to call [FlagpoleClient.initialize] on mount. Default constructor
  /// only.
  final bool autoInitialize;

  /// A caller-owned client, set only via [FlagpoleScope.value].
  final FlagpoleClient? client;

  final Widget child;

  /// The nearest [FlagpoleClient]. Throws if there is no [FlagpoleScope] above.
  static FlagpoleClient of(BuildContext context) {
    final client = maybeOf(context);
    assert(
      client != null,
      'FlagpoleScope.of() was called with a context that does not contain a '
      'FlagpoleScope.\nWrap your app (or the relevant subtree) in a FlagpoleScope.',
    );
    return client!;
  }

  /// The nearest [FlagpoleClient], or `null` if there is no [FlagpoleScope].
  static FlagpoleClient? maybeOf(BuildContext context) {
    return context
        .dependOnInheritedWidgetOfExactType<_FlagpoleInherited>()
        ?.notifier;
  }

  @override
  State<FlagpoleScope> createState() => _FlagpoleScopeState();
}

class _FlagpoleScopeState extends State<FlagpoleScope> {
  late FlagpoleClient _client;
  bool _ownsClient = false;

  @override
  void initState() {
    super.initState();
    _createClient();
  }

  void _createClient() {
    if (widget.client != null) {
      _client = widget.client!;
      _ownsClient = false;
      return;
    }
    _client = FlagpoleClient(
      apiKey: widget.apiKey,
      environment: widget.environment,
      environments: widget.environments,
    );
    _ownsClient = true;
    if (widget.autoInitialize) {
      _client.initialize();
    }
  }

  @override
  void didUpdateWidget(FlagpoleScope oldWidget) {
    super.didUpdateWidget(oldWidget);
    final identityChanged = widget.client != oldWidget.client ||
        widget.apiKey != oldWidget.apiKey ||
        widget.environment != oldWidget.environment ||
        !_listEquals(widget.environments, oldWidget.environments);
    if (identityChanged) {
      if (_ownsClient) _client.dispose();
      _createClient();
    }
  }

  @override
  void dispose() {
    if (_ownsClient) _client.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return _FlagpoleInherited(notifier: _client, child: widget.child);
  }
}

class _FlagpoleInherited extends InheritedNotifier<FlagpoleClient> {
  const _FlagpoleInherited({
    required FlagpoleClient super.notifier,
    required super.child,
  });
}

bool _listEquals(List<String>? a, List<String>? b) {
  if (identical(a, b)) return true;
  if (a == null || b == null) return a == b;
  if (a.length != b.length) return false;
  for (var i = 0; i < a.length; i++) {
    if (a[i] != b[i]) return false;
  }
  return true;
}
