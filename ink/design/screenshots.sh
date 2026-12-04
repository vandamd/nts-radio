#!/bin/sh
# Regenerates the README screenshots and header with fixed details and covers.
set -e
cd "$(dirname "$0")/.."
export_screen() {
  ink export "$1" --setup design/setup.ts --fixtures "design/$2.json" --name "$2" --out "design/exports/$2"
  cp "design/exports/$2/frame.png" "assets/$3.png"
}
export_screen / stations a
export_screen /playing live-1 b
export_screen /playing poolside c
export_screen /playing feelings d
ink header
