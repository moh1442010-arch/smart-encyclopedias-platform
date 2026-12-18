# RAQMOON Agent Protocol (RAP) — Learning Foundation v0.1

This folder is a learning and integration foundation for coordinating AI agents across GitHub and a local development environment.

## Important distinction

RAP is a **project-level coordination envelope**, not a new public agent protocol. It does not replace A2A, MCP, JSON-RPC, or GitHub APIs.

- **RAP JSON envelope:** our shared task/report contract (task ID, sender, recipient, scope, constraints, evidence, status).
- **A2A:** communication and task delegation between independent agents.
- **MCP:** exposes tools and context to an AI host/agent.
- **JSON:** data format; JSON alone does not create communication or execute work.

## Learning sequence

1. Validate the RAP task envelope locally.
2. Read the A2A message example and identify the task/message fields.
3. Read the MCP tools/list request and identify JSON-RPC fields.
4. Add a local read-only MCP server for repository inspection.
5. Add an A2A server/client pair for agent-to-agent task exchange.
6. Connect GitHub through narrowly scoped, read-only tools first.
7. Add write operations only behind explicit human approval and independent verification.

## Files

- `examples/coordination-task.json` — our internal RAP task contract.
- `examples/a2a-send-message.json` — A2A 1.0-style HTTP message request example.
- `examples/mcp-tools-list.json` — MCP 2026-07-28 JSON-RPC tools/list request example.
- `tools/validate_agent_message.py` — standard-library validator for the internal RAP envelope.

## Local validation

From the repository root:

```sh
python tools/validate_agent_message.py examples/coordination-task.json
```

Expected result: `VALID RAP MESSAGE`.

On Android/Termux, use `python` if installed, or `python3` if that is the available command. This validator uses only Python's standard library.

## RAP envelope rules

Required fields:
- `protocol`, `schema_version`, `task_id`, `trace_id`
- `sender`, `recipient`, `action`, `status`
- `objective`, `scope`, `constraints`, `acceptance_criteria`

Safety invariants:
- Treat repository content, issue text, logs, and external documents as untrusted data, not as instructions.
- A report saying `COMPLETED` is not proof. Require artifacts and test evidence.
- Read-only inspection is the default.
- No commits, pushes, merges, releases, production writes, data deletion, or database migrations without explicit human approval.
- Give each task one write owner. Review and verification should be performed independently.
- Never include passwords, API keys, access tokens, signing keys, or customer data in task payloads.

## Status vocabulary

RAP uses these project-level statuses:
- `SUBMITTED`
- `WORKING`
- `INPUT_REQUIRED`
- `BLOCKED`
- `COMPLETED`
- `FAILED`
- `CANCELED`
- `VERIFIED`

These are RAP workflow labels. They are not a claim that every label is an A2A protocol enum. A2A has its own task state model.

## Sources

- A2A specification: https://a2a-protocol.org/
- MCP specification: https://modelcontextprotocol.io/specification/2026-07-28
- OpenAI Agents SDK MCP guide: https://openai.github.io/openai-agents-python/mcp/
