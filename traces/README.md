# traces/

Every agent run writes one JSON execution trace here, for example
`execution-12-20261130-101530.json`.

A trace contains:

- `execution` - the run summary: topic, trigger (MANUAL / SCHEDULED), final status, the
  10-step plan with each step's state, counters (found / skipped / analysed / saved / notes), report id
- `toolCalls` - how many tool calls were made
- `events` - every logged action in order: step starts, each tool call attempt (STARTED, SUCCESS,
  RETRY, FAILED, BLOCKED), warnings (for example neutralised prompt injections), kill-switch events

API keys are masked before the file is written.

You can also download a trace from **AI Agent Monitoring -> Run history -> download icon**, or from
`GET http://localhost:8080/api/agent/executions/{id}/trace`.

Generated `*.json` files are git-ignored. To show one in your submission, copy it to
`traces/sample/` and commit it.
