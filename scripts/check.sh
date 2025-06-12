#!/bin/bash

# Health Check Script for Monorepo
set -e

echo "🔍 Flagpole Monorepo Health Check"
echo "=================================="

# Check Node.js version
echo "📦 Node.js version:"
node --version

# Check npm version
echo "📦 npm version:"
npm --version

# Check if nx is available
echo "📦 Nx version:"
npx nx --version

echo ""

# Check workspace structure
echo "🏗️  Workspace Structure:"
if [[ -f "nx.json" ]]; then
    echo "✅ nx.json found"
else
    echo "❌ nx.json missing"
    exit 1
fi

if [[ -f "package.json" ]]; then
    echo "✅ package.json found"
else
    echo "❌ package.json missing"
    exit 1
fi

echo ""

# Check packages
echo "📦 Available Packages:"
PACKAGES=$(find packages -name "package.json" -not -path "*/node_modules/*")
if [[ -n "$PACKAGES" ]]; then
    for package in $PACKAGES; do
        PACKAGE_NAME=$(dirname "$package" | sed 's|packages/||g' | sed 's|/|-|g')
        PACKAGE_VERSION=$(node -p "require('./$package').version")
        echo "  ✅ $PACKAGE_NAME ($PACKAGE_VERSION)"
    done
else
    echo "  ❌ No packages found"
fi

echo ""

# Check dependencies
echo "🔗 Dependency Status:"
if npm list --depth=0 > /dev/null 2>&1; then
    echo "✅ All dependencies installed correctly"
else
    echo "⚠️  Some dependency issues found. Run 'npm install' to fix."
fi

echo ""

# Check for affected packages
echo "📊 Affected Packages:"
AFFECTED=$(npx nx print-affected --select=projects 2>/dev/null || echo "[]")
if [[ "$AFFECTED" == "[]" || -z "$AFFECTED" ]]; then
    echo "  ℹ️  No affected packages (clean state)"
else
    echo "  📋 Affected: $AFFECTED"
fi

echo ""

# Check build status
echo "🔨 Build Status:"
if [[ -d "dist" ]]; then
    BUILT_PACKAGES=$(find dist -name "package.json" 2>/dev/null | wc -l)
    echo "  📦 Built packages: $BUILT_PACKAGES"
    
    if [[ $BUILT_PACKAGES -gt 0 ]]; then
        echo "  ✅ Some packages are built"
    else
        echo "  ⚠️  No packages built yet. Run 'npm run build' to build."
    fi
else
    echo "  ⚠️  No dist directory found. Run 'npm run build' to build packages."
fi

echo ""

# Check git status
echo "📝 Git Status:"
if git status > /dev/null 2>&1; then
    UNCOMMITTED=$(git status --porcelain | wc -l)
    if [[ $UNCOMMITTED -eq 0 ]]; then
        echo "  ✅ Working directory clean"
    else
        echo "  ⚠️  $UNCOMMITTED uncommitted changes"
        echo "     Run 'git status' to see details"
    fi
    
    CURRENT_BRANCH=$(git branch --show-current)
    echo "  🌿 Current branch: $CURRENT_BRANCH"
else
    echo "  ❌ Not a git repository"
fi

echo ""

# Check npm login status
echo "🔐 NPM Status:"
if npm whoami > /dev/null 2>&1; then
    NPM_USER=$(npm whoami)
    echo "  ✅ Logged in as: $NPM_USER"
else
    echo "  ⚠️  Not logged in to npm. Run 'npm login' before publishing."
fi

echo ""

# Security check
echo "🔒 Security Check:"
if npm audit --audit-level=high > /dev/null 2>&1; then
    echo "  ✅ No high-severity vulnerabilities found"
else
    echo "  ⚠️  High-severity vulnerabilities found. Run 'npm audit' for details."
fi

echo ""
echo "🎉 Health check complete!"