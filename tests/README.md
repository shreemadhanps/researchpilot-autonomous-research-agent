# tests/

There are two kinds of tests.

## 1. Automated JUnit tests (backend)

They live in `backend/src/test/java` (the Maven standard place) and run with:

```powershell
cd backend
mvn test
```

| Test class | What it proves |
|---|---|
| `PromptInjectionGuardTest` | Injection phrases are detected and neutralised; normal abstracts are not flagged |
| `ArxivAtomParserTest` | arXiv XML is parsed and validated; XXE attacks (DOCTYPE) are rejected |
| `LocalHeuristicAnalyzerTest` | The offline analyser extracts objectives / methods / findings / limitations |
| `ToolExecutorTest` | Retry with limits, result verification, allow-list, kill switch blocks tool calls, destructive tools refused |
| `AgentWorkflowIntegrationTest` | **Complete unattended run** (trigger -> arXiv -> duplicates -> Gemini -> H2 -> notes -> report -> trace), Gemini retry after HTTP 503, duplicates skipped on the second run, **kill switch cancels an in-flight Gemini call** within seconds, graceful stop |
| `RestApiIntegrationTest` | Real HTTP calls: notes CRUD, delete needs confirmation, validation errors, duplicate paper = 409, reminders, settings never expose the key, report PDF |

The integration tests replace arXiv and Gemini with `FakeExternalApis` (a tiny local web server
built from the JDK), so they need no internet and spend no API quota. Everything else is the real
application code with a real in-memory H2 database.

## 2. Live API smoke test (PowerShell)

`api-tests.ps1` calls the **running** backend over HTTP, including real arXiv calls and one real
agent run, then tests the kill switch.

```powershell
# terminal 1
cd backend
mvn spring-boot:run

# terminal 2 (project root)
powershell -ExecutionPolicy Bypass -File tests\api-tests.ps1
```
