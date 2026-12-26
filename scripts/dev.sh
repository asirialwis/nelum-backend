#!/usr/bin/env bash
# Runs all backend services from their jars, without TLS, against `docker compose up -d` infrastructure.
# Usage: scripts/dev.sh                      all services
#        scripts/dev.sh account-service ...  only these, for example while another one runs in the IDE
# Logs: target/logs. Ctrl+C stops everything this script started.
set -euo pipefail
cd "$(dirname "$0")/.."
./mvnw -q -B package -DskipTests
mkdir -p target/logs
services=("$@")
if (( $# == 0 )); then
  services=(identity-service customer-service account-service payment-service notification-service api-gateway)
fi
pids=()
trap 'kill "${pids[@]}" 2>/dev/null; wait' EXIT
for s in "${services[@]}"; do
  SPRING_PROFILES_ACTIVE=local java -Xmx256m -jar "services/$s/target/$s.jar" > "target/logs/$s.log" 2>&1 &
  pids+=($!)
done
echo "starting ${services[*]} (gateway: http://localhost:8080, logs: target/logs)"
wait
