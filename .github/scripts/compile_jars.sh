#!/usr/bin/env bash
# Puts the mods our code is written against next to the project. Only the build machine sees them, they never go into our own files.
#   compile_jars.sh <folder with the fetched mods> <folder the build reads>
set -e
mkdir -p "$2"
cp "$1"/{mca-neoforge,geckolib,tensura-neoforge,architectury,SmartBrainLib}*.jar "$2"/
rm -rf /tmp/manascore && mkdir -p /tmp/manascore
unzip -qo "$1"/manascore*.jar 'META-INF/jars/*' -d /tmp/manascore # ManasCore keeps its parts inside
cp /tmp/manascore/META-INF/jars/*.jar "$2"/
