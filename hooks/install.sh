#!/bin/bash
# =============================================================
# Install AI Test Generator Git Hooks
# Run this script once in any Java project to enable auto
# test generation on every commit.
# =============================================================

echo "=== Installing AI Test Generator Hooks ==="
echo ""

# Get project root
PROJECT_ROOT=$(git rev-parse --show-toplevel 2>/dev/null)

if [ -z "$PROJECT_ROOT" ]; then
    echo "Error: Not a git repository. Run this from inside a git project."
    exit 1
fi

HOOK_DIR="$PROJECT_ROOT/.git/hooks"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

# Copy pre-commit hook
cp "$SCRIPT_DIR/pre-commit" "$HOOK_DIR/pre-commit"
chmod +x "$HOOK_DIR/pre-commit"

echo "Pre-commit hook installed at: $HOOK_DIR/pre-commit"
echo ""
echo "Setup complete!"
echo "Test generation will run automatically on every 'git commit'."
echo ""
echo "To skip: git commit --no-verify"
echo ""
