# SAFETY.md - Safety and reliability design

Every rule below is implemented in Java code (not only described). File paths are relative to
`backend/src/main/java/com/shreemadhan/researchassistant/`.

| # | Requirement | Implementation | Tested by |
|---|---|---|---|
| 1 | Prompt-injection protection | `security/PromptInjectionGuard`: scans text for 10 rule families (ignore-instructions, role change, system prompt, reveal secrets, new instructions, command execution, tool abuse, destructive requests, unsolicited actions, script). Matches are replaced by `[removed: possible prompt injection]`, control characters and delimiter tags are stripped, and the document is wrapped in `<untrusted_document>` tags. `service/GeminiAnalyzer` uses a system instruction saying tagged content is data only, forces a JSON response schema, and also scans the model's output. Findings are stored (`injectionWarnings`) and logged as WARNING. | `PromptInjectionGuardTest`, `LocalHeuristicAnalyzerTest`, `AgentWorkflowIntegrationTest` |
| 2 | Validate external API responses | arXiv: HTTP status check, secure XML parser, root must be an Atom `feed`, arXiv error entries detected, every record validated (`ArxivPaper.isValid`), URLs and lengths checked (`integration/ArxivAtomParser`). Gemini: status check, `promptFeedback.blockReason`, candidates/parts present, JSON parsed and every field validated (`GeminiClient.extractText`, `GeminiAnalyzer.parseAndValidate`). | `ArxivAtomParserTest` |
| 3 | Prevent duplicate records | DB unique constraint on `research_papers.external_id`; check by arXiv id **and** normalised title (`PaperService.isDuplicate`); duplicates inside one batch; uploaded PDFs identified by SHA-256 of the file; API returns 409. | `RestApiIntegrationTest`, `AgentWorkflowIntegrationTest` (second run) |
| 4 | Retry with limits | `agent/ToolExecutor`: max `app.agent.max-retries` attempts, growing back-off, only for retryable errors. Gemini keeps failing -> automatic fallback to `local_analysis`. | `ToolExecutorTest`, `AgentWorkflowIntegrationTest` (HTTP 503 then success) |
| 5 | Execution timeout | Whole run: `AgentOrchestrator` watchdog (`app.agent.execution-timeout-seconds`) + deadline checked before every step and tool call. Each HTTP call: connect timeout 15 s, request timeout `app.agent.http-timeout-seconds`. | - |
| 6 | Kill switch | `agent/KillSwitch` + `AgentOrchestrator.kill()`: (a) `HttpGateway` refuses all new external calls, (b) `ToolExecutor` refuses all new tool calls, (c) **in-flight HTTP requests are cancelled** (`HttpGateway.cancelAllInFlight`), (d) retry pauses wake up within 100 ms, (e) a result that arrives after the kill is discarded, (f) manual and scheduled runs are refused (HTTP 423) until a human resets it. | `ToolExecutorTest`, `AgentWorkflowIntegrationTest.killSwitchInterruptsActiveGeminiCall` |
| 7 | Record every tool call | `ToolExecutor` logs STARTED / SUCCESS / RETRY / FAILED / BLOCKED for every attempt with duration; manual API calls (search, upload, analysis) are audited too (`AgentLogService.audit`). | `AgentWorkflowIntegrationTest` |
| 8 | Audit trail | `agent_action_logs` is insert-only (no update/delete endpoint). Rows are written with `REQUIRES_NEW` so they survive rollbacks. Every run also writes a JSON trace to `traces/`. | - |
| 9 | Prevent unauthorized destructive actions | Every DELETE endpoint requires header `X-Confirm-Action: DELETE` (`security/DestructiveActionGuard`), which the UI sends only after a confirmation dialog. The agent has no destructive tool; `ToolRegistry` refuses to start if one is registered and refuses unknown tool names. Paper storage is insert-only. | `ToolExecutorTest`, `RestApiIntegrationTest` |
| 10 | Do not expose API keys | Key only in `.env` / environment (git-ignored). Sent to Gemini in the `x-goog-api-key` header, never in the URL. `security/SecretMasker` masks it in logs, error messages, audit rows and traces. The settings API returns only `****abcd`. The key cannot be read or changed through the API. | `RestApiIntegrationTest.settingsNeverExposeTheApiKey` |
| 11 | Never execute instructions from documents | The application has no code path that executes text: no shell, no eval, no dynamic tool choice from model output. Model output is only parsed as fixed JSON text fields and stored. Tool selection is done by the planner from configuration, never by the model. | design |
| 12 | No unsolicited messages, no spending | `HttpGateway` is the only network exit and has a **host allow-list** (the configured arXiv and Gemini hosts only); redirects are not followed. Reminders are in-app only. There are no e-mail, messaging or payment integrations. | design |

## Additional hardening

- XML parser: DOCTYPE and external entities disabled (prevents XXE).
- Input validation on every request DTO (`jakarta.validation`), clean JSON errors via `GlobalExceptionHandler`.
- PDF upload: `.pdf` extension + `%PDF` magic bytes, 20 MB limit, encrypted PDFs rejected.
- Topic text sanitised before it reaches the arXiv query; model name restricted to `[a-zA-Z0-9._-]`.
- Report rendering in React builds elements (no `innerHTML`), so paper text cannot inject HTML.
- Trace download checks that the path is inside the traces folder (no path traversal).
- arXiv rate limit respected (one request per 3 s).

## Known limitations (honest notes)

- Pattern-based injection detection cannot catch every possible attack; that is why it is combined with
  delimiting, a strict output schema, output scanning, and - most importantly - the fact that model output
  can never trigger an action.
- This is a single-user local application: there is no login. Do not expose port 8080 to the internet.
- If an HTTP request is cancelled, the remote server may still finish processing it; the app simply ignores the result.
