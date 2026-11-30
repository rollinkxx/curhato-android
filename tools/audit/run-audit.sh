#!/usr/bin/env bash
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
AUDIT_BIN="${AUDIT_BIN:-/workspace/toolchain/audit/bin}"
export PATH="$AUDIT_BIN:/home/openhands/.local/bin:$PATH"
cd "$ROOT"

echo "== gitleaks =="
gitleaks detect --source . --no-git --redact --exit-code 0 || true

echo "== semgrep =="
semgrep --config auto --severity ERROR --exclude build --exclude app/build --exclude .gradle . || true

echo "== detekt =="
if command -v java >/dev/null && [[ -f "$AUDIT_BIN/detekt.jar" ]]; then
  java -jar "$AUDIT_BIN/detekt.jar" \
    --input app/src/main/java \
    --build-upon-default-config \
    --parallel || true
fi

echo "== APK manifest/signing =="
APK="${1:-dist/curhato-0.7.0.apk}"
if [[ -f "$APK" ]]; then
  apkanalyzer manifest print "$APK" | head -120
  apksigner verify --verbose --print-certs "$APK"
fi

echo "Audit finished. Review findings above."
