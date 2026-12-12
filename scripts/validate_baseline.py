#!/usr/bin/env python3
"""Validate the documentation baseline only. No application build or runtime tests."""
import csv
import json
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
backlog = json.loads((root / "docs/planning/backlog.json").read_text(encoding="utf-8"))
tasks = backlog["tasks"]
by_key = {t["jira_key"]: t for t in tasks}
assert len(tasks) == len(by_key) == 40
assert set(by_key) == {f"CG-{i}" for i in range(13, 53)}
assert sum(t["story_points"] for t in tasks) == 138
assert [sum(t["sprint"] == s for t in tasks) for s in range(3)] == [4, 27, 9]
assert [sum(t["story_points"] for t in tasks if t["sprint"] == s) for s in range(3)] == [13, 101, 24]
assert [sum(t["owner"] == f"M{i}" for t in tasks) for i in range(1, 5)] == [10, 10, 10, 10]
assert [sum(t["story_points"] for t in tasks if t["owner"] == f"M{i}") for i in range(1, 5)] == [35, 34, 35, 34]
assert sum(len(t["blocked_by"]) for t in tasks) == 70
assert sorted(t["rank"] for t in tasks) == list(range(1, 41))
for t in tasks:
    assert t["parent"] == f"CG-{t['sprint'] + 1}"
    assert t["start_date"] <= t["due_date"]
    assert len(set(t["blocked_by"])) == len(t["blocked_by"])
    assert all(d in by_key and by_key[d]["rank"] < t["rank"] for d in t["blocked_by"])
    assert all(t["jira_key"] in by_key[d]["blocks"] for d in t["blocked_by"])
    assert all(t["jira_key"] in by_key[d]["blocked_by"] for d in t["blocks"])
    assert t["owner"] != t["reviewer"]
    assert t["execution"] and t["deliverables"] and t["acceptance_and_tests"]
decisions = (root / "docs/decisions/DECISIONS.md").read_text(encoding="utf-8")
assert re.findall(r"^\| (D-\d{3}) \|", decisions, re.M) == [f"D-{i:03}" for i in range(1, 61)]
with (root / "docs/testing/RTM.csv").open(encoding="utf-8", newline="") as f:
    trace = list(csv.DictReader(f))
with (root / "docs/testing/TEST_CASES.csv").open(encoding="utf-8", newline="") as f:
    cases = list(csv.DictReader(f))
assert len(trace) == 79 and len({r["ID"] for r in trace}) == 79
assert sum(r["ID"].startswith("FR-") for r in trace) == 45
assert sum(r["ID"].startswith("NFR-") for r in trace) == 12
assert sum(r["ID"].startswith("CHK-") for r in trace) == 22
assert len(cases) == 64 and len({r["Test ID"] for r in cases}) == 64
case_ids = {r["Test ID"] for r in cases}
for r in trace:
    assert set(r["Jira task keys"].split(";")) <= set(by_key)
    assert set(r["Planned test IDs"].split(";")) <= case_ids
print("PASS: 60 decisions, 40 tasks, 70 directed acyclic links, 138 SP, 3 sprint parents, 45 FR + 12 NFR + 22 checklist rows, 64 planned test scenarios.")
print("Documentation consistency only; no Java/React implementation or application tests verified.")
