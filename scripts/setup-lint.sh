#!/bin/bash

# Setup ESLint for the monorepo
set -e

echo "🔧 Setting up ESLint configuration..."

# Install ESLint dependencies
echo "📦 Installing ESLint dependencies..."
npm install --save-dev \
  @nx/eslint-plugin \
  @typescript-eslint/eslint-plugin \
  @typescript-eslint/parser \
  eslint-config-prettier \
  jsonc-eslint-parser

echo "✅ ESLint setup complete!"
echo ""
echo "💡 You can now run:"
echo "  npm run lint              # Lint all packages"
echo "  nx run node:lint          # Lint Node package only"
echo "  npm run lint -- --fix     # Auto-fix linting issues"