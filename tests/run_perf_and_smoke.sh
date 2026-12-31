#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
export PATH="/opt/homebrew/opt/openjdk@17/bin:/opt/homebrew/opt/mysql@8.0/bin:$PATH"
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"

SERVER_LOG="$ROOT_DIR/logs/runtime/backend-startup.log"
mkdir -p "$ROOT_DIR/logs/runtime" "$ROOT_DIR/reports"
rm -rf "$ROOT_DIR/reports/perf.jtl" "$ROOT_DIR/reports/perf-html"

echo ">>> Starting SmartHealthPlatform backend against MySQL 8.0 (yyj_med)..."
DB_PASSWORD="${DB_PASSWORD:-}" \
JWT_SECRET="${JWT_SECRET:-LocalPerfTestJwtSecretKey_32BytesMin}" \
PRIVACY_AES_KEY="${PRIVACY_AES_KEY:-LocalPerfTestAesKey_32BytesMin!!}" \
RX_SIGN_SECRET="${RX_SIGN_SECRET:-LocalPerfTestRxSignSecret_32Byte}" \
java -jar "$ROOT_DIR/backend/target/smart-health-backend-1.0.0.jar" > "$SERVER_LOG" 2>&1 &
APP_PID=$!
trap 'kill $APP_PID 2>/dev/null || true' EXIT

for i in $(seq 1 30); do
  if curl -sf http://127.0.0.1:8080/api/health > "$ROOT_DIR/logs/runtime/health-check.json"; then
    echo ">>> /api/health responded 200:"
    cat "$ROOT_DIR/logs/runtime/health-check.json"
    echo ""
    break
  fi
  sleep 1
done

echo ">>> Verifying MySQL yyj_med tables:"
mysql -u root yyj_med -e "SHOW TABLES;" | tee "$ROOT_DIR/logs/runtime/mysql-tables.txt"

echo ">>> Obtaining live JWT tokens for JMeter scenarios..."
SMS_JSON=$(curl -sf -X POST http://127.0.0.1:8080/api/auth/sms-code -H "Content-Type: application/json" -d '{"phone":"13800138888"}')
SMS_CODE=$(python3 -c 'import json,sys; print(json.loads(sys.argv[1])["data"]["demoCode"])' "$SMS_JSON")
PAT_JSON=$(curl -sf -X POST http://127.0.0.1:8080/api/auth/patient-login -H "Content-Type: application/json" -d "{\"phone\":\"13800138888\",\"code\":\"$SMS_CODE\"}")
PAT_TOKEN=$(python3 -c 'import json,sys; print(json.loads(sys.argv[1])["data"]["token"])' "$PAT_JSON")

PHARM_JSON=$(curl -sf -X POST http://127.0.0.1:8080/api/auth/staff-login -H "Content-Type: application/json" -d '{"username":"pharmacy1","password":"MedDemo@2026"}')
PHARM_TOKEN=$(python3 -c 'import json,sys; print(json.loads(sys.argv[1])["data"]["token"])' "$PHARM_JSON")

echo ">>> Running JMeter 5.6.3 (200 concurrent TG1 + 100 concurrent TG2)..."
jmeter -n \
  -t "$ROOT_DIR/tests/perf.jmx" \
  -Jhost=127.0.0.1 \
  -Jport=8080 \
  -JbookingThreads=200 \
  -JverifyThreads=100 \
  -JpatientToken="$PAT_TOKEN" \
  -JpharmacyToken="$PHARM_TOKEN" \
  -l "$ROOT_DIR/reports/perf.jtl" \
  -e -o "$ROOT_DIR/reports/perf-html"

echo ">>> Parsing JMeter summary statistics:"
python3 - "$ROOT_DIR/reports/perf.jtl" <<'PY'
import csv, sys, statistics
rows = list(csv.DictReader(open(sys.argv[1])))
total = len(rows)
ok = sum(1 for r in rows if r["success"] == "true")
elapsed = sorted(int(r["elapsed"]) for r in rows)
ts = [int(r["timeStamp"]) for r in rows]
dur_s = max((max(ts) - min(ts)) / 1000.0, 0.001)
p95 = elapsed[int(len(elapsed)*0.95)-1]
p99 = elapsed[int(len(elapsed)*0.99)-1]
print(f"TOTAL={total} SUCCESS={ok} ERROR_RATE={(total-ok)/total*100:.2f}% AVG_MS={statistics.mean(elapsed):.1f} P95_MS={p95} P99_MS={p99} MAX_MS={max(elapsed)} TPS={total/dur_s:.1f}")
by_label = {}
for r in rows:
    by_label.setdefault(r["label"], []).append(int(r["elapsed"]))
for lbl, vals in by_label.items():
    vals.sort()
    print(f"  [{lbl}] n={len(vals)} avg={statistics.mean(vals):.1f}ms p95={vals[int(len(vals)*0.95)-1]}ms max={max(vals)}ms")
PY
