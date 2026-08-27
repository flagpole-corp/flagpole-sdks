/// The Flagpole backend a client talks to.
///
/// This selects the API/WebSocket host. It is distinct from the *flag*
/// environments passed to [FlagpoleClient] (`environments:`), which filter
/// which flags are loaded.
enum FlagpoleEnvironment {
  development,
  staging,
  production;

  /// REST base URL for this environment.
  String get apiUrl {
    switch (this) {
      case FlagpoleEnvironment.development:
        return 'http://localhost:5000';
      case FlagpoleEnvironment.staging:
        return 'https://api.staging.useflagpole.dev';
      case FlagpoleEnvironment.production:
        return 'https://useflagpole-api.onrender.com';
    }
  }

  /// WebSocket base URL for this environment.
  String get socketUrl {
    switch (this) {
      case FlagpoleEnvironment.development:
        return 'ws://localhost:5000';
      case FlagpoleEnvironment.staging:
        return 'wss://api.staging.useflagpole.dev';
      case FlagpoleEnvironment.production:
        return 'wss://useflagpole-api.onrender.com';
    }
  }
}

/// The recognised flag environments. Passing a flag environment that is not in
/// this list will simply never match.
const List<String> kFlagpoleEnvironments = [
  'development',
  'staging',
  'production',
];
