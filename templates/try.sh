#!/bin/sh
# Builds a template as a project made from it would be, against Abanico as it is now: Abanico is published to Maven local
# (unsigned) under the version the template names, the template is copied with its agent files under their own names
# (AGENTS.md, CLAUDE.md), and the copy is built with gradle/try-local.init.gradle.kts, which adds Maven local for Abanico's
# group alone. CI runs it to catch a template that no longer matches Abanico; a person runs it to go through the workflow.
#
#   templates/try.sh                          # templates/library, copied to build/try-template/library, built on Java 8
#   TO=~/acme-ui templates/try.sh -Pjdk=25    # a copy of your choosing; what follows goes to its Gradle
#
# JAVA_HOME: Java 17 to 24, which both Gradles run on (Abanico's 8.14 and the template's 9). ABANICO_ARGS go to Abanico's
# own build (CI: -Pabanico.java=25 where only that JDK is installed; the bytecode is Java 8 either way).
set -eu
root=$(cd "$(dirname "$0")/.." && pwd)
template=${TEMPLATE:-library}
from="$root/templates/$template"
to=${TO:-$root/build/try-template/$template}
version=$(sed -n 's/^abanico = "\(.*\)"$/\1/p' "$from/gradle/libs.versions.toml")
[ -n "$version" ] || { echo "No abanico version in $from/gradle/libs.versions.toml" >&2; exit 1; }

echo "Abanico, as it is now, as $version in Maven local"
# shellcheck disable=SC2086
"$root/gradlew" -p "$root" -q publishLocal -Pversion="$version" ${ABANICO_ARGS:-}

echo "The template, as a new project gets it: $to"
rm -rf "$to"
mkdir -p "$to"
cp -R "$from/." "$to/"
mv "$to/AGENTS.template.md" "$to/AGENTS.md"
mv "$to/CLAUDE.template.md" "$to/CLAUDE.md"

echo "Its build"
cd "$to"
./gradlew build :workbench:abanicoCheck :workbench:abanicoMcp --init-script "$root/gradle/try-local.init.gradle.kts" "$@"
echo "Abanico $version stays in Maven local, for this copy; take it away before a release comes from Central:"
echo "  rm -rf ~/.m2/repository/co/vimagox/abanico/*/$version"
