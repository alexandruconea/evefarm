#!/bin/sh
set -eu

app_dir=$(cd "$(dirname "$0")" && pwd)
case "$app_dir" in
    *'"'* | *'$'* | *'`'* | *'\'*)
        echo "Move the folder to a path without quotes, \$, \` or \\ and run this again." >&2
        exit 1
        ;;
esac
entries="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
mkdir -p "$entries"
cat > "$entries/evefarm.desktop.new" <<EOF
[Desktop Entry]
Type=Application
Name=Isolated Tech
Comment=EVE Online multi-character asset and net-worth tracker
Exec="$app_dir/bin/IsolatedTech"
Icon=$app_dir/lib/IsolatedTech.png
Terminal=false
Categories=Game;Utility;
StartupWMClass=com-evefarm-Main
EOF
mv -f "$entries/evefarm.desktop.new" "$entries/evefarm.desktop"
echo "Isolated Tech is now in your applications menu."
