#!/bin/sh
set -eu

if [ $# -ne 1 ]; then
    echo "usage: packaging/linux/package.sh <version>" >&2
    exit 2
fi
version=$1
cd "$(dirname "$0")/../.."

if [ ! -f target/evefarm.jar ]; then
    echo "target/evefarm.jar is missing - build it first with ./mvnw -B verify" >&2
    exit 1
fi

rm -rf packaging/linux/stage dist/IsolatedTech dist/EVEFarm
mkdir -p packaging/linux/stage dist
cp target/evefarm.jar packaging/linux/stage/
jpackage --type app-image --input packaging/linux/stage --dest dist --name IsolatedTech \
    --main-jar evefarm.jar --main-class com.evefarm.Main --icon packaging/linux/isolated-tech.png \
    --java-options --enable-native-access=ALL-UNNAMED \
    --app-version "$version" --vendor "Alex Conea" \
    --description "EVE Online multi-character asset and net-worth tracker"
rm -rf packaging/linux/stage
cp packaging/linux/README.txt dist/IsolatedTech/README.txt
cp packaging/linux/add-to-menu.sh dist/IsolatedTech/add-to-menu.sh
chmod 755 dist/IsolatedTech/add-to-menu.sh

# Copies installed when the app was called EVE Farm only update to a package with these names.
cp -a dist/IsolatedTech dist/EVEFarm
mv dist/EVEFarm/bin/IsolatedTech dist/EVEFarm/bin/EVEFarm
mv dist/EVEFarm/lib/IsolatedTech.png dist/EVEFarm/lib/EVEFarm.png
mv dist/EVEFarm/lib/app/IsolatedTech.cfg dist/EVEFarm/lib/app/EVEFarm.cfg
sed 's/IsolatedTech/EVEFarm/g' packaging/linux/README.txt > dist/EVEFarm/README.txt

for name in IsolatedTech EVEFarm; do
    archive="dist/$name-$version-linux-x64.tar.gz"
    rm -f "$archive"
    tar --format=gnu --sort=name --owner=0 --group=0 --numeric-owner --hard-dereference \
        -C dist -czf "$archive" "$name"
    echo "Packaged $archive"
done
