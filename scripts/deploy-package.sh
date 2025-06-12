#!/bin/bash

# Individual Package Deployment Script
set -e

PACKAGE_NAME="$1"
VERSION_TYPE="${2:-patch}"
NPM_TAG="${3:-latest}"
DRY_RUN="${4:-false}"

if [[ -z "$PACKAGE_NAME" ]]; then
    echo "Usage: $0 <package-name> [version-type] [npm-tag] [dry-run]"
    echo "Example: $0 node patch latest false"
    exit 1
fi

echo "🚀 Deploying package: $PACKAGE_NAME"
echo "📦 Version bump: $VERSION_TYPE"
echo "🏷️  NPM tag: $NPM_TAG"
echo "🧪 Dry run: $DRY_RUN"
echo ""

# Check if package exists
if [[ ! -f "packages/server/$PACKAGE_NAME/package.json" && ! -f "packages/client/$PACKAGE_NAME/package.json" ]]; then
    echo "❌ Package $PACKAGE_NAME not found"
    exit 1
fi

# Run the deployment
if [[ "$DRY_RUN" == "true" ]]; then
    echo "🧪 Running dry run..."
    nx run $PACKAGE_NAME:publish:dry-run
else
    echo "🔨 Building package..."
    nx run $PACKAGE_NAME:build
    
    echo "🧪 Running tests..."
    nx run $PACKAGE_NAME:test
    
    echo "🔍 Linting..."
    nx run $PACKAGE_NAME:lint
    
    echo "📈 Bumping version..."
    cd packages/server/$PACKAGE_NAME || cd packages/client/$PACKAGE_NAME
    npm version $VERSION_TYPE
    cd - > /dev/null
    
    echo "📦 Publishing..."
    nx run $PACKAGE_NAME:publish
fi

echo "✅ Package $PACKAGE_NAME deployment complete!"