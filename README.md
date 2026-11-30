# ResearchPilot - Autonomous AI-Powered Research and Study Assistant

An **autonomous AI agent** (not a chatbot) that discovers research papers on arXiv, analyses them with
Gemini, stores everything in H2, writes research notes and reports, tracks academic deadlines, and does all
of it **on a schedule without human input**, with a working **Kill Switch**, audit trail and execution traces.

| | |
|---|---|
| Frontend | React 18, Vite, Bootstrap 5, Bootstrap Icons, React Router, Chart.js, Axios |
| Backend | Java 17, Spring Boot 3.5 (Web, Data JPA, Validation, Scheduling), Maven |
| Database | H2 (file mode) + Hibernate, H2 console |
| AI / tools | Gemini API (generateContent), arXiv API, Apache PDFBox, OpenPDF, Java HttpClient |

---

## 1. Architecture

```mermaid
flowchart LR
  subgraph Browser
    UI[React dashboard<br/>9 pages, Axios services]
  end
  subgraph Spring Boot :8080
    C[REST controllers<br/>/api/...] --> S[Services]
    SCH[Schedulers<br/>topics, weekly report, reminders] --> O
    C --> O[AgentOrchestrator<br/>start / stop / kill / timeout]
    O --> W[ResearchWorkflow<br/>10 steps]
    W --> X[ToolExecutor<br/>kill check, allow-list,<br/>retry, verification, audit]
    X --> T[Tools: arxiv_search, duplicate_check,<br/>gemini_analysis, local_analysis,<br/>paper_storage, note_generator, report_generator]
    T --> G[HttpGateway<br/>host allow-list, cancel in-flight]
    S --> R[(H2 via JPA)]
    T --> R
    X --> L[AgentLogService<br/>audit trail]
    O --> TR[traces/*.json]
  end
  UI -- JSON --> C
  G --> A[arXiv API]
  G --> GM[Gemini API]
```

**How a request flows:** React page -> `services/*.js` (Axios) -> Spring controller -> service -> repository -> H2.
**How the agent flows:** scheduler or Start button -> `AgentOrchestrator` -> `ResearchWorkflow` -> each tool call
through `ToolExecutor` -> results stored in H2 -> report + trace. See **AGENT.md** for details and **SAFETY.md**
for the safety design.

## 2. Database schema (10 entities)

```mermaid
erDiagram
  USER ||--|| USER_SETTINGS : has
  USER ||--o{ RESEARCH_TOPIC : owns
  RESEARCH_TOPIC ||--o{ RESEARCH_PAPER : "found papers"
  RESEARCH_PAPER ||--o| PAPER_ANALYSIS : "analysed by"
  RESEARCH_PAPER ||--o{ RESEARCH_NOTE : "notes about"
  RESEARCH_TOPIC ||--o{ AGENT_EXECUTION : "runs"
  AGENT_EXECUTION ||--o{ AGENT_ACTION_LOG : "audit trail"
  AGENT_EXECUTION ||--o{ RESEARCH_REPORT : produces
  RESEARCH_TOPIC ||--o{ RESEARCH_REPORT : about
  STUDY_TASK {
    string title
    enum taskType
    datetime dueDate
    enum priority
    bool completed
  }
  RESEARCH_PAPER {
    string externalId UK "arXiv id - no duplicates"
    string title
    string authors
    clob abstractText
    enum source "ARXIV or UPLOAD"
  }
  PAPER_ANALYSIS {
    clob summary
    clob objectives
    clob methodology
    clob findings
    clob limitations
    string keywords
    string analysedBy
    int injectionWarnings
  }
  AGENT_EXECUTION {
    enum status
    enum triggerType
    string plan
    int completedSteps
    string tracePath
  }
```

Tables are created automatically by Hibernate (`spring.jpa.hibernate.ddl-auto=update`). Data is kept
between restarts in `backend\data\researchdb.mv.db`.

## 3. Development phases

| Phase | What was built | Where |
|---|---|---|
| 1. Foundation | Maven project, H2 config, entities, repositories | `backend/pom.xml`, `entity/`, `repository/` |
| 2. Integrations | Secure HTTP gateway, arXiv client + XML parser, Gemini client, PDF text extraction | `integration/` |
| 3. Core services + REST | Papers, analysis, notes, tasks, topics, reports (PDF), settings, dashboard | `service/`, `controller/`, `dto/` |
| 4. Autonomous agent | Planner, tool registry, tool executor, 10-step workflow, orchestrator, traces | `agent/` |
| 5. Safety | Prompt-injection guard, secret masking, delete confirmation, kill switch, timeouts | `security/`, `agent/KillSwitch` |
| 6. Automation | Scheduled research runs, weekly reports, deadline reminders | `scheduler/` |
| 7. Frontend | 9-page React dashboard wired to the API | `frontend/src` |
| 8. Tests + docs | Unit + end-to-end tests, PowerShell API test, docs | `backend/src/test`, `tests/` |

