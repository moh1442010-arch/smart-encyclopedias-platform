#!/usr/bin/env python3
"""Validate the project's internal RAP coordination envelope.

This validates our project JSON contract only. It is not an A2A or MCP
protocol implementation and does not contact any agent or external service.
"""
import json
import sys
from pathlib import Path

REQUIRED = {
    "protocol",
    "schema_version",
    "task_id",
    "trace_id",
    "sender",
    "recipient",
    "action",
    "status",
    "objective",
    "scope",
    "constraints",
    "acceptance_criteria",
}
ALLOWED_STATUS = {
    "SUBMITTED",
    "WORKING",
    "INPUT_REQUIRED",
    "BLOCKED",
    "COMPLETED",
    "FAILED",
    "CANCELED",
    "VERIFIED",
}


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: python tools/validate_agent_message.py <json-file>")
        return 2

    path = Path(sys.argv[1])
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except FileNotFoundError:
        print(f"ERROR: file not found: {path}")
        return 2
    except json.JSONDecodeError as exc:
        print(f"ERROR: invalid JSON at line {exc.lineno}, column {exc.colno}: {exc.msg}")
        return 1

    if not isinstance(data, dict):
        print("ERROR: top-level JSON value must be an object")
        return 1

    missing = sorted(REQUIRED - data.keys())
    if missing:
        print("ERROR: missing required fields: " + ", ".join(missing))
        return 1

    if data["protocol"] != "RAQMOON-AGENT-OPS":
        print("ERROR: unsupported protocol identifier")
        return 1

    if data["status"] not in ALLOWED_STATUS:
        print("ERROR: unsupported RAP status: " + str(data["status"]))
        return 1

    if not isinstance(data["scope"], list) or not data["scope"]:
        print("ERROR: scope must be a non-empty array")
        return 1

    if not isinstance(data["constraints"], dict):
        print("ERROR: constraints must be an object")
        return 1

    if not isinstance(data["acceptance_criteria"], list) or not data["acceptance_criteria"]:
        print("ERROR: acceptance_criteria must be a non-empty array")
        return 1

    print("VALID RAP MESSAGE")
    print(f"task_id={data['task_id']}")
    print(f"sender={data['sender']} -> recipient={data['recipient']}")
    print(f"action={data['action']} status={data['status']}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
