import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import 'package:socket_io_client/socket_io_client.dart' as io;

import 'api_client.dart';
import 'feature_flag.dart';
import 'flagpole_config.dart';

/// Loads feature flags from Flagpole, keeps them up to date over a WebSocket,
/// and evaluates them with environment targeting.
///
/// It is a [ChangeNotifier]: listeners are notified whenever the flag set,
/// loading state, connection state, or error changes. [FlagpoleScope] wires it
/// into the widget tree, but you can also use it directly with a
/// [ListenableBuilder] or your state-management library of choice.
///
/// ```dart
/// final flagpole = FlagpoleClient(apiKey: 'fp_live_...');
/// await flagpole.initialize();
/// if (flagpole.isEnabled('new-checkout')) { ... }
/// ```
///
/// Always call [dispose] on a client you created yourself.
class FlagpoleClient extends ChangeNotifier {
  factory FlagpoleClient({
    required String apiKey,
    FlagpoleEnvironment? environment,
    List<String>? environments,
    Duration requestTimeout = const Duration(seconds: 10),
    bool enableRealtime = true,
    FlagpoleApiClient? apiClient,
    http.Client? httpClient,
  }) {
    final env = environment ??
        (kReleaseMode
            ? FlagpoleEnvironment.production
            : FlagpoleEnvironment.development);
    final filter = (environments == null || environments.isEmpty)
        ? List<String>.unmodifiable(kFlagpoleEnvironments)
        : List<String>.unmodifiable(environments);
    return FlagpoleClient._(
      apiKey: apiKey,
      environment: env,
      enableRealtime: enableRealtime,
      environmentFilter: filter,
      api: apiClient ??
          FlagpoleApiClient(
            baseUrl: env.apiUrl,
            apiKey: apiKey,
            timeout: requestTimeout,
            httpClient: httpClient,
          ),
    );
  }

  FlagpoleClient._({
    required this.apiKey,
    required this.environment,
    required this.enableRealtime,
    required List<String> environmentFilter,
    required FlagpoleApiClient api,
  })  : _environmentFilter = environmentFilter,
        _api = api;

  /// API key from the Flagpole dashboard.
  final String apiKey;

  /// Which Flagpole backend to talk to.
  final FlagpoleEnvironment environment;

  /// Whether to open a WebSocket for live updates.
  final bool enableRealtime;

  final FlagpoleApiClient _api;
  final List<String> _environmentFilter;

  io.Socket? _socket;
  Map<String, FeatureFlag> _flags = const {};

  /// From `X-Flagpole-Environment`: replaces [environmentFilter] when set.
  String? _serverEnvironment;
  bool _isLoading = true;
  bool _isConnected = false;
  Object? _error;
  bool _disposed = false;

  /// All loaded flags, keyed by [FeatureFlag.name]. Unmodifiable.
  Map<String, FeatureFlag> get flags => Map.unmodifiable(_flags);

  /// True until the first fetch completes (successfully or not).
  bool get isLoading => _isLoading;

  /// Whether the live-updates WebSocket is currently connected.
  bool get isConnected => _isConnected;

  /// The last error from a fetch or the socket, or `null`.
  Object? get error => _error;

  /// The configured flag environments.
  List<String> get environmentFilter => _environmentFilter;

  /// The environments this client evaluates for: the API key's environment
  /// when the server reports one (`X-Flagpole-Environment`), otherwise
  /// [environmentFilter].
  List<String> get environments {
    final scoped = _serverEnvironment;
    return scoped != null ? [scoped] : _environmentFilter;
  }

  /// Fetch the initial flag set and, if [enableRealtime], open the WebSocket.
  ///
  /// Safe to call more than once; a repeat call just refreshes over REST.
  Future<void> initialize() async {
    await refresh();
    if (enableRealtime) connect();
  }