## 4. Folder structure

```
research-assistant/
|-- backend/
|   |-- pom.xml
|   |-- src/main/java/com/shreemadhan/researchassistant/
|   |   |-- ResearchAssistantApplication.java
|   |   |-- agent/         AgentOrchestrator, ResearchWorkflow, ToolExecutor, TaskPlanner,
|   |   |                  ToolRegistry, KillSwitch, AgentTraceWriter, tools/
|   |   |-- config/        CorsConfig, DataInitializer
|   |   |-- controller/    9 REST controllers
|   |   |-- dto/           Dtos (all request/response records)
|   |   |-- entity/        10 entities + enums
|   |   |-- exception/     GlobalExceptionHandler, ApiException ...
|   |   |-- integration/   HttpGateway, ArxivClient, ArxivAtomParser, GeminiClient, PdfTextExtractor
|   |   |-- repository/    10 Spring Data repositories
|   |   |-- scheduler/     ResearchWorkflowScheduler, WeeklyReportScheduler, ReminderScheduler
|   |   |-- security/      PromptInjectionGuard, SecretMasker, DestructiveActionGuard
|   |   `-- service/       business logic
|   |-- src/main/resources/application.properties
|   `-- src/test/java/...  JUnit tests
|-- frontend/
|   |-- package.json, vite.config.js, index.html
|   `-- src/
|       |-- App.jsx, main.jsx
|       |-- components/    Layout, Common, AnalysisView, MarkdownLite, ToastProvider
|       |-- pages/         Dashboard, ResearchDiscovery, PaperAnalysis, ResearchLibrary, SmartNotes,
|       |                  StudyPlanner, AgentMonitoring, Reports, Settings
|       |-- services/      api.js + one service file per module
|       |-- hooks/, utils/, assets/, styles/
|-- tests/        api-tests.ps1 (live API test) + README
|-- traces/       JSON execution traces written by the agent
|-- README.md, AGENT.md, SAFETY.md, .env.example, LICENSE, .gitignore
```

---

## 5. Step-by-step setup on Windows (beginner guide)

Open **PowerShell** (Start menu -> type "PowerShell"). Run each block, one at a time.

### 5.1 Install the tools (once)

```powershell
winget install -e --id EclipseAdoptium.Temurin.17.JDK
winget install -e --id OpenJS.NodeJS.LTS
```

Maven (the Java build tool) is a zip file. These commands download it to `C:\tools` and add it to your PATH:

```powershell
New-Item -ItemType Directory -Force C:\tools | Out-Null
Invoke-WebRequest https://archive.apache.org/dist/maven/maven-3/3.9.11/binaries/apache-maven-3.9.11-bin.zip -OutFile $env:TEMP\maven.zip
Expand-Archive $env:TEMP\maven.zip -DestinationPath C:\tools -Force
$userPath = [Environment]::GetEnvironmentVariable("Path", "User")
[Environment]::SetEnvironmentVariable("Path", "$userPath;C:\tools\apache-maven-3.9.11\bin", "User")
```

**Close PowerShell and open a new one**, then check everything:

```powershell
java -version     # must say 17 (or newer)
mvn -v            # Apache Maven 3.9.x
node -v           # v20 or newer
npm -v
```

> Alternative for Maven: install **IntelliJ IDEA Community** - it contains Maven and can run the backend with the green Run button.

### 5.2 Get the project

Unzip `research-assistant.zip`, for example to `C:\projects\research-assistant`, then:

```powershell
cd C:\projects\research-assistant
```

### 5.3 Add your Gemini API key (optional but recommended)

1. Create a free key at https://aistudio.google.com/app/apikey
2. Copy the example file and edit it:

```powershell
copy .env.example backend\.env
notepad backend\.env
```

3. Put your key after `GEMINI_API_KEY=` and save. Never commit this file (it is in `.gitignore`).

Without a key the app still works: the agent automatically selects the offline `local_analysis` tool.

### 5.4 Run the backend (terminal 1)

```powershell
cd C:\projects\research-assistant\backend
mvn spring-boot:run
```

The first run downloads the libraries (a few minutes). Wait for:
`Research Assistant backend is ready on http://localhost:8080`.

Check it: open http://localhost:8080/api/health in the browser -> `{"status":"UP",...}`.

### 5.5 Run the frontend (terminal 2)

Open a **second** PowerShell window:

```powershell
cd C:\projects\research-assistant\frontend
npm install
npm run dev
```

Open **http://localhost:5173**.

### 5.6 Look inside the database (H2 console)

Open http://localhost:8080/h2-console and use:

