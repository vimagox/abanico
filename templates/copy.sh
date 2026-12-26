#!/bin/sh
# Copies a template as a new project gets it: its agent files under their own names (AGENTS.md, CLAUDE.md). They have other
# names here so an agent working on Abanico does not read them as its own.
#
#   templates/copy.sh library <folder>    # replaces the folder
set -eu
from="$(cd "$(dirname "$0")" && pwd)/$1"
to=$2
[ -f "$from/AGENTS.template.md" ] || { echo "No template in $from" >&2; exit 1; }
rm -rf "$to"
mkdir -p "$to"
cp -R "$from/." "$to/"
mv "$to/AGENTS.template.md" "$to/AGENTS.md"
mv "$to/CLAUDE.template.md" "$to/CLAUDE.md"
