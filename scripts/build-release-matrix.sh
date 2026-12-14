#!/usr/bin/env bash
set -euo pipefail

RELEASE_TAG="${1:-v0.1.0}"
RELEASE_REPOSITORY="${2:-Richasy/Rodel.MinecraftMods}"
SKIP_PRIMARY_TESTS="${SKIP_PRIMARY_TESTS:-false}"

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA25_HOME="${JAVA25_HOME:-${JAVA_HOME:-}}"
JAVA21_HOME="${JAVA21_HOME:-}"

if [[ -z "$JAVA25_HOME" ]]; then
  echo "JAVA25_HOME (or JAVA_HOME pointing to JDK 25) is required." >&2
  exit 1
fi
if [[ -z "$JAVA21_HOME" ]]; then
  echo "JAVA21_HOME (JDK 21 for Forge 1.20.1) is required." >&2
  exit 1
fi

export JAVA_HOME="$JAVA25_HOME"
GRADLE_NET=("-Dorg.gradle.internal.http.connectionTimeout=20000" "-Dorg.gradle.internal.http.socketTimeout=20000")
STAGING="$REPO_ROOT/build/release-staging"
rm -rf "$STAGING"
mkdir -p "$STAGING"

chmod +x "$REPO_ROOT/gradlew"

cd "$REPO_ROOT"
if [[ "$SKIP_PRIMARY_TESTS" == "true" ]]; then
  ./gradlew stagePrimary264 stageTerraVista263 "${GRADLE_NET[@]}" --no-daemon --console=plain
else
  ./gradlew verifyAll "${GRADLE_NET[@]}" --no-daemon --console=plain
fi

MOD_VERSION="$(grep '^mod_version=' "$REPO_ROOT/launcher-mods/gradle.properties" | cut -d= -f2 | tr -d '\r')"

build_launcher_fabric() {
  local module="$1"
  local mc="$2"
  local common_loader="${3:-fabric}"
  (
    cd "$REPO_ROOT/launcher-mods/$module"
    "$REPO_ROOT/gradlew" assemble "-Pminecraft_target=$mc" "-Pbundled_loader=$common_loader" "-Prodel_ui_compat=false" "${GRADLE_NET[@]}" --no-daemon --console=plain
  )
}

fabric_archive_path() {
  local module="$1"
  local mc="$2"
  local bdir="build/targets/$mc"
  if [[ "$mc" == "26.3" ]]; then bdir="build"; fi
  local stem="$module"
  if [[ "$module" == "world-reroll" ]]; then stem="worldreroll"; fi
  echo "$REPO_ROOT/launcher-mods/$module/$bdir/libs/$stem-$MOD_VERSION.jar"
}

stage_fabric_group() {
  local mc="$1"
  local loader="$2"
  shift 2
  mkdir -p "$STAGING/$mc/$loader"
  for mod in "$@"; do
    build_launcher_fabric "$mod" "$mc" "fabric"
    cp -f "$(fabric_archive_path "$mod" "$mc")" "$STAGING/$mc/$loader/$mod.jar"
  done
}

stage_fabric_group "26.3" "fabric" rodel-ai world-reroll bettertools
stage_fabric_group "26.3" "quilt" rodel-ai world-reroll bettertools
stage_fabric_group "26.2" "fabric" rodel-ai world-reroll bettertools
stage_fabric_group "26.1.2" "fabric" rodel-ai world-reroll bettertools
stage_fabric_group "1.21.11" "fabric" bettertools
stage_fabric_group "1.21.1" "fabric" rodel-ai world-reroll bettertools

for native_loader in forge neoforge; do
  common_loader="fabric"
  if [[ "$native_loader" == "forge" ]]; then common_loader="forge"; fi
  for mod in rodel-ai world-reroll bettertools; do
    build_launcher_fabric "$mod" "26.3" "$common_loader"
  done
  "$REPO_ROOT/gradlew" -p "$REPO_ROOT/launcher-mods/loader-build/$native_loader" assemble "-Pminecraft_target=26.3" "-Pbundled_modules=rodel-ai,world-reroll,bettertools" "${GRADLE_NET[@]}" --no-daemon --console=plain
  mkdir -p "$STAGING/26.3/$native_loader"
  for mod in rodel-ai world-reroll bettertools; do
    cp -f "$REPO_ROOT/launcher-mods/loader-build/$native_loader/build/libs/$mod-$MOD_VERSION.jar" "$STAGING/26.3/$native_loader/$mod.jar"
  done
done

# Forge 1.20.1 rodel-ai (Gradle 8.14.3 on JDK 21 + JDK 17 toolchain)
WRAPPER_DIR="$REPO_ROOT/.gradle/bundled-gradle8"
mkdir -p "$WRAPPER_DIR"
cp -f "$REPO_ROOT/gradle/wrapper/gradle-wrapper.jar" "$WRAPPER_DIR/gradle-wrapper.jar"
cp -f "$REPO_ROOT/launcher-mods/rodel-ai/forge/gradle-wrapper.properties" "$WRAPPER_DIR/gradle-wrapper.properties"
(
  export JAVA_HOME="$JAVA21_HOME"
  "$JAVA21_HOME/bin/java" -classpath "$WRAPPER_DIR/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain -p "$REPO_ROOT/launcher-mods/rodel-ai/forge" assemble "${GRADLE_NET[@]}" --no-daemon --console=plain
)
mkdir -p "$STAGING/1.20.1/forge"
cp -f "$REPO_ROOT/launcher-mods/rodel-ai/forge/build/libs/rodel-ai-$MOD_VERSION.jar" "$STAGING/1.20.1/forge/rodel-ai.jar"

cd "$REPO_ROOT"
./gradlew generateCatalog "-PreleaseTag=$RELEASE_TAG" "-PreleaseRepository=$RELEASE_REPOSITORY" "${GRADLE_NET[@]}" --no-daemon --console=plain
