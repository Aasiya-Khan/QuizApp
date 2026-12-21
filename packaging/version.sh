#!/usr/bin/env bash
# Prints APP_VERSION=<numbers> for jpackage, which accepts only numbers like 2.0 or 2.0.1.
# The tag v2.0-beta1 gives 2.0; a branch build (no tag) gives 2.0.0.
REF="${GITHUB_REF_NAME:-}"
VER="${REF#v}"
VER="${VER%%-*}"
if [[ "$GITHUB_REF" != refs/tags/* || ! "$VER" =~ ^[0-9]+(\.[0-9]+){0,2}$ ]]; then
    VER="2.0.0"
fi
echo "APP_VERSION=$VER"
