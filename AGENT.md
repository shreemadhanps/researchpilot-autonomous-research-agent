# AGENT.md - How the autonomous research agent works

The agent is a **workflow agent with real tools**. It does not chat. Given a research topic (from a
schedule or the Start button), it plans, selects tools, executes them, verifies every result, retries
failures, records everything, and produces stored results (papers, analyses, notes, a report, a trace)
without any human input.

## 1. Components

| Class | Role |
|---|---|
| `scheduler/ResearchWorkflowScheduler` | **Trigger.** Every minute it checks topics with `scheduleEnabled` whose `nextRunAt` is due and starts a run (trigger `SCHEDULED`). |
| `agent/AgentOrchestrator` | Life-cycle: creates the `AgentExecution`, runs the workflow on its own thread (`research-agent`), enforces the timeout (watchdog thread), handles stop / kill, writes the final status + trace. One run at a time. |
| `agent/TaskPlanner` | **Task planning + tool selection.** Builds the 10-step plan and selects `gemini_analysis` (key configured and AI enabled) or `local_analysis`. The reason is logged. |
| `agent/ResearchWorkflow` | Executes the plan step by step and persists progress after every step (so the UI shows it live). |
| `agent/ToolExecutor` | Runs **every** tool call: kill/stop/timeout check -> allow-list check -> call -> **result verification** -> **retry** with growing back-off (max `app.agent.max-retries`) -> audit log of every attempt. |
| `agent/ToolRegistry` | Allow-list of tools. Refuses unknown tools and refuses to start if a destructive tool is registered. |
| `agent/KillSwitch` | Global emergency switch (see SAFETY.md). |
| `agent/AgentRunContext` | State of one run: plan, intermediate results, counters, safety flags, deadline. |
| `agent/AgentTraceWriter` | Writes `traces/execution-<id>-<time>.json`. |
| `service/AgentLogService` | Audit trail (`agent_action_logs`), each row committed in its own transaction. |

## 2. Tools

| Tool | What it does | External? |
|---|---|---|
| `arxiv_search` | Queries the arXiv API (newest first), parses + validates the Atom XML | arXiv |
| `duplicate_check` | Checks H2 for the same arXiv id or normalised title | no |
| `gemini_analysis` | Summary, objectives, methodology, findings, limitations, keywords as validated JSON | Gemini |
| `local_analysis` | Offline keyword-based extraction (fallback, clearly labelled "no AI") | no |
| `paper_storage` | Inserts paper + analysis in one transaction (insert-only) | no |
| `note_generator` | Creates a structured research note from the analysis | no |
| `report_generator` | Writes the run's Markdown report (downloadable as PDF) | no |
| `trace_writer` | Writes the JSON execution trace | file |

There is deliberately **no** delete, e-mail, messaging, shell or payment tool.

## 3. The 10-step workflow

| # | Step | Tool | Verification / behaviour |
|---|---|---|---|
| 1 | Receive research topic | internal | Topic is sanitised (letters, digits, `- + . '` only). Empty -> FAILED. |
| 2 | Search arXiv | `arxiv_search` | Response must be HTTP 200 + valid Atom feed. 429/5xx/network -> retry. |
| 3 | Retrieve and validate metadata | internal | Records without id / title / abstract are discarded with a WARNING. |
| 4 | Check for duplicates | `duplicate_check` | Duplicates (in H2 or within this batch) are SKIPPED and logged. |
| 5 | Analyse papers | `gemini_analysis` or `local_analysis` | Output must be complete JSON (all sections + keywords) or the call is retried. If Gemini still fails, the agent **switches to `local_analysis`** for the rest of the run and logs a WARNING. Prompt-injection findings are logged as WARNING. |
| 6 | Extract objectives, methodology, findings, limitations | internal | Checks every analysis is complete; incomplete -> WARNING. |
| 7 | Save papers and analyses to H2 | `paper_storage` | Saved row is **read back** from the DB to verify. A late duplicate is skipped (unique constraint). |
| 8 | Generate research notes | `note_generator` | Note must have an id. |
| 9 | Generate research report | `report_generator` | Report must have an id and non-empty content. |
| 10 | Record execution trace | `trace_writer` | Runs for **every** outcome (also failed / killed / timed out). |

Final status: `COMPLETED`, `COMPLETED_WITH_WARNINGS`, `FAILED`, `STOPPED`, `KILLED` or `TIMED_OUT`.

## 4. Retry policy

- Retryable: network errors, timeouts, HTTP 429 / 5xx, invalid or incomplete AI output, failed verification.
- Not retryable: HTTP 400 / 401 / 403 / 404 (e.g. wrong API key), blocked by a safety rule.
- Attempts: `app.agent.max-retries` (default 3). Back-off: `retry-backoff-ms x attempt` (2 s, 4 s ...).
  The back-off wait checks the kill switch every 100 ms, so a kill is never delayed by a retry pause.

## 5. Stopping

| Control | Effect |
|---|---|
| **Stop agent** (graceful) | The current tool call finishes, then the run ends with `STOPPED` before the next tool call. |
| **Kill switch** | Engages `KillSwitch`, **cancels in-flight HTTP requests**, blocks every new tool call, run ends `KILLED`. New runs (manual and scheduled) are refused until reset. |
| **Timeout** | Watchdog fires after `app.agent.execution-timeout-seconds` (600 s), cancels in-flight requests, run ends `TIMED_OUT`. |
| **App restart** | Runs left `RUNNING` are marked `FAILED` at next start-up. |

## 6. Configuration (`application.properties`)

```properties
app.agent.execution-timeout-seconds=600
app.agent.http-timeout-seconds=60
app.agent.max-retries=3
app.agent.retry-backoff-ms=2000
app.agent.max-analysis-chars=30000
app.scheduler.poll-ms=60000
```

## 7. Where to see it working

- UI: **AI Agent Monitoring** - status, plan stepper, counters, execution log, tool history, errors and
  warnings, run history, schedules, Start / Stop / **KILL SWITCH**.
- API: `GET /api/agent/status`, `GET /api/agent/executions/{id}/logs`.
- Files: `traces/*.json`.
- DB: `SELECT * FROM AGENT_ACTION_LOGS WHERE EXECUTION_ID = 1 ORDER BY ID;` in the H2 console.
- Tests: `AgentWorkflowIntegrationTest` runs the whole workflow end-to-end, including a kill during an
  active Gemini call.
