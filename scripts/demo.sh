#!/usr/bin/env bash
# Демонстрация обязательных сценариев через curl (Linux / macOS / Git Bash).
# Сервис должен быть уже запущен. Запуск: bash scripts/demo.sh [http://localhost:8080]

set -e
BASE_URL="${1:-http://localhost:8080}"

# достаём qaRunId из ответа без jq
run_id() {
  grep -m1 -o '"qaRunId" : "[^"]*"' | cut -d'"' -f4
}

create_and_execute() {
  local scenario="$1"
  local id
  id=$(curl -s -X POST "$BASE_URL/api/runs" -H "Content-Type: application/json" \
    -d "{\"projectId\":\"P1\",\"scenarioId\":\"$scenario\",\"profileId\":\"PR1\"}" | run_id)
  echo "== $scenario: $id"
  curl -s -X POST "$BASE_URL/api/runs/$id/execute" | grep -E '"(status|errorStage|code|message)"' || true
  echo
}

for s in S1 S2 S3 S4 S5A S5B; do
  create_and_execute "$s"
done

echo "== Сводка по проекту P1"
curl -s "$BASE_URL/api/projects/P1/summary" | grep -E '"(total|success|error|pending)" :'
