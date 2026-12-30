#!/bin/bash
set -eu

cd "$(dirname "$0")"

if [[ $# == 0 ]]; then
    mvn -N -Pexamples versions:update-child-modules -DgenerateBackupPoms=false
    mvn -N -f examples/pom.xml versions:update-child-modules -DgenerateBackupPoms=false
elif [[ $# == 1 && -n "$1" ]]; then
    mvn -Pexamples versions:set -DnewVersion="$1" -DgenerateBackupPoms=false
else
    echo "Usage: $0 [version]" >&2
    exit 1
fi
