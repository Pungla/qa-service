# Демонстрация всех обязательных сценариев через REST API.
# Сервис должен быть уже запущен (gradlew run).
# Запуск: powershell -ExecutionPolicy Bypass -File scripts\demo.ps1 [-BaseUrl http://localhost:8080]

param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Invoke-Api([string]$Method, [string]$Path, $Body = $null) {
    $params = @{ Method = $Method; Uri = "$BaseUrl$Path"; ContentType = "application/json; charset=utf-8" }
    if ($null -ne $Body) {
        $params.Body = [System.Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Compress))
    }
    return Invoke-RestMethod @params
}

function New-Run([string]$Scenario, $ExpectedAmount = $null) {
    $body = @{ projectId = "P1"; scenarioId = $Scenario; profileId = "PR1" }
    if ($null -ne $ExpectedAmount) { $body.expectedAmount = $ExpectedAmount }
    return Invoke-Api "POST" "/api/runs" $body
}

function Show-Result($run) {
    $line = "{0,-4} {1,-8} {2}" -f $run.scenarioId, $run.status, $run.qaRunId
    Write-Host $line -ForegroundColor ($(if ($run.status -eq "SUCCESS") { "Green" } else { "Red" }))
    foreach ($e in $run.errors) {
        Write-Host ("       [{0}] {1}: {2}" -f $e.stageName, $e.code, $e.message)
    }
}

Write-Host "== Проверка доступности сервиса"
Invoke-Api "GET" "/api/health" | Out-Null
Write-Host "OK: $BaseUrl"

Write-Host ""
Write-Host "== Обязательные сценарии S1-S5 (создание + выполнение)"
$results = @{}
foreach ($scenario in @("S1", "S2", "S3", "S4", "S5A", "S5B")) {
    $created = New-Run $scenario
    $executed = Invoke-Api "POST" "/api/runs/$($created.qaRunId)/execute"
    $results[$scenario] = $executed
    Show-Result $executed
}

Write-Host ""
Write-Host "== Журнал сценария S3 (нет события возврата)"
$journal = Invoke-Api "GET" "/api/runs/$($results['S3'].qaRunId)/journal"
foreach ($entry in $journal.entries) {
    Write-Host ("{0,2}. {1,-26} {2,-20} {3}" -f $entry.seq, $entry.stageName, $entry.resultText, $entry.actual)
}

Write-Host ""
Write-Host "== Повтор S3: новый QA_Run_ID, журнал первого запуска не меняется"
$before = $journal.total
$repeat = Invoke-Api "POST" "/api/runs/$($results['S3'].qaRunId)/repeat"
$after = (Invoke-Api "GET" "/api/runs/$($results['S3'].qaRunId)/journal").total
Write-Host "Исходный запуск: $($results['S3'].qaRunId), записей в журнале было $before, стало $after"
Show-Result $repeat

Write-Host ""
Write-Host "== Повторный execute завершённого запуска отклоняется"
try {
    Invoke-Api "POST" "/api/runs/$($results['S1'].qaRunId)/execute" | Out-Null
} catch {
    Write-Host "HTTP $([int]$_.Exception.Response.StatusCode): $($_.ErrorDetails.Message)"
}

Write-Host ""
Write-Host "== S1 с изменённой ожидаемой суммой (200 вместо 100) - QA-сервис находит расхождение"
$changed = New-Run "S1" 200
Show-Result (Invoke-Api "POST" "/api/runs/$($changed.qaRunId)/execute")

Write-Host ""
Write-Host "== Сводка по проекту P1"
$summary = Invoke-Api "GET" "/api/projects/P1/summary"
Write-Host ("Всего: {0}, успешно: {1}, ошибка: {2}, ожидает проверки: {3}, ошибок найдено: {4}" -f `
    $summary.total, $summary.success, $summary.error, $summary.pending, $summary.errorCount)
