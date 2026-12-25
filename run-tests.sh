#!/bin/sh
set -eu
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"${CXX:-g++}" -std=c++17 -Wall -Wextra -Werror -Icore core/policy.cpp tests/test.cpp -o "$tmp/test"
"$tmp/test"
python3 -B tests/preflight_test.py

python3 -B training/check.py
python3 -B tests/stage_test.py
python3 -B tests/rom_build_test.py
python3 -B training/intent_model.py
python3 -B training/speaker_test.py
python3 -B gateway/test_relay.py
