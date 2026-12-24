#!/bin/sh
set -eu

app_dir=$(cd "$(dirname "$0")" && pwd)
case "$app_dir" in
    *'"'* | *'$'* | *'`'* | *'\'*)
        echo "Move the folder to a path without quotes, \$, \` or \\ and run this again." >&2
        exit 1
        ;;
esac
name=IsolatedTech
if [ ! -x "$app_dir/bin/$name" ]; then
    name=EVEFarm
fi
entries="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
mkdir -p "$entries"
cat > "$entries/evefarm.desktop.new" <<EOF
[Desktop Entry]
Type=Application
Name=Isolated Tech
Comment=EVE Online multi-character asset and net-worth tracker
Exec="$app_dir/bin/$name"
Icon=$app_dir/lib/$name.png
Terminal=false
Categories=Game;Utility;
StartupWMClass=com-evefarm-Main
EOF
mv -f "$entries/evefarm.desktop.new" "$entries/evefarm.desktop"
echo "Isolated Tech is now in your applications menu."