- JDBC URL: `jdbc:h2:file:./data/researchdb`
- User: `sa`, password: empty

Try `SELECT * FROM RESEARCH_PAPERS;` or `SELECT * FROM AGENT_ACTION_LOGS ORDER BY ID DESC;`

---

## 6. Test everything

### Automated tests (no internet or API key needed)

```powershell
cd backend
mvn test
```

This runs unit tests **and an end-to-end test of the full unattended agent workflow**, including retries,
duplicate detection, prompt-injection detection and the kill switch cancelling an active Gemini call.
See `tests/README.md` for the list.

### Live API test (real arXiv, real agent run)

With the backend running:

```powershell
cd C:\projects\research-assistant
powershell -ExecutionPolicy Bypass -File tests\api-tests.ps1
```

### Manual demo: one complete unattended workflow (trigger -> result)

1. Open **AI Agent Monitoring -> Topics & schedules -> Add topic**.
2. Topic `graph neural networks`, run every `24` hours, max papers `3`, **Run automatically** on -> Save.
3. Do nothing. Within about one minute the scheduler starts the run (trigger: **SCHEDULED**).
4. Watch the plan stepper move through all 10 steps and the execution log fill up.
5. Result: new papers in **Research Library** (with analyses), new notes in **Smart Notes**, an
   **Agent Report** in **Research Reports** (download it as PDF), and a JSON trace in `traces\`.
6. Run the same topic again with **Start agent**: every paper is skipped as a duplicate.
7. Start another run and press **KILL SWITCH** during step 5: the run ends with status **KILLED** immediately,
   and nothing can start until you press **Reset kill switch**.

---

## 7. REST API overview

| Module | Endpoints |
|---|---|
| Discovery | `GET /api/papers/search?query=&max=&sortBy=` |
| Library | `GET /api/papers`, `GET /api/papers/{id}`, `POST /api/papers`, `PUT /api/papers/{id}/category`, `DELETE /api/papers/{id}`*, `GET /api/papers/categories` |
| AI analysis | `POST /api/analysis/upload` (multipart PDF), `GET /api/analysis`, `POST /api/papers/{id}/analyse` |
| Notes | `GET/POST /api/notes`, `GET/PUT/DELETE* /api/notes/{id}`, `GET /api/notes/categories` |
| Study planner | `GET/POST /api/tasks`, `PUT/DELETE* /api/tasks/{id}`, `PATCH /api/tasks/{id}/toggle`, `GET /api/tasks/upcoming?days=`, `GET /api/tasks/reminders` |
| Topics / schedules | `GET/POST /api/topics`, `PUT/DELETE* /api/topics/{id}` |
| Agent | `POST /api/agent/start`, `POST /api/agent/stop`, `POST /api/agent/kill`, `POST /api/agent/kill/reset`, `GET /api/agent/status` |
| Monitoring | `GET /api/agent/executions`, `GET /api/agent/executions/{id}/logs`, `GET /api/agent/executions/{id}/trace`, `GET /api/agent/logs/recent`, `GET /api/agent/logs/problems`, `GET /api/agent/tools` |
| Reports | `GET /api/reports`, `GET /api/reports/{id}`, `POST /api/reports/generate?days=`, `GET /api/reports/{id}/pdf`, `DELETE* /api/reports/{id}` |
| Settings | `GET/PUT /api/settings` |
| Dashboard | `GET /api/dashboard`, `GET /api/health` |

\* DELETE requires the header `X-Confirm-Action: DELETE` (the React app sends it after you confirm).

## 8. Troubleshooting

| Problem | Fix |
|---|---|
| `mvn` or `node` is not recognized | Close and reopen PowerShell after installing. Check the PATH step in 5.1. |
| `JAVA_HOME is not defined correctly` | `setx JAVA_HOME "C:\Program Files\Eclipse Adoptium\jdk-17..."` (use your real folder), reopen PowerShell. |
| `Port 8080 was already in use` | Another program uses it. Stop it, or add `server.port=8081` to `application.properties` and set `VITE_API_BASE_URL=http://localhost:8081/api` in `frontend\.env`. |
| Frontend shows "Cannot reach the backend" | The backend is not running, or is still starting. |
| `Database may be already in use` | The backend is already running in another window. Close it. |
| Gemini HTTP 400/404 "model not found" | Your key cannot use that model. Set another model in Settings -> AI configuration, e.g. a model listed in Google AI Studio. |
| Gemini HTTP 429 | Free-tier rate limit. The agent retries, then switches to `local_analysis` for the rest of the run. |
| PowerShell blocks `api-tests.ps1` | Use the exact command with `-ExecutionPolicy Bypass` shown above. |
| arXiv returns HTTP 429/503 | arXiv is busy; the agent retries with back-off. Wait a minute and try again. |

## 9. License

MIT - see `LICENSE`.
