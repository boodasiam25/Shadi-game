#!/usr/bin/env bash
set -e
REPO_URL="$1"
if [ -z "$REPO_URL" ]; then
  echo "استخدمه كده: ./push_repo.sh https://github.com/USERNAME/shadi-game.git"
  exit 1
fi

git config --global user.name "booda"
git config --global user.email "booda@users.noreply.github.com"

[ -d .git ] || git init
git branch -M main
git add .
git commit -m "Add Shadi 2D game project" || true
git remote remove origin 2>/dev/null || true
git remote add origin "$REPO_URL"
git push -u origin main
