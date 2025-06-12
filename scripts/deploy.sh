#!/bin/bash

# Flagpole Monorepo Deployment Script
set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Print colored output
print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Help function
show_help() {
    echo "Flagpole Monorepo Deployment Script"
    echo ""
    echo "Usage: $0 [OPTIONS] [PACKAGES...]"
    echo ""
    echo "Options:"
    echo "  -h, --help              Show this help message"
    echo "  -d, --dry-run           Perform a dry run (no actual publishing)"
    echo "  -a, --all               Deploy all packages"
    echo "  -f, --affected          Deploy only affected packages"
    echo "  -v, --version TYPE      Version bump type (patch|minor|major)"
    echo "  -t, --tag TAG           NPM tag (latest|beta|alpha)"
    echo "  -s, --skip-tests        Skip running tests"
    echo "  -c, --clean             Clean before building"
    echo ""
    echo "Packages:"
    echo "  node                    Deploy Node.js SDK"
    echo "  react                   Deploy React SDK"
    echo "  vue                     Deploy Vue SDK"
    echo "  angular                 Deploy Angular SDK"
    echo ""
    echo "Examples:"
    echo "  $0 node                 Deploy only Node.js SDK"
    echo "  $0 --all --dry-run      Dry run deployment of all packages"
    echo "  $0 --affected           Deploy only affected packages"
    echo "  $0 node react --tag beta Deploy Node and React with beta tag"
}

# Default values
DRY_RUN=false
DEPLOY_ALL=false
DEPLOY_AFFECTED=false
VERSION_TYPE=""
NPM_TAG="latest"
SKIP_TESTS=false
CLEAN=false
PACKAGES=()

# Parse command line arguments
while [[ $# -gt 0 ]]; do
    case $1 in
        -h|--help)
            show_help
            exit 0
            ;;
        -d|--dry-run)
            DRY_RUN=true
            shift
            ;;
        -a|--all)
            DEPLOY_ALL=true
            shift
            ;;
        -f|--affected)
            DEPLOY_AFFECTED=true
            shift
            ;;
        -v|--version)
            VERSION_TYPE="$2"
            shift 2
            ;;
        -t|--tag)
            NPM_TAG="$2"
            shift 2
            ;;
        -s|--skip-tests)
            SKIP_TESTS=true
            shift
            ;;
        -c|--clean)
            CLEAN=true
            shift
            ;;
        node|react|vue|angular)
            PACKAGES+=("$1")
            shift
            ;;
        *)
            print_error "Unknown option: $1"
            show_help
            exit 1
            ;;
    esac
done

# Validate inputs
if [[ "$DEPLOY_ALL" == true && "$DEPLOY_AFFECTED" == true ]]; then
    print_error "Cannot use --all and --affected together"
    exit 1
fi

