/// Flutter SDK for [Flagpole](https://useflagpole.dev) feature flags.
///
/// Wrap your app in a [FlagpoleScope], then read flags with
/// [FeatureFlagBuilder], [FeatureGate], `context.isFeatureEnabled('…')`, or the
/// [FlagpoleClient] directly.
library;

export 'src/api_client.dart' show FlagSet, FlagpoleApiClient, FlagpoleApiException;
export 'src/feature_flag.dart' show FeatureFlag;
export 'src/flagpole_client.dart' show FlagpoleClient;
export 'src/flagpole_config.dart'
    show FlagpoleEnvironment, kFlagpoleEnvironments;
export 'src/flagpole_scope.dart' show FlagpoleScope;
export 'src/widgets/feature_flag_builder.dart'
    show FeatureFlagBuilder, FeatureGate, FlagpoleContext;
