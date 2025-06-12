
.PHONY: help install build test lint clean deploy

# Default target
help: ## Show this help message
	@echo "Flagpole Monorepo Commands:"
	@echo ""
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | sort | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-20s\033[0m %s\n", $$1, $$2}'

# Development
install: ## Install all dependencies
	npm ci

build: ## Build all packages
	npm run build

build-affected: ## Build only affected packages
	npm run build:affected

test: ## Run all tests
	npm run test

test-affected: ## Run tests for affected packages
	npm run test:affected

lint: ## Run linting for all packages
	npm run lint

lint-affected: ## Run linting for affected packages
	npm run lint:affected

clean: ## Clean all build artifacts
	npm run clean

# Individual packages
build-node: ## Build Node.js SDK
	nx run node:build

test-node: ## Test Node.js SDK
	nx run node:test

lint-node: ## Lint Node.js SDK
	nx run node:lint

deploy-node: ## Deploy Node.js SDK
	./scripts/deploy-package.sh node

deploy-node-dry: ## Dry run deploy Node.js SDK
	./scripts/deploy-package.sh node patch latest true

# Future packages
build-react: ## Build React SDK
	nx run react:build

test-react: ## Test React SDK
	nx run react:test

deploy-react: ## Deploy React SDK
	./scripts/deploy-package.sh react

build-vue: ## Build Vue SDK
	nx run vue:build

test-vue: ## Test Vue SDK
	nx run vue:test

deploy-vue: ## Deploy Vue SDK
	./scripts/deploy-package.sh vue

build-angular: ## Build Angular SDK
	nx run angular:build

test-angular: ## Test Angular SDK
	nx run angular:test

deploy-angular: ## Deploy Angular SDK
	./scripts/deploy-package.sh angular

# Deployment
deploy-all: ## Deploy all packages
	./scripts/deploy.sh --all

deploy-all-dry: ## Dry run deploy all packages
	./scripts/deploy.sh --all --dry-run

deploy-affected: ## Deploy only affected packages
	./scripts/deploy.sh --affected

deploy-affected-dry: ## Dry run deploy affected packages
	./scripts/deploy.sh --affected --dry-run

# Version management
version-patch: ## Bump patch version for all packages
	npm run version:patch

version-minor: ## Bump minor version for all packages
	npm run version:minor

version-major: ## Bump major version for all packages
	npm run version:major

release: ## Create a release
	npm run release

release-dry: ## Dry run release
	npm run release:dry-run

# Development tools
graph: ## Show dependency graph
	npm run graph

affected-graph: ## Show affected packages graph
	npm run affected:graph

dev: ## Start development mode for all packages
	npm run dev

# Utilities
check-deps: ## Check for dependency issues
	npm audit
	npx nx workspace-lint

fix-deps: ## Fix dependency issues
	npm audit fix

format: ## Format code
	npx prettier --write .

format-check: ## Check code formatting
	npx prettier --check .

# Setup
setup: install build ## Initial setup for new developers
	@echo "✅ Setup complete! Run 'make help' to see available commands."

# Pre-commit checks
pre-commit: lint-affected test-affected ## Run pre-commit checks
	@echo "✅ Pre-commit checks passed!"

# CI simulation
ci: clean install build test lint ## Simulate CI pipeline locally
	@echo "✅ CI simulation complete!"