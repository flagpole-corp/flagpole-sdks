import 'package:flagpole/flagpole.dart';
// Flutter 3.47+ moves Material to package:material_ui. Keep the classic import so
// the example runs on every Flutter version this SDK supports.
// ignore: deprecated_member_use
import 'package:flutter/material.dart';

// Replace with your key from https://app.useflagpole.dev
const _apiKey = 'fp_live_your_api_key';

void main() => runApp(const ExampleApp());

class ExampleApp extends StatelessWidget {
  const ExampleApp({super.key});

  @override
  Widget build(BuildContext context) {
    return FlagpoleScope(
      apiKey: _apiKey,
      environments: const ['development'],
      child: MaterialApp(
        title: 'Flagpole example',
        theme: ThemeData(colorSchemeSeed: Colors.indigo, useMaterial3: true),
        home: const HomePage(),
      ),
    );
  }
}

class HomePage extends StatelessWidget {
  const HomePage({super.key});

  @override
  Widget build(BuildContext context) {
    final flagpole = context.flagpole;

    return Scaffold(
      appBar: AppBar(title: const Text('Flagpole example')),
      body: ListenableBuilder(
        listenable: flagpole,
        builder: (context, _) {
          if (flagpole.isLoading) {
            return const Center(child: CircularProgressIndicator());
          }
          if (flagpole.error != null && flagpole.flags.isEmpty) {
            return Center(child: Text('Failed to load flags:\n${flagpole.error}'));
          }

          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              // 1. Rebuild on a single flag.
              FeatureFlagBuilder(
                flag: 'new-home-design',
                builder: (context, isEnabled, _) => Card(
                  child: ListTile(
                    leading: Icon(isEnabled ? Icons.check_circle : Icons.cancel),
                    title: const Text('new-home-design'),
                    subtitle: Text(isEnabled ? 'enabled' : 'disabled'),
                  ),
                ),
              ),

              // 2. Show a widget only when a flag is on.
              const FeatureGate(
                flag: 'beta-banner',
                child: Card(
                  color: Colors.amber,
                  child: ListTile(title: Text('👋 You are on the beta')),
                ),
              ),

              // 3. Imperative check.
              if (context.isFeatureEnabled('promo-2026'))
                const Card(child: ListTile(title: Text('Promo is live'))),

              const Divider(),
              Text('Connected: ${flagpole.isConnected}'),
              Text('Loaded ${flagpole.flags.length} flag(s)'),
              for (final flag in flagpole.flags.values)
                Text('· ${flag.name} → ${flag.isEnabled}'),
            ],
          );
        },
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: flagpole.refresh,
        child: const Icon(Icons.refresh),
      ),
    );
  }
}
