import 'package:flutter/widgets.dart';

import '../feature_flag.dart';
import '../flagpole_client.dart';
import '../flagpole_scope.dart';

/// Rebuilds [builder] with the current enabled-state of [flag] whenever it
/// changes.
///
/// ```dart
/// FeatureFlagBuilder(
///   flag: 'new-checkout',
///   builder: (context, isEnabled, _) =>
///       isEnabled ? const NewCheckout() : const LegacyCheckout(),
/// )
/// ```
///
/// Requires a [FlagpoleScope] ancestor.
class FeatureFlagBuilder extends StatelessWidget {
  const FeatureFlagBuilder({
    super.key,
    required this.flag,
    required this.builder,
    this.child,
  });

  final String flag;

  /// Called with the current enabled state. [child] is passed through untouched
  /// for the usual `AnimatedBuilder` optimisation.
  final Widget Function(BuildContext context, bool isEnabled, Widget? child)
      builder;

  final Widget? child;

  @override
  Widget build(BuildContext context) {
    final client = FlagpoleScope.of(context);
    return ListenableBuilder(
      listenable: client,
      builder: (context, child) =>
          builder(context, client.isEnabled(flag), child),
      child: child,
    );
  }
}

/// Shows [child] when [flag] is enabled, and [fallback] (or nothing) otherwise.
///
/// ```dart
/// FeatureGate(
///   flag: 'beta-banner',
///   child: const BetaBanner(),
/// )
/// ```
///
/// Requires a [FlagpoleScope] ancestor.
class FeatureGate extends StatelessWidget {
  const FeatureGate({
    super.key,
    required this.flag,
    required this.child,
    this.fallback,
  });

  final String flag;
  final Widget child;
  final Widget? fallback;

  @override
  Widget build(BuildContext context) {
    return FeatureFlagBuilder(
      flag: flag,
      builder: (context, isEnabled, _) =>
          isEnabled ? child : (fallback ?? const SizedBox.shrink()),
    );
  }
}

/// Convenience access to the nearest [FlagpoleClient] from a [BuildContext].
extension FlagpoleContext on BuildContext {
  /// The nearest [FlagpoleClient]. Establishes a dependency, so the widget
  /// rebuilds on flag changes.
  FlagpoleClient get flagpole => FlagpoleScope.of(this);

  /// Whether [flagName] is enabled. Rebuilds the calling widget on changes.
  bool isFeatureEnabled(String flagName) =>
      FlagpoleScope.of(this).isEnabled(flagName);

  /// The full [FeatureFlag] for [flagName], or `null`.
  FeatureFlag? featureFlag(String flagName) =>
      FlagpoleScope.of(this).flag(flagName);
}
