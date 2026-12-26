#!/usr/bin/env bash
# Runs all backend services from their jars, without TLS, against `docker compose up -d` infrastructure.
# Logs: backend/target/logs. Ctrl+C stops everything this script started.
set -euo pipefail
cd "$(dirname "$0")/../backend"
./mvnw -q -B package -DskipTests
mkdir -p target/logs
pids=()
trap 'kill "${pids[@]}" 2>/dev/null; wait' EXIT
for s in identity-service customer-service account-service payment-service notification-service api-gateway; do
  SPRING_PROFILES_ACTIVE=local java -Xmx256m -jar "services/$s/target/$s.jar" > "target/logs/$s.log" 2>&1 &
  pids+=($!)
done
echo "starting: http://localhost:8080 (logs in backend/target/logs)"
wait
