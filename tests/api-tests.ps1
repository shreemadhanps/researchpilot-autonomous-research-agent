# ==================================================================
#  API smoke test for the Research Assistant backend (Windows PowerShell)
#
#  1. Start the backend first:   cd backend ; mvn spring-boot:run
#  2. Then run (from the project root):
#       powershell -ExecutionPolicy Bypass -File tests\api-tests.ps1
#
#  It calls the real REST API, prints PASS / FAIL per check, and finally
#  starts ONE real agent run and waits for it to finish (needs internet for arXiv).
# ==================================================================
$ErrorActionPreference = "Stop"
$base = "http://localhost:8080/api"
$pass = 0; $fail = 0

function Check($name, [scriptblock]$test) {
    try {
        $ok = & $test
        if ($ok) { Write-Host "PASS  $name" -ForegroundColor Green; $script:pass++ }
        else     { Write-Host "FAIL  $name" -ForegroundColor Red;   $script:fail++ }
    } catch {
        Write-Host "FAIL  $name -> $($_.Exception.Message)" -ForegroundColor Red; $script:fail++
    }
}

function StatusOf([scriptblock]$call) {
    try { & $call | Out-Null; return 200 }
    catch { return [int]$_.Exception.Response.StatusCode }
}

$json = @{ "Content-Type" = "application/json" }
$confirm = @{ "X-Confirm-Action" = "DELETE" }

Check "Backend health" { (Invoke-RestMethod "$base/health").status -eq "UP" }
Check "Dashboard returns counters" { (Invoke-RestMethod "$base/dashboard").PSObject.Properties.Name -contains "totalPapers" }

# ---------- notes CRUD
$note = Invoke-RestMethod "$base/notes" -Method Post -Headers $json -Body (@{ title = "Test note"; content = "Created by api-tests.ps1"; category = "Test" } | ConvertTo-Json)
Check "Create note" { $note.id -gt 0 }
Check "Search note" { (Invoke-RestMethod "$base/notes?search=api-tests").Count -ge 1 }
$upd = Invoke-RestMethod "$base/notes/$($note.id)" -Method Put -Headers $json -Body (@{ title = "Test note v2"; content = "updated"; category = "Test" } | ConvertTo-Json)
Check "Update note" { $upd.title -eq "Test note v2" }
Check "Delete WITHOUT confirmation is refused (403)" { (StatusOf { Invoke-RestMethod "$base/notes/$($note.id)" -Method Delete }) -eq 403 }
Check "Delete WITH confirmation works" { Invoke-RestMethod "$base/notes/$($note.id)" -Method Delete -Headers $confirm; $true }
Check "Validation error returns 400" { (StatusOf { Invoke-RestMethod "$base/notes" -Method Post -Headers $json -Body '{"title":"","content":""}' }) -eq 400 }

# ---------- study planner
$due = (Get-Date).AddHours(5).ToString("yyyy-MM-ddTHH:mm:ss")
$task = Invoke-RestMethod "$base/tasks" -Method Post -Headers $json -Body (@{ title = "Exam: Machine Learning"; taskType = "EXAM"; dueDate = $due; priority = "HIGH" } | ConvertTo-Json)
Check "Create study task" { $task.id -gt 0 }
Check "Task appears in upcoming deadlines" { (Invoke-RestMethod "$base/tasks/upcoming?days=1" | Where-Object id -eq $task.id) -ne $null }
Check "Task appears in reminders" { (Invoke-RestMethod "$base/tasks/reminders" | Where-Object id -eq $task.id) -ne $null }
Check "Toggle complete" { (Invoke-RestMethod "$base/tasks/$($task.id)/toggle" -Method Patch).completed -eq $true }

# ---------- discovery (real arXiv) + duplicate prevention
$results = Invoke-RestMethod "$base/papers/search?query=retrieval%20augmented%20generation&max=3"
Check "arXiv search returns real papers" { $results.Count -ge 1 }
if ($results.Count -ge 1) {
    $p = $results[0]
    $body = @{ externalId = $p.externalId; title = $p.title; authors = $p.authors; abstractText = $p.abstractText; publishedDate = $p.publishedDate; primaryCategory = $p.primaryCategory } | ConvertTo-Json
    $first = StatusOf { Invoke-RestMethod "$base/papers" -Method Post -Headers $json -Body $body }
    Check "Save paper (or already saved)" { $first -eq 200 -or $first -eq 409 }
    Check "Saving the same paper again is rejected (409)" { (StatusOf { Invoke-RestMethod "$base/papers" -Method Post -Headers $json -Body $body }) -eq 409 }
}

# ---------- settings never leak the key
$settings = Invoke-RestMethod "$base/settings"
Check "Settings do not contain a raw API key" { -not (($settings | ConvertTo-Json) -match "AIza[0-9A-Za-z_\-]{35}") }

# ---------- reports
$rep = Invoke-RestMethod "$base/reports/generate?days=7" -Method Post
Check "Generate weekly report" { $rep.id -gt 0 }
Invoke-WebRequest "$base/reports/$($rep.id)/pdf" -OutFile "$env:TEMP\research-report-test.pdf" | Out-Null
Check "Download report as PDF" { (Get-Content "$env:TEMP\research-report-test.pdf" -TotalCount 1) -like "%PDF*" }

# ---------- autonomous agent: one complete run
$status = Invoke-RestMethod "$base/agent/status"
if ($status.killSwitchEngaged) { Invoke-RestMethod "$base/agent/kill/reset" -Method Post | Out-Null }
if (-not $status.running) {
    $run = Invoke-RestMethod "$base/agent/start" -Method Post -Headers $json -Body (@{ topic = "graph neural networks"; maxPapers = 2 } | ConvertTo-Json)
    Write-Host "Agent run #$($run.id) started - waiting (max 5 minutes)..." -ForegroundColor Cyan
    $deadline = (Get-Date).AddMinutes(5)
    do {
        Start-Sleep -Seconds 3
        $e = Invoke-RestMethod "$base/agent/executions/$($run.id)"
        Write-Host ("   step {0}/{1}: {2}" -f $e.completedSteps, $e.totalSteps, $e.currentStep)
    } while (-not $e.finishedAt -and (Get-Date) -lt $deadline)
    Check "Agent run finished successfully" { $e.status -like "COMPLETED*" }
    Check "Agent wrote an execution log" { (Invoke-RestMethod "$base/agent/executions/$($run.id)/logs").Count -gt 5 }
    Check "Agent wrote a trace file" { $e.tracePath -ne $null }
    Write-Host "   status=$($e.status) found=$($e.papersFound) saved=$($e.papersSaved) skipped=$($e.papersSkipped) notes=$($e.notesCreated) report=#$($e.reportId)"
}

# ---------- kill switch
Invoke-RestMethod "$base/agent/kill" -Method Post -Headers $json -Body '{"reason":"api-tests.ps1"}' | Out-Null
Check "Kill switch blocks new runs (423)" { (StatusOf { Invoke-RestMethod "$base/agent/start" -Method Post -Headers $json -Body '{"topic":"test"}' }) -eq 423 }
Check "Kill switch blocks external tool calls" { (StatusOf { Invoke-RestMethod "$base/papers/search?query=test" }) -ne 200 }
Invoke-RestMethod "$base/agent/kill/reset" -Method Post | Out-Null
Check "Kill switch can be reset" { -not (Invoke-RestMethod "$base/agent/status").killSwitchEngaged }

Write-Host ""
Write-Host "$pass passed, $fail failed" -ForegroundColor $(if ($fail -eq 0) { "Green" } else { "Yellow" })
