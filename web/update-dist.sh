#!/bin/sh
# Rebuilds web/dist, the built web app that the Docker image serves (see Dockerfile), from the
# committed code: commit your changes first, run this, then commit web/dist.
#
# It builds in a separate worktree in a neutral folder, because the compiler writes the absolute
# path of the build folder into web.wasm and that path should not end up in the repository.
# Set WEB_DIST_BUILD_DIR to use another folder.
set -e

root=$(git rev-parse --show-toplevel)
if [ -n "$WEB_DIST_BUILD_DIR" ]; then
  dir=$WEB_DIST_BUILD_DIR
elif [ -d /c ]; then
  dir=/c/incident-web-build # Windows (Git Bash)
else
  dir=/tmp/incident-web-build
fi

if [ -d "$dir/.git" ] || [ -f "$dir/.git" ]; then
  git -C "$dir" checkout --quiet --detach "$(git -C "$root" rev-parse HEAD)"
else
  git -C "$root" worktree add --detach "$dir" HEAD
fi

(cd "$dir" && sh ./kotlin build -m web -v release)

rm -rf "$root/web/dist"
cp -r "$dir/build/tasks/_web_buildWasmJsAppWasmJsRelease" "$root/web/dist"
echo "web/dist rebuilt from $(git -C "$root" rev-parse --short HEAD)"
