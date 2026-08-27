# Flagpole SDKs Monorepo

A comprehensive monorepo containing all Flagpole feature flag SDKs for different platforms and frameworks.

## 📦 Packages

### Server-Side SDKs

- **[@flagpole/node](./packages/server/node)** - Node.js SDK with Express middleware support

### Client-Side SDKs

- **[@flagpole/react](./packages/client/react)** - React SDK with hooks, context, and an HOC
- **[@flagpole/react-native](./packages/client/react-native)** - React Native SDK with app-state-aware WebSocket handling
- **[@flagpole/vue](./packages/client/vue)** - Vue 3 SDK with composables, a directive, and a plugin
- **[@flagpole/angular](./packages/client/angular)** - Angular SDK with a service, directive, pipe, and route guard

### Build tooling per package

Nx orchestrates every package (caching, `affected`, `run-many`), but each one keeps the
build that suits its framework:

| Package | `build` runs | Output |
| --- | --- | --- |
| `node`, `react`, `react-native` | `@nx/js:tsc` + `tools/scripts/finalize-package-json.mjs` | `dist/packages/<path>` |
| `vue` | `vite build` (library mode) | `packages/client/vue/dist` |
| `angular` | `ng-packagr` | `packages/client/angular/dist` |

## 🚀 Quick Start

### Prerequisites

- Node.js 16+
- npm 8+

### Installation

```bash
# Clone the repository
git clone git@github.com:flagpole-corp/flagpole-sdks.git
cd flagpole-sdks

# Install dependencies
npm install

# Build all packages
npm run build

# Run tests
npm run test
```

### Development

```bash
# Start development mode
npm run dev

# Build specific package
nx run node:build

# Test specific package
nx run node:test

# Lint all packages
npm run lint
```

## 🛠️ Scripts & Commands

### Basic Commands

```bash
# Install and setup
make install              # Install all dependencies
make setup               # Full setup for new developers

# Development
make build               # Build all packages
make test                # Run all tests
make lint                # Lint all packages
make clean               # Clean build artifacts

# Individual packages
make build-node          # Build Node.js SDK
make test-node           # Test Node.js SDK
make deploy-node         # Deploy Node.js SDK
```

### Advanced Commands

```bash
# Affected packages only
make build-affected      # Build only affected packages
make test-affected       # Test only affected packages
make deploy-affected     # Deploy only affected packages

# Version management
make version-patch       # Bump patch version
make version-minor       # Bump minor version
make version-major       # Bump major version

# Deployment
make deploy-all          # Deploy all packages
make deploy-all-dry      # Dry run deploy all packages
```

### Using Scripts Directly

```bash
# Comprehensive deployment
./scripts/deploy.sh --help                    # Show help
./scripts/deploy.sh node                      # Deploy Node.js SDK
./scripts/deploy.sh --all --dry-run          # Dry run all packages
./scripts/deploy.sh --affected               # Deploy affected packages
./scripts/deploy.sh node react --tag beta    # Deploy specific packages with beta tag

# Individual package deployment
./scripts/deploy-package.sh node patch latest false

# Version management
./scripts/version.sh patch all               # Bump patch for all
./scripts/version.sh minor affected          # Bump minor for affected
./scripts/version.sh patch "node react"      # Bump specific packages

# Health check
./scripts/check.sh                           # Run complete health check
```

## 📋 Package Management

### Adding a New Package

```bash
# Create new library
nx g @nx/js:lib new-package --directory=packages/client

# Update the package configuration
# Edit packages/client/new-package/project.json
```

### Package Structure

```
packages/
├── server/              # Server-side SDKs
│   └── node/            # @flagpole/node
└── client/              # Client-side SDKs
    ├── react/           # @flagpole/react
    ├── react-native/    # @flagpole/react-native
    ├── vue/             # @flagpole/vue
    └── angular/         # @flagpole/angular
```

### Dependencies

Each package manages its own dependencies but shares common dev dependencies at the root level.

## 🔄 CI/CD Pipeline

### GitHub Actions Workflow

- **On Pull Request**: Test and lint affected packages
- **On Push to Main**: Test, build, and optionally deploy
- **On Release**: Deploy all packages to npm
- **On Push to Develop**: Deploy beta versions

### Manual Deployment

```bash
# Check what will be deployed
./scripts/deploy.sh --affected --dry-run

# Deploy affected packages
./scripts/deploy.sh --affected

# Deploy specific package
./scripts/deploy.sh node --tag latest

# Deploy all packages (use with caution)
./scripts/deploy.sh --all
```

## 🧪 Testing Strategy

### Running Tests

```bash
# All tests
npm run test

# Affected tests only
npm run test:affected

# Specific package
nx run node:test

# With coverage
nx run node:test --coverage
```

### Test Structure

