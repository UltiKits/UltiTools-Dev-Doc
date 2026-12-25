#!/usr/bin/env bash
# Print the current framework release (versionsConfig.current without the "v")
# from .vitepress/config.mts in the working directory. CI puts it in the cache
# key of the downloaded release JAR, so it fails rather than print nothing.
set -euo pipefail

version=$(sed -nE "s/^[[:space:]]*current:[[:space:]]*['\"]v([0-9]+\.[0-9]+\.[0-9]+)['\"].*/\1/p" .vitepress/config.mts) || version=
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "framework-release-version: expected one release version at versionsConfig.current in .vitepress/config.mts" >&2
  exit 1
fi
echo "$version"