if [[ ${#PACKAGES[@]} -gt 0 && ("$DEPLOY_ALL" == true || "$DEPLOY_AFFECTED" == true) ]]; then
    print_error "Cannot specify specific packages with --all or --affected"
    exit 1
fi

if [[ ${#PACKAGES[@]} -eq 0 && "$DEPLOY_ALL" == false && "$DEPLOY_AFFECTED" == false ]]; then
    print_error "Must specify packages or use --all or --affected"
    show_help
    exit 1
fi

# Check if we're in the right directory
if [[ ! -f "nx.json" ]]; then
    print_error "This script must be run from the root of the monorepo"
    exit 1
fi

# Check if user is logged in to npm
if ! npm whoami > /dev/null 2>&1; then
    print_error "Not logged in to npm. Please run 'npm login' first."
    exit 1
fi

print_status "Starting Flagpole monorepo deployment..."

# Clean if requested
if [[ "$CLEAN" == true ]]; then
    print_status "Cleaning previous builds..."
    npm run clean
fi

# Determine which packages to deploy
if [[ "$DEPLOY_ALL" == true ]]; then
    TARGETS="build test lint"
    if [[ "$DRY_RUN" == true ]]; then
        PUBLISH_CMD="nx run-many -t publish --configuration=dry-run"
    else
        PUBLISH_CMD="nx run-many -t publish --tag=$NPM_TAG"
    fi
elif [[ "$DEPLOY_AFFECTED" == true ]]; then
    TARGETS="build test lint"
    if [[ "$DRY_RUN" == true ]]; then
        PUBLISH_CMD="nx affected -t publish --configuration=dry-run"
    else
        PUBLISH_CMD="nx affected -t publish --tag=$NPM_TAG"
    fi
else
    # Specific packages
    PACKAGE_TARGETS=""
    for package in "${PACKAGES[@]}"; do
        PACKAGE_TARGETS="$PACKAGE_TARGETS $package:build $package:test $package:lint"
    done
    TARGETS="$PACKAGE_TARGETS"
    
    PUBLISH_TARGETS=""
    for package in "${PACKAGES[@]}"; do
        if [[ "$DRY_RUN" == true ]]; then
            PUBLISH_TARGETS="$PUBLISH_TARGETS $package:publish:dry-run"
        else
            PUBLISH_TARGETS="$PUBLISH_TARGETS $package:publish"
        fi
    done
    PUBLISH_CMD="nx run $PUBLISH_TARGETS"
fi

# Version bump if requested
if [[ -n "$VERSION_TYPE" ]]; then
    print_status "Bumping version: $VERSION_TYPE"
    if [[ "$DRY_RUN" == true ]]; then
        npm run release:dry-run -- --version=$VERSION_TYPE
    else
        npm run version:$VERSION_TYPE
    fi
fi

# Run build and tests
print_status "Building packages..."
if [[ "$DEPLOY_ALL" == true ]]; then
    npm run build
elif [[ "$DEPLOY_AFFECTED" == true ]]; then
    npm run build:affected
else
    for package in "${PACKAGES[@]}"; do
        nx run $package:build
    done
fi

if [[ "$SKIP_TESTS" == false ]]; then
    print_status "Running tests..."
    if [[ "$DEPLOY_ALL" == true ]]; then
        npm run test
    elif [[ "$DEPLOY_AFFECTED" == true ]]; then
        npm run test:affected
    else
        for package in "${PACKAGES[@]}"; do
            nx run $package:test
        done
    fi
fi

print_status "Running linting..."
if [[ "$DEPLOY_ALL" == true ]]; then
    npm run lint
elif [[ "$DEPLOY_AFFECTED" == true ]]; then
    npm run lint:affected
else
    for package in "${PACKAGES[@]}"; do
        nx run $package:lint
    done
fi

# Show what will be published
print_status "Packages ready for publishing:"
if [[ "$DEPLOY_ALL" == true ]]; then
    ls -la dist/packages/*/package.json 2>/dev/null | awk '{print $9}' | sed 's|/package.json||g' | sed 's|dist/packages/||g' || echo "No packages found"
elif [[ "$DEPLOY_AFFECTED" == true ]]; then
    print_status "Affected packages will be determined by Nx"
else
    for package in "${PACKAGES[@]}"; do
        if [[ -f "dist/packages/server/$package/package.json" || -f "dist/packages/client/$package/package.json" ]]; then
            echo "  - $package"
        else
            print_warning "Package $package not found in dist/"
        fi
    done
fi

# Confirm publication
if [[ "$DRY_RUN" == false ]]; then
    echo ""
    read -p "Do you want to continue with publishing? (y/N): " -n 1 -r
    echo ""
    if [[ ! $REPLY =~ ^[Yy]$ ]]; then
        print_warning "Publishing cancelled"
        exit 0
    fi
fi

# Publish packages
print_status "Publishing packages..."
if [[ "$DRY_RUN" == true ]]; then
    print_warning "DRY RUN - No packages will actually be published"
fi

eval $PUBLISH_CMD

if [[ "$DRY_RUN" == false ]]; then
    print_success "All packages published successfully!"
    
    # Show published packages
    print_status "Published packages:"
    if [[ "$DEPLOY_ALL" == true || "$DEPLOY_AFFECTED" == true ]]; then
        print_status "Check npm for published packages"
    else
        for package in "${PACKAGES[@]}"; do
            PACKAGE_NAME=$(node -p "require('./packages/server/$package/package.json').name" 2>/dev/null || 
                          node -p "require('./packages/client/$package/package.json').name" 2>/dev/null || 
                          echo "@flagpole/$package")
            echo "  📦 $PACKAGE_NAME"
            echo "     npm install $PACKAGE_NAME"
        done
    fi
else
    print_success "Dry run completed successfully!"
fi

print_success "Deployment script finished!"