- Unit tests: `*.spec.ts` or `*.test.ts`
- Integration tests: `*.integration.test.ts`
- E2E tests: `*.e2e.test.ts`

## 📊 Monitoring & Analytics

### Nx Cloud Integration

This repository is configured to use Nx Cloud for:

- Distributed task execution
- Build caching
- Analytics and insights

### Package Analytics

```bash
# View dependency graph
npm run graph

# View affected packages
npm run affected:graph

# Workspace analysis
npx nx workspace-lint
```

## 🔧 Configuration

### Nx Configuration

- **nx.json**: Workspace configuration
- **project.json**: Individual package configuration
- **tsconfig.base.json**: Shared TypeScript configuration

### Package Configuration

Each package has its own:

- `package.json`: Package metadata and dependencies
- `tsconfig.json`: TypeScript configuration
- `jest.config.js`: Test configuration
- `project.json`: Nx project configuration

## 📚 Documentation

### Package Documentation

- [Node.js SDK](./packages/server/node/README.md)
- [React SDK](./packages/client/react/README.md)
- [React Native SDK](./packages/client/react-native/README.md)
- [Vue SDK](./packages/client/vue/README.md)
- [Angular SDK](./packages/client/angular/README.md)

### API Documentation

Each package maintains its own API documentation in its respective README.

## 🚨 Troubleshooting

### Common Issues

#### Build Failures

```bash
# Clean and rebuild
make clean
make build

# Check for dependency issues
make check-deps
```

#### Test Failures

```bash
# Run tests with verbose output
nx run node:test --verbose

# Run specific test file
nx run node:test --testPathPattern="FlagpoleClient"
```

#### Deployment Issues

```bash
# Check npm login status
npm whoami

# Dry run deployment
./scripts/deploy.sh node --dry-run

# Check package health
./scripts/check.sh
```

### Getting Help

1. Check the [troubleshooting docs](./docs/troubleshooting.md)
2. Run `./scripts/check.sh` for health diagnostics
3. Open an issue with the output of the health check

## 🤝 Contributing

### Development Workflow

1. Create a feature branch
2. Make changes to specific packages
3. Run affected tests: `npm run test:affected`
4. Commit changes with conventional commits
5. Open a pull request

### Commit Convention

We use conventional commits:

```
feat(node): add new caching feature
fix(react): resolve hook dependency issue
docs(vue): update API documentation
chore: update dependencies
```

### Pre-commit Hooks

```bash
# Install pre-commit hooks
npx husky install

# Run pre-commit checks manually
make pre-commit
```

## 📈 Release Process

Releases run through [`nx release`](https://nx.dev/features/manage-releases). Each
package is versioned **independently**; the current version is read from the npm
registry (falling back to the version on disk), and release tags use the
`{projectName}@{version}` pattern.

```bash
# Preview everything (version bumps, changelogs, publish plan)
npm run release:dry-run

# Version + changelog, then publish, in one interactive step
npm run release

# Or drive the phases individually
npx nx release version patch          # or minor / major / an explicit version
npx nx release changelog <version>
npx nx release publish
```

`nx release version` runs `build`, `test`, and `lint` for every package first
(`release.version.preVersionCommand`), writes the new version into each
`packages/*/package.json`, and refreshes `package-lock.json`.

`nx release publish` publishes each package from its **built** output directory
(`nx-release-publish.packageRoot` in every `project.json`) — the `dist/packages/**`
tree for the tsc-built packages, the package-local `dist/` for `vue` and `angular`.

Publishing to npm needs `NPM_TOKEN`; GitHub Release creation is disabled by
default (`release.changelog.projectChangelogs.createRelease: false`) — flip it on
once a `GITHUB_TOKEN` is available in CI.

## 🔐 Security

### Security Scanning

```bash
# Run security audit
npm audit

# Fix security issues
npm audit fix

# Check for vulnerabilities
make check-deps
```

### Secrets Management

- NPM tokens are stored in GitHub Secrets
- API keys should never be committed
- Use environment variables for sensitive data

## 📄 License

MIT © [Your Organization](https://github.com/your-username)

---

## 🎯 Best Practices Summary

### ✅ Do's

- Use affected commands for efficiency (`npm run test:affected`)
- Run health checks before deployment (`./scripts/check.sh`)
- Use dry runs before actual deployment (`--dry-run`)
- Follow conventional commits
- Test individual packages before deploying
- Use proper versioning (semantic versioning)

### ❌ Don'ts

- Don't deploy all packages unless necessary
- Don't skip tests before deployment
- Don't commit node_modules or dist folders
- Don't deploy without proper version bumps
- Don't bypass the CI/CD pipeline for releases

### 🎨 Recommended Workflow

1. **Development**: Work on individual packages
2. **Testing**: Use affected commands for efficiency
3. **Integration**: Test package interactions
4. **Deployment**: Use affected deployment for speed
5. **Monitoring**: Watch for issues post-deployment