  /// Re-fetch every flag over REST. Does not touch the WebSocket.
  Future<void> refresh() async {
    try {
      final loaded = await _api.fetchFlagSet(environments: _environmentFilter);
      _serverEnvironment = loaded.environment;
      _flags = {
        for (final flag in loaded.flags)
          if (_matchesEnvironment(flag)) flag.name: flag,
      };
      _error = null;
    } catch (e) {
      _error = e;
    } finally {
      _isLoading = false;
      _notify();
    }
  }

  /// Whether [flagName] is on for this client's environments.
  ///
  /// Returns `false` for unknown flags and for flags whose `environments` do
  /// not intersect this client's [environmentFilter].
  bool isEnabled(String flagName) {
    final flag = _flags[flagName];
    if (flag == null) return false;
    return flag.isEnabled && _matchesEnvironment(flag);
  }

  /// The full [FeatureFlag] for [flagName], or `null` if it is not loaded.
  FeatureFlag? flag(String flagName) => _flags[flagName];

  /// Open the live-updates WebSocket. No-op if already connected or disposed.
  void connect() {
    if (_disposed || _socket != null) return;

    final socket = io.io(
      environment.socketUrl,
      io.OptionBuilder()
          .setTransports(['websocket', 'polling'])
          .setAuth({'apiKey': apiKey})
          .setQuery({'environments': _environmentFilter.join(',')})
          .disableAutoConnect()
          .enableForceNew()
          .setReconnectionAttempts(3)
          .setTimeout(20000)
          .build(),
    );

    socket.onConnect((_) {
      _isConnected = true;
      _error = null;
      _notify();
    });
    socket.onDisconnect((_) {
      _isConnected = false;
      _notify();
    });
    socket.onConnectError((err) {
      _error = err is Object ? err : Exception('WebSocket connection failed');
      _notify();
    });
    socket.on('featureFlags', (data) {
      if (data is List) {
        replaceFlags(
          data
              .whereType<Map>()
              .map((e) => FeatureFlag.fromJson(Map<String, dynamic>.from(e)))
              .toList(),
        );
      }
    });
    socket.on('featureFlagUpdate', (data) {
      if (data is Map) {
        applyFlagUpdate(FeatureFlag.fromJson(Map<String, dynamic>.from(data)));
      }
    });
    socket.on('featureFlagDelete', (data) {
      if (data != null) applyFlagDelete(data.toString());
    });

    _socket = socket;
    socket.connect();
  }

  /// Close the WebSocket. Flags already loaded stay available.
  void disconnect() {
    _socket?.dispose();
    _socket = null;
    if (_isConnected) {
      _isConnected = false;
      _notify();
    }
  }

  /// Replace the entire flag set (used for the socket's `featureFlags` event).
  ///
  /// Exposed for advanced use — e.g. seeding flags from a push-notification
  /// payload or a cache.
  void replaceFlags(List<FeatureFlag> list) {
    _flags = {
      for (final flag in list)
        if (_matchesEnvironment(flag)) flag.name: flag,
    };
    _notify();
  }

  /// Upsert a single flag (the socket's `featureFlagUpdate` event). If the flag
  /// no longer targets this client's environments it is removed.
  void applyFlagUpdate(FeatureFlag flag) {
    if (!_matchesEnvironment(flag)) {
      if (_flags.containsKey(flag.name)) {
        _flags = Map.of(_flags)..remove(flag.name);
        _notify();
      }
      return;
    }
    _flags = Map.of(_flags)..[flag.name] = flag;
    _notify();
  }

  /// Remove a flag by [FeatureFlag.id] (the socket's `featureFlagDelete` event).
  void applyFlagDelete(String flagId) {
    String? target;
    for (final entry in _flags.entries) {
      if (entry.value.id == flagId) {
        target = entry.key;
        break;
      }
    }
    if (target == null) return;
    _flags = Map.of(_flags)..remove(target);
    _notify();
  }

  bool _matchesEnvironment(FeatureFlag flag) {
    if (flag.environments.isEmpty) return true;
    return flag.environments.any(environments.contains);
  }

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    _socket?.dispose();
    _socket = null;
    _api.close();
    super.dispose();
  }
}
