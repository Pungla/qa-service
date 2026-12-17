#!/usr/bin/env bash
set -euo pipefail

base="${1:-http://localhost:8080}/api"
command -v jq >/dev/null || { echo "Для разбора ответов нужен jq" >&2; exit 1; }

create_run() {
  local body
  body=$(jq -nc --arg scenario "$1" --argjson amount "${2:-null}" \
    '{projectId:"P1", scenarioId:$scenario, profileId:"PR1", expectedAmount:$amount}')
  curl -fsS "$base/runs" -H 'Content-Type: application/json' -d "$body" | jq -er '.qaRunId'
}

show_result() {
  jq -r '"\(.scenarioId)  \(.status)  \(.qaRunId)", (.errors[] | "  \(.stageName) [\(.code)] \(.message)")'
}

for scenario in S1 S2 S3 S4 S5A S5B; do
  id=$(create_run "$scenario")
  curl -fsS -X POST "$base/runs/$id/execute" | show_result
  if [[ $scenario == S3 ]]; then original=$id; fi
done

echo "Журнал S3"
journal=$(curl -fsS "$base/runs/$original/journal")
jq -r '.entries[] | "\(.seq). \(.stageName) [\(.resultText)] \(.actual)"' <<<"$journal"

echo "Повтор S3"
repeat=$(curl -fsS -X POST "$base/runs/$original/repeat")
show_result <<<"$repeat"
jq -e --arg id "$original" '.qaRunId != $id and .repeatedFrom == $id' <<<"$repeat" >/dev/null
after=$(curl -fsS "$base/runs/$original/journal")
[[ $journal == "$after" ]] || { echo "Изменился исходный журнал" >&2; exit 1; }
echo "Исходный журнал не изменился"

echo "Повторный execute для S3"
response=$(curl -sS -X POST -w '\n%{http_code}' "$base/runs/$original/execute")
echo "$response"
[[ $(tail -1 <<<"$response") == 409 ]]
sed '$d' <<<"$response" | jq -e '.code == "RUN_ALREADY_EXECUTED"' >/dev/null

echo "S1 с ожидаемой суммой 200"
id=$(create_run S1 200)
curl -fsS -X POST "$base/runs/$id/execute" | show_result

echo "Сводка P1"
curl -fsS "$base/projects/P1/summary" | jq '{total, success, error, pending, errorCount}'
