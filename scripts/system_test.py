#!/usr/bin/env python3
"""CG-40 system test runner: executes docs/testing/TEST_CASES.csv against the real release candidate.

From the repository root:  python3 scripts/system_test.py

It builds and tests the backend (./mvnw -B verify) and frontend (npm ci, lint, vitest, build), starts the packaged
API jar on a free loopback port in a temporary folder, runs every API-level case through POST /api/v1/analyses, reads
the JUnit and Vitest reports for cases that need a test worker or a browser DOM, and writes:

  docs/testing/system-test-results.json   machine-readable evidence (environment, commands, every case)
  docs/testing/TEST_CASES.csv             Actual result / Status / Evidence for each executed case
  docs/testing/RTM.csv                    PASSED or FAILED for rows whose planned cases all ran
  docs/testing/TEST_EXECUTION_REPORT.md   the CG-42 report

Nothing is invented: a case is PASS or FAIL only from what this run observed; anything not observed stays NOT RUN.
Only the Python standard library is used. Submitted sources are synthetic or from samples/.
"""
import argparse
import csv
import datetime
import io
import json
import os
import platform
import re
import shlex
import statistics
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# Loopback only: never send requests through an HTTP proxy from the environment.
HTTP = urllib.request.build_opener(urllib.request.ProxyHandler({}))
TESTING = ROOT / "docs" / "testing"
JAR = ROOT / "backend" / "api" / "target" / "api-0.1.0-SNAPSHOT.jar"
SAMPLES = ROOT / "samples"
MARKER = "CODEGUARD_EXECUTION_MARKER_7f3a"
SOURCE_TOKEN = "cgSecretSourceToken91"  # appears only in submitted source; must never reach the server log

# ----------------------------------------------------------------------------------------------------------- helpers


def run(cmd, cwd, log, timeout=1800, env=None):
    """Runs a command, writes its output to log, returns (exit code, seconds)."""
    start = time.time()
    with open(log, "w", encoding="utf-8", errors="replace") as out:
        try:
            code = subprocess.run(cmd, cwd=str(cwd), stdout=out, stderr=subprocess.STDOUT, timeout=timeout, env=env).returncode
        except FileNotFoundError as e:
            out.write(str(e))
            code = 127
        except subprocess.TimeoutExpired:
            out.write("TIMEOUT")
            code = 124
    return code, round(time.time() - start, 1)


def capture(cmd, cwd=ROOT):
    try:
        p = subprocess.run(cmd, cwd=str(cwd), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=60)
        return p.stdout.decode("utf-8", "replace").strip()
    except Exception as e:  # noqa: BLE001 - environment probing only
        return "unavailable (%s)" % e


def environment():
    system = platform.system()
    if system == "Darwin":
        cpu = capture(["sysctl", "-n", "machdep.cpu.brand_string"])
        ram = capture(["sysctl", "-n", "hw.memsize"])
        ram = "%.0f GiB" % (int(ram) / 2**30) if ram.isdigit() else ram
        os_name = "macOS " + platform.mac_ver()[0]
    else:
        cpu = platform.processor() or capture(["sh", "-c", "grep -m1 'model name' /proc/cpuinfo | cut -d: -f2"])
        ram = capture(["sh", "-c", "free -g | awk '/Mem:/{print $2\" GiB\"}'"])
        os_name = "%s %s" % (system, platform.release())
    wrapper = ROOT / "backend" / ".mvn" / "wrapper" / "maven-wrapper.properties"
    maven = ""
    if wrapper.exists():
        m = re.search(r"apache-maven-([\d.]+)", wrapper.read_text())
        maven = m.group(1) if m else ""
    return {
        "commit": capture(["git", "rev-parse", "HEAD"]),
        "branch": capture(["git", "rev-parse", "--abbrev-ref", "HEAD"]),
        "workingTreeClean": capture(["git", "status", "--porcelain", "--untracked-files=no"]) == "",
        "os": os_name,
        "arch": platform.machine(),
        "cpu": cpu,
        "cpuCount": os.cpu_count(),
        "ram": ram,
        "java": " | ".join(l for l in capture(["java", "-version"]).splitlines() if not l.startswith("Picked up")),
        "maven": maven,
        "node": capture(["node", "--version"]),
        "npm": capture(["npm", "--version"]),
        "python": platform.python_version(),
        "startedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
    }


class Api:
    """The packaged API jar, started in its own temporary working folder and Java temp folder."""

    def __init__(self, jar, workdir):
        self.workdir = workdir
        self.javatmp = workdir / "java-tmp"
        self.javatmp.mkdir()
        self.log = workdir / "server.log"
        start = time.time()
        command = ["java", "-Djava.io.tmpdir=" + str(self.javatmp), "-jar", str(jar)]
        if os.environ.get("CG_SYSTEM_TEST_API_CMD"):  # self-test of this script against a stand-in server only
            command = shlex.split(os.environ["CG_SYSTEM_TEST_API_CMD"])
        self.proc = subprocess.Popen(command + ["--server.port=0", "--server.address=127.0.0.1"],
                                     cwd=str(workdir), stdout=open(self.log, "w"), stderr=subprocess.STDOUT)
        deadline = start + 90
        while True:
            m = re.search(r"Tomcat started on port[^\d]*(\d+)", self.log.read_text(errors="replace"))
            if m:
                self.port = int(m.group(1))
                break
            if self.proc.poll() is not None or time.time() > deadline:
                raise SystemExit("API did not start; see " + str(self.log) + "\n" + self.log.read_text(errors="replace")[-3000:])
            time.sleep(0.1)
        self.startup_seconds = round(time.time() - start, 2)
        self.base = "http://127.0.0.1:%d/api/v1" % self.port

    def get(self, path):
        with HTTP.open(self.base + path, timeout=30) as r:
            return r.status, json.loads(r.read())

    def raw(self, body, content_type="application/json"):
        """POSTs bytes to /analyses; returns (HTTP status, parsed JSON or None, milliseconds)."""
        req = urllib.request.Request(self.base + "/analyses", data=body, method="POST", headers={"Content-Type": content_type})
        start = time.time()
        try:
            with HTTP.open(req, timeout=60) as r:
                status, data = r.status, r.read()
        except urllib.error.HTTPError as e:
            status, data = e.code, e.read()
        ms = round((time.time() - start) * 1000)
        try:
            return status, json.loads(data), ms
        except ValueError:
            return status, None, ms

    def analyze(self, file_name, source):
        return self.raw(json.dumps({"fileName": file_name, "sourceCode": source}).encode("utf-8"))

    def stop(self):
        self.proc.terminate()
        try:
            self.proc.wait(timeout=15)
        except subprocess.TimeoutExpired:
            self.proc.kill()


def findings(result, rule=None):
    """[(rule, line, confidence)] of a result, optionally for one rule."""
    out = []
    for d in (result or {}).get("defects", []):
        if rule is None or d["ruleId"] == rule:
            loc = d.get("location")
            out.append((d["ruleId"], loc["startLine"] if loc else None, d["confidence"][0]))
    return out


def rule_status(result, rule):
    for s in (result or {}).get("ruleStatuses", []):
        if s["ruleId"] == rule:
            return s["status"]
    return "MISSING"


def limitations(result):
    return [l["code"] for l in (result or {}).get("limitations", [])]


def describe(status, result, rule=None):
    if result is None:
        return "HTTP %s, no JSON body" % status
    if "code" in result and "defects" not in result:
        return "HTTP %s %s" % (status, result["code"])
    fs = findings(result, rule)
    text = ", ".join("%s@%s/%s" % f for f in fs) or "no %s finding" % (rule or "")
    extra = "; %s status %s" % (rule, rule_status(result, rule)) if rule else ""
    lim = limitations(result)
    return "HTTP %s, %s, %s%s%s" % (status, result.get("status"), text, extra, "; limitations " + ",".join(sorted(set(lim))) if lim else "")


# ----------------------------------------------------------------------------------------------------------- cases

# TC: (rule, fixture, expected [(line, confidence)] or None for a negative, required limitations)
FIXTURE_CASES = {
    "TC-001": ("SYN-01", "syntax/MissingSemicolon.java", [(3, "D")], ["SEMANTIC_ANALYSIS_SKIPPED", "AST_UNAVAILABLE"]),
    "TC-002": ("SYN-01", "valid/ValidExample.java", None, []),
    "TC-003": ("SYN-02", "syntax/UnclosedString.java", [(3, "D")], ["SEMANTIC_ANALYSIS_SKIPPED", "AST_UNAVAILABLE"]),
    "TC-004": ("SYN-02", "valid/ValidExample.java", None, []),
    "TC-005": ("SYN-03", "syntax/InvalidDeclaration.java", [(2, "D")], ["SEMANTIC_ANALYSIS_SKIPPED"]),
    "TC-006": ("SYN-03", "valid/ValidExample.java", None, []),
    "TC-007": ("VAR-01", "variables/UnusedLocal.java", [(3, "D")], []),
    "TC-008": ("VAR-01", "valid/CorrectedVariables.java", None, []),
    "TC-009": ("VAR-02", "variables/UndefinedVariable.java", [(3, "D")], ["FLOW_ANALYSIS_SKIPPED"]),
    "TC-010": ("VAR-02", "valid/CorrectedVariables.java", None, []),
    "TC-011": ("VAR-03", "variables/UninitializedVariable.java", [(7, "D")], []),
    "TC-012": ("VAR-03", "valid/CorrectedVariables.java", None, []),
    "TC-013": ("VAR-04", "variables/IncompatibleType.java", [(3, "D")], ["FLOW_ANALYSIS_SKIPPED"]),
    "TC-014": ("VAR-04", "valid/CorrectedVariables.java", None, []),
    "TC-015": ("VAR-05", "variables/UnsafeConversion.java", [(3, "P")], []),
    "TC-016": ("VAR-05", "valid/CorrectedVariables.java", None, []),
    "TC-017": ("LOG-01", "logic/IncorrectCondition.java", [(3, "P"), (6, "D"), (9, "P")], []),
    "TC-018": ("LOG-01", "valid/CorrectedLogic.java", None, []),
    "TC-019": ("LOG-02", "logic/DeadCode.java", [(3, "D"), (7, "D")], []),
    "TC-020": ("LOG-02", "valid/CorrectedLogic.java", None, []),
    "TC-021": ("LOG-03", "logic/EmptyBranch.java", [(3, "D"), (8, "D"), (14, "D")], []),
    "TC-022": ("LOG-03", "valid/CorrectedLogic.java", None, []),
    "TC-023": ("LOG-04", "logic/InfiniteLoop.java", [(4, "D"), (11, "P")], []),
    "TC-024": ("LOG-04", "valid/CorrectedLogic.java", None, []),
    "TC-025": ("LOG-05", "logic/MissingReturn.java", [(2, "D")], []),
    "TC-026": ("LOG-05", "valid/CorrectedLogic.java", None, []),
    "TC-027": ("LOG-06", "logic/WrongLoopCondition.java", [(4, "P"), (7, "P")], []),
    "TC-028": ("LOG-06", "valid/CorrectedLogic.java", None, []),
    "TC-029": ("LOG-07", "logic/DivisionByZero.java", [(5, "D"), (6, "D")], []),
    "TC-030": ("LOG-07", "valid/CorrectedLogic.java", None, []),
    "TC-031": ("QUAL-01", "maintainability/DuplicateCode.java", [(13, "D")], []),
    "TC-032": ("QUAL-01", "valid/ValidExample.java", None, []),
    "TC-033": ("QUAL-02", "maintainability/MissingDocumentation.java", [(2, "D"), (4, "D")], []),
    "TC-034": ("QUAL-02", "valid/ValidExample.java", None, []),
    "TC-035": ("QUAL-03", "maintainability/PoorNaming.java", [(1, "D"), (2, "D"), (4, "D"), (5, "D")], []),
    "TC-036": ("QUAL-03", "valid/ValidExample.java", None, []),
    "TC-037": ("QUAL-04", "maintainability/DeepNesting.java", [(7, "D")], []),
    "TC-038": ("QUAL-04", "valid/ValidExample.java", None, []),
    "TC-039": ("QUAL-05", "maintainability/LongMethod.java", [(2, "D")], []),
    "TC-040": ("QUAL-05", "valid/ValidExample.java", None, []),
    "TC-041": ("QUAL-06", "maintainability/TooManyParameters.java", [(2, "D")], []),
    "TC-042": ("QUAL-06", "valid/ValidExample.java", None, []),
}

# Cases whose evidence is an automated test in the build: (JUnit class, method) or a Vitest file name.
JUNIT_EVIDENCE = {
    "TC-031": [("PackagedApiIT", "duplicateDocumentationAndNamingCasesRunThroughTheRealApi")],
    "TC-049": [("RealWorkerRecoveryTest", "stalledWorkerIs504WhileOthersGet429AndNextAnalysisWorks"),
               ("WorkerLauncherTest", "stallIsKilledAtTenSecondDeadline"),
               ("AnalysisApiTest", "timeoutIs504ThenNextAnalysisRuns")],
    "TC-064": [("RuleRegistryTest", None), ("AnalysisEngineTest", None), ("SampleFixturesTest", None)],
}
VITEST_EVIDENCE = {
    "TC-043": ["EditorPage.test.tsx", "source-input.test.ts"],
    "TC-044": ["source-input.test.ts"],
    "TC-045": ["source-input.test.ts"],
    "TC-052": ["DashboardPage.test.tsx", "filters.test.ts"],
    "TC-053": ["DefectNavigation.test.tsx", "DefectDetails.test.tsx", "AnalysisStatusPanel.test.tsx", "markers.test.ts"],
    "TC-054": ["ReportsPage.test.tsx", "AnalysisProvider.test.tsx"],
    "TC-055": ["report.test.ts", "ReportsPage.test.tsx"],
    "TC-056": ["report.test.ts"],
}


def check_fixture(api, rule, fixture, expected, needed_limits):
    source = (SAMPLES / fixture).read_text(encoding="utf-8")
    status, result, ms = api.analyze(Path(fixture).name, source)
    actual = describe(status, result, rule)
    if status != 200 or result is None or "defects" not in result:
        return False, actual, ms
    got = [(line, conf) for _, line, conf in findings(result, rule)]
    ok = rule_status(result, rule) == "EXECUTED" and all(l in limitations(result) for l in needed_limits)
    ok = ok and (sorted(got) == sorted(expected) if expected is not None else not got)
    return ok, actual, ms


def utf8_source(total_bytes):
    """Valid Java of exactly total_bytes UTF-8 bytes, padded with 100-character comment lines holding 2-byte letters."""
    head, tail = "class Big {\n", "}\n"
    body, size = [], len((head + tail).encode())
    line = "// " + "é" * 48 + "\n"  # 3 + 96 + 1 = 100 bytes
    while size + len(line.encode()) <= total_bytes - 10:
        body.append(line)
        size += len(line.encode())
    rest = total_bytes - size - 4  # "// " + filler + "\n"
    body.append("// " + "x" * rest + "\n")
    source = head + "".join(body) + tail
    assert len(source.encode("utf-8")) == total_bytes, len(source.encode("utf-8"))
    return source


def lines_source(lines, newline):
    return "class Lines {" + newline + ("// line" + newline) * (lines - 2) + "}" + newline


def perf_source():
    """1,000 lines (as RequestValidator counts them) of documented, defect-free Java."""
    out = ["/** Synthetic 1,000-line performance sample. */", "public class Perf {"]
    i = 0
    while len(out) + 5 <= 999:
        out += ["    /** Adds %d. */" % i, "    public int add%d(int value) {" % i, "        int result = value + %d;" % i,
                "        return result;", "    }"]
        i += 1
    while len(out) < 999:
        out.append("    // padding")
    out.append("}")
    return "\n".join(out) + "\n"


def duplicate_source(tokens):
    block = ("-" if tokens % 2 == 1 else "") + "".join("%d," % i for i in range(1, tokens // 2 + 1))
    return "class DuplicateBoundary { int[] values = {\n" + block + "\n901,\n" + block + "\n902\n}; }"


def boundary_pairs():
    method = lambda n: "class MethodBoundary { int value; void run() {\n" + "value++;\n" * n + "} }"
    params = lambda n: "class ParameterBoundary { void run(" + ", ".join("int p%d" % i for i in range(n)) + ") {} }"
    nest = lambda n: "class NestingBoundary { int value; void run() { " + "if (value > 0) { " * n + "value++;" + " }" * n + " } }"
    return {
        "TC-057": ("QUAL-01", "DuplicateBoundary.java", duplicate_source(29), duplicate_source(30), "29 tokens", "30 tokens"),
        "TC-058": ("QUAL-05", "MethodBoundary.java", method(50), method(51), "50 lines", "51 lines"),
        "TC-059": ("QUAL-06", "ParameterBoundary.java", params(5), params(6), "5 parameters", "6 parameters"),
        "TC-060": ("QUAL-04", "NestingBoundary.java", nest(3), nest(4), "depth 3", "depth 4"),
    }


def api_cases(api):
    """Every case observable through the real API. Returns {id: (ok, actual, evidence)} and performance data."""
    res = {}

    def record(tc, ok, actual, evidence="POST /api/v1/analyses on the packaged jar"):
        res[tc] = (ok, actual, evidence)
        print("  %s %s  %s" % (tc, "PASS" if ok else "FAIL", actual[:150]))

    status, catalog = api.get("/rules")
    rules = catalog.get("rules", catalog) if isinstance(catalog, dict) else catalog
    print("  GET /rules: HTTP %s, %d rules" % (status, len(rules)))

    for tc, (rule, fixture, expected, limits) in FIXTURE_CASES.items():
        ok, actual, _ = check_fixture(api, rule, fixture, expected, limits)
        record(tc, ok, "%s: %s" % (fixture, actual))

    # TC-044 size boundary (server side; client side is source-input.test.ts)
    s1, r1, _ = api.analyze("Big.java", utf8_source(131072))
    s2, r2, _ = api.analyze("Big.java", utf8_source(131073))
    record("TC-044", s1 == 200 and s2 == 413 and (r2 or {}).get("code") == "SOURCE_TOO_LARGE",
           "131,072 bytes: HTTP %s; 131,073 bytes: %s" % (s1, describe(s2, r2)))

    # TC-045 line limit, LF and CRLF
    parts, ok = [], True
    for nl, name in (("\n", "LF"), ("\r\n", "CRLF")):
        a, _, _ = api.analyze("Lines.java", lines_source(5000, nl))
        b, rb, _ = api.analyze("Lines.java", lines_source(5001, nl))
        ok = ok and a == 200 and b == 413 and (rb or {}).get("code") == "SOURCE_TOO_LARGE"
        parts.append("%s 5,000 lines: HTTP %s, 5,001 lines: HTTP %s %s" % (name, a, b, (rb or {}).get("code")))
    record("TC-045", ok, "; ".join(parts))

    # TC-046 file and request validation; nothing may be written outside the API's temp folder
    bad = [
        ("non-java name", json.dumps({"fileName": "Notes.txt", "sourceCode": "class A {}"})),
        ("path traversal", json.dumps({"fileName": "../Evil.java", "sourceCode": "class Evil {}"})),
        ("absolute path", json.dumps({"fileName": "/tmp/Evil.java", "sourceCode": "class Evil {}"})),
        ("empty source", json.dumps({"fileName": "A.java", "sourceCode": "   "})),
        ("malformed JSON", '{"fileName": "A.java", "sourceCode": '),
        ("unknown field", json.dumps({"fileName": "A.java", "sourceCode": "class A {}", "path": "/etc"})),
        ("missing field", json.dumps({"fileName": "A.java"})),
        ("number as source", '{"fileName": "A.java", "sourceCode": 42}'),
    ]
    parts, ok = [], True
    for label, body in bad:
        s, r, _ = api.raw(body.encode())
        good = s == 400 and (r or {}).get("code") == "INVALID_REQUEST"
        ok = ok and good
        parts.append("%s: HTTP %s %s" % (label, s, (r or {}).get("code")))
    leaked = [str(p) for p in api.workdir.parent.glob("Evil*")] + [str(p) for p in api.workdir.rglob("Evil.java")]
    ok = ok and not leaked
    record("TC-046", ok, "; ".join(parts) + ("; files written: " + ", ".join(leaked) if leaked else "; no Evil.java written"))

    # TC-047 parser failure is a PARTIAL result, not an error
    parts, ok = [], True
    for fixture, rule in (("syntax/MissingSemicolon.java", "SYN-01"), ("syntax/UnclosedString.java", "SYN-02")):
        s, r, _ = api.analyze(Path(fixture).name, (SAMPLES / fixture).read_text(encoding="utf-8"))
        skipped = [x for x in (r or {}).get("ruleStatuses", []) if x["status"] == "SKIPPED"]
        good = (s == 200 and r.get("status") == "PARTIAL" and findings(r, rule)
                and {"SEMANTIC_ANALYSIS_SKIPPED", "AST_UNAVAILABLE"} <= set(limitations(r))
                and skipped and all(x.get("reason") for x in skipped) and rule_status(r, "VAR-01") == "SKIPPED")
        ok = ok and bool(good)
        parts.append("%s: %s; %d rules SKIPPED with reasons" % (fixture, describe(s, r, rule), len(skipped)))
    record("TC-047", ok, "; ".join(parts))

    # TC-048 a type from a missing library is a limitation, not a defect
    src = ("import org.example.Missing;\nclass UsesMissing {\n    int run() {\n        Missing m = new Missing();\n"
           "        return m.size();\n    }\n}\n")
    s, r, _ = api.analyze("UsesMissing.java", src)
    record("TC-048", s == 200 and "UNRESOLVED_CONTEXT" in limitations(r) and not findings(r, "VAR-02"),
           describe(s, r, "VAR-02"))

    # TC-050 one analysis at a time: simultaneous requests get 429 ANALYZER_BUSY, then the API recovers
    big = perf_source()
    ok, detail = False, ""
    for attempt in range(3):
        barrier, results = threading.Barrier(4), []

        def fire():
            barrier.wait()
            st, rr, _ = api.analyze("Perf.java", big)
            results.append((st, (rr or {}).get("code") or (rr or {}).get("status")))

        threads = [threading.Thread(target=fire) for _ in range(4)]
        for t in threads:
            t.start()
        for t in threads:
            t.join()
        after, _, _ = api.analyze("Perf.java", big)
        codes = sorted(results)
        ok = (any(st == 200 for st, _ in codes) and any(st == 429 and c == "ANALYZER_BUSY" for st, c in codes)
              and all(st in (200, 429) for st, _ in codes) and after == 200)
        detail = "attempt %d: 4 simultaneous requests -> %s; next request HTTP %s" % (attempt + 1, codes, after)
        if ok:
            break
    record("TC-050", ok, detail)

    # TC-051 no execution, no annotation processing, no class files, no source in logs
    src = ("import java.lang.annotation.*;\n@Retention(RetentionPolicy.RUNTIME) @interface CgMarker {}\n@CgMarker\n"
           "public class Marker {\n    static String token = \"%s\";\n    static {\n        new java.io.File(\"%s\").mkdir();\n    }\n"
           "    public static void main(String[] args) {\n        System.exit(42);\n    }\n}\n") % (SOURCE_TOKEN, MARKER)
    s, r, _ = api.analyze("Marker.java", src)
    time.sleep(0.5)
    marker = [str(p) for p in api.workdir.rglob(MARKER)] + ([str(ROOT / MARKER)] if (ROOT / MARKER).exists() else [])
    classes = [str(p) for p in api.workdir.rglob("*.class")]
    logged = SOURCE_TOKEN in api.log.read_text(errors="replace")
    record("TC-051", s == 200 and (r or {}).get("status") == "COMPLETE" and not marker and not classes and not logged,
           "%s; marker folder created: %s; .class files: %d; source text in server log: %s"
           % (describe(s, r), bool(marker), len(classes), "yes" if logged else "no"))

    # TC-057..060 maintainability thresholds through the real API
    for tc, (rule, name, below, above, lb, la) in boundary_pairs().items():
        s1, r1, _ = api.analyze(name, below)
        s2, r2, _ = api.analyze(name, above)
        ok = (s1 == 200 and s2 == 200 and not findings(r1, rule) and len(findings(r2, rule)) == 1
              and rule_status(r1, rule) == rule_status(r2, rule) == "EXECUTED")
        record(tc, ok, "%s: %d %s findings; %s: %d %s findings" % (lb, len(findings(r1, rule)), rule, la, len(findings(r2, rule)), rule))

    # TC-061 shadowing and write-only locals
    src = ("class Shadow {\n    void run() {\n        {\n            int a = 1;\n            System.out.println(a);\n        }\n"
           "        {\n            int a = 2;\n        }\n        int b;\n        b = 3;\n    }\n}\n")
    s, r, _ = api.analyze("Shadow.java", src)
    lines = sorted(l for _, l, _ in findings(r, "VAR-01"))
    record("TC-061", s == 200 and lines == [8, 10], "VAR-01 at lines %s (expected 8: inner unused 'a', 10: write-only 'b'; "
           "not 4: the used 'a')" % lines)

    # TC-062 division semantics
    s, r, _ = api.analyze("DivisionByZero.java", (SAMPLES / "logic/DivisionByZero.java").read_text(encoding="utf-8"))
    s2, r2, _ = api.analyze("Divide.java", "class Divide {\n    int run(int a, int b) {\n        return a / b;\n    }\n}\n")
    lines = sorted(l for _, l, _ in findings(r, "LOG-07"))
    record("TC-062", s == 200 and lines == [5, 6] and not findings(r2, "LOG-07"),
           "DivisionByZero.java: LOG-07 at %s, none at line 7 (double); unknown divisor a / b: %d LOG-07 findings"
           % (lines, len(findings(r2, "LOG-07"))))

    # TC-063 performance: one 1,000-line file, first request after start and five more
    times, engine = [], []
    for _ in range(6):
        s, r, ms = api.analyze("Perf.java", big)
        if s == 200:
            times.append(ms)
            engine.append(r.get("durationMs"))
    perf = {"lines": 1000, "bytes": len(big.encode()), "serverStartupSeconds": api.startup_seconds,
            "requestMs": times, "engineMs": engine,
            "firstMs": times[0] if times else None,
            "medianOfNextFiveMs": statistics.median(times[1:]) if len(times) > 1 else None,
            "maxMs": max(times) if times else None, "targetMs": 5000}
    ok = len(times) == 6 and max(times) <= 5000
    record("TC-063", ok, "1,000 lines: first %s ms, then median %s ms, max %s ms (target 5,000 ms; each request starts a "
           "worker JVM; engine time %s ms); API startup %.1f s" % (perf["firstMs"], perf["medianOfNextFiveMs"], perf["maxMs"],
                                                                  engine[1:] if engine else "-", api.startup_seconds),
           "POST /api/v1/analyses, 6 sequential requests")
    return res, perf, len(rules)


# ----------------------------------------------------------------------------------------------------------- reports


def junit_results():
    """{(class, method): 'PASS'|'FAIL'|'SKIPPED'} from the surefire and failsafe XML of this build."""
    out = {}
    for xml in list((ROOT / "backend").glob("*/target/surefire-reports/TEST-*.xml")) + \
            list((ROOT / "backend").glob("*/target/failsafe-reports/TEST-*.xml")):
        try:
            tree = ET.parse(str(xml))
        except ET.ParseError:
            continue
        for case in tree.iter("testcase"):
            cls = case.get("classname", "").split(".")[-1]
            name = re.sub(r"\(.*$|\[.*$", "", case.get("name", ""))
            state = "FAIL" if case.find("failure") is not None or case.find("error") is not None else \
                "SKIPPED" if case.find("skipped") is not None else "PASS"
            key = (cls, name)
            if out.get(key) != "FAIL":
                out[key] = state if out.get(key) in (None, "PASS") else out[key]
    return out


def junit_case(junit, wanted):
    states, names = [], []
    for cls, method in wanted:
        hits = [(k, v) for k, v in junit.items() if k[0] == cls and (method is None or k[1] == method)]
        if not hits:
            return None, "%s.%s not found in the JUnit reports" % (cls, method or "*")
        states += [v for _, v in hits]
        names.append("%s%s (%d)" % (cls, "#" + method if method else "", len(hits)))
    return all(s == "PASS" for s in states), "; ".join(names)


def vitest_results(path):
    if not path.exists():
        return {}
    data = json.loads(path.read_text())
    out = {}
    for f in data.get("testResults", []):
        out[Path(f["name"]).name] = (f.get("status") == "passed", len(f.get("assertionResults", [])))
    return out


# ----------------------------------------------------------------------------------------------------------- docs


def read_csv(path):
    raw = path.read_text(encoding="utf-8")
    return raw, ("\r\n" if "\r\n" in raw else "\n")


def update_test_cases(results, stamp):
    path = TESTING / "TEST_CASES.csv"
    raw, nl = read_csv(path)
    rows = list(csv.DictReader(io.StringIO(raw)))
    fields = list(rows[0].keys())
    for row in rows:
        r = results.get(row["Test ID"])
        if r:
            row["Actual result"] = r["actual"]
            row["Status"] = r["status"]
            row["Evidence"] = "%s; %s" % (stamp, r["evidence"])
    out = io.StringIO()
    w = csv.DictWriter(out, fieldnames=fields, lineterminator=nl)
    w.writeheader()
    w.writerows(rows)
    path.write_text(out.getvalue(), encoding="utf-8", newline="")
    return rows


def update_rtm(results, stamp):
    """Rewrites only the rows whose planned cases all ran: PASSED if all passed, FAILED if any failed."""
    path = TESTING / "RTM.csv"
    raw, nl = read_csv(path)
    lines = raw.split(nl)
    header = next(csv.reader([lines[0]]))
    i_tests, i_status, i_evidence = header.index("Planned test IDs"), header.index("Status"), header.index("Actual evidence")
    changed = []
    for n, line in enumerate(lines[1:], start=1):
        if not line.strip():
            continue
        row = next(csv.reader([line]))
        ids = [t.strip() for t in re.split(r"[;,]", row[i_tests]) if t.strip()]
        states = [results[t]["status"] for t in ids if t in results]
        if not ids or len(states) != len(ids) or any(s == "NOT RUN" for s in states):
            continue
        row[i_status] = "FAILED" if "FAIL" in states else "PASSED"
        note = "CG-40 system run %s: %s." % (stamp, ", ".join("%s %s" % (t, results[t]["status"]) for t in ids))
        row[i_evidence] = (row[i_evidence] + " " + note).strip()
        out = io.StringIO()
        csv.writer(out, lineterminator="").writerow(row)
        lines[n] = out.getvalue()
        changed.append((row[0], row[i_status]))
    path.write_text(nl.join(lines), encoding="utf-8", newline="")
    return changed


def write_report(env, commands, results, perf, rtm, rule_count, path):
    counts = {s: sum(1 for r in results.values() if r["status"] == s) for s in ("PASS", "FAIL", "NOT RUN")}
    failed = [t for t, r in sorted(results.items()) if r["status"] == "FAIL"]
    not_run = [t for t, r in sorted(results.items()) if r["status"] == "NOT RUN"]
    builds_ok = all(c["exitCode"] == 0 for c in commands)
    verdict = "READY FOR RELEASE" if builds_ok and not failed and not not_run else "NOT READY: see failures and gaps below"
    rtm_pass = sum(1 for _, s in rtm if s == "PASSED")
    rtm_fail = [i for i, s in rtm if s == "FAILED"]
    L = []
    L.append("# Test execution report (CG-40, CG-42)\n")
    L.append("Generated by `python3 scripts/system_test.py` from what this run observed. Raw evidence: "
             "[system-test-results.json](system-test-results.json). Plan: [TEST_PLAN.md](TEST_PLAN.md).\n")
    L.append("## Summary\n")
    L.append("| Item | Result |\n|---|---|")
    L.append("| Release candidate | `%s` (branch `%s`, working tree %s) |" % (env["commit"][:12], env["branch"], "clean" if env["workingTreeClean"] else "**modified**"))
    L.append("| Executed | %s |" % env["startedAt"])
    L.append("| Cases | %d planned: **%d PASS, %d FAIL, %d NOT RUN** |" % (len(results), counts["PASS"], counts["FAIL"], counts["NOT RUN"]))
    L.append("| Requirements (RTM) | %d rows PASSED, %d FAILED from this run; others keep their earlier status |" % (rtm_pass, len(rtm_fail)))
    L.append("| Rule catalog | %d rules served by `GET /api/v1/rules` |" % rule_count)
    if perf.get("maxMs") is not None:
        L.append("| Performance (NFR-001) | 1,000 lines: first request %s ms, median of next five %s ms, max %s ms; target 5,000 ms; API startup %.1f s |"
                 % (perf["firstMs"], perf["medianOfNextFiveMs"], perf["maxMs"], perf["serverStartupSeconds"]))
    L.append("| Verdict | **%s** |\n" % verdict)
    L.append("## Environment\n")
    L.append("| Item | Value |\n|---|---|")
    for k in ("os", "arch", "cpu", "cpuCount", "ram", "java", "maven", "node", "npm", "python"):
        L.append("| %s | %s |" % (k, str(env[k]).replace("|", "/")))
    L.append("\nOnly this platform was tested in this run; other operating systems are an open gap (TC-063).\n")
    L.append("## Commands and exit codes\n")
    L.append("| Command | Exit code | Seconds |\n|---|---|---|")
    for c in commands:
        L.append("| `%s` | %s | %s |" % (c["command"], c["exitCode"], c["seconds"]))
    L.append("")
    L.append("## Results by case\n")
    L.append("| Test ID | Subject | Status | Actual | Evidence |\n|---|---|---|---|---|")
    for t in sorted(results):
        r = results[t]
        L.append("| %s | %s | %s | %s | %s |" % (t, r["subject"], r["status"], r["actual"].replace("|", "/"), r["evidence"].replace("|", "/")))
    L.append("")
    L.append("## Failures and gaps\n")
    if failed:
        L.append("Failed cases (log a Jira bug for each and retest after the fix): " + ", ".join(failed) + ".\n")
    else:
        L.append("No case failed in this run.\n")
    if not_run:
        L.append("Not run: " + ", ".join(not_run) + ". Reasons are in the table above.\n")
    if rtm_fail:
        L.append("RTM rows FAILED: " + ", ".join(rtm_fail) + ".\n")
    L.append("## How each kind of case was executed\n")
    L.append("- API cases ran against the packaged jar started by the script on a free loopback port, in a new temporary folder, "
             "with the Java temp folder inside it, so files written by an analysis could be detected (TC-046, TC-051).")
    L.append("- TC-049 (worker stall and timeout) and TC-064 (rule isolation) need a test worker or stub rules, so their evidence is "
             "the real-process JUnit tests of the same `./mvnw -B verify` run.")
    L.append("- UI cases (TC-043, TC-052..056) are Vitest + React Testing Library integration tests in jsdom from the same run; "
             "they are not a manual browser session. TC-044/045 cover both the client tests and the server responses.")
    L.append("- Coverage achieved is the cases above; it is not a claim that the analyzer finds every defect. Static-analysis limits "
             "are in [RULE_CATALOG.md](../architecture/RULE_CATALOG.md).\n")
    L.append("## Release recommendation\n")
    L.append("%s. The reviewer (M1) checks this report, the CI run of this commit and the open gaps before the release decision (CG-22).\n" % verdict)
    path.write_text("\n".join(L), encoding="utf-8")
    return verdict, counts


# ----------------------------------------------------------------------------------------------------------- main


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--skip-build", action="store_true", help="reuse existing backend and frontend build outputs and reports")
    ap.add_argument("--no-docs", action="store_true", help="print results only; do not change files under docs/testing")
    args = ap.parse_args()

    env = environment()
    print("CodeGuard system test at %s on %s, %s" % (env["commit"][:12], env["os"], env["java"].split("|")[0]))
    if not env["workingTreeClean"]:
        print("WARNING: tracked files are modified; the report will say so.")
    logs = Path(tempfile.mkdtemp(prefix="codeguard-system-test-"))
    print("Logs: %s" % logs)
    commands = []
    vitest_json = logs / "vitest.json"
    mvnw = ["mvnw.cmd"] if os.name == "nt" else ["./mvnw"]
    npm = "npm.cmd" if os.name == "nt" else "npm"
    npx = "npx.cmd" if os.name == "nt" else "npx"
    steps = [] if args.skip_build else [
        ("cd backend && ./mvnw -B verify", mvnw + ["-B", "verify"], ROOT / "backend", "mvn-verify.log"),
        ("cd frontend && npm ci", [npm, "ci", "--no-audit", "--no-fund"], ROOT / "frontend", "npm-ci.log"),
        ("cd frontend && npm run lint", [npm, "run", "lint"], ROOT / "frontend", "npm-lint.log"),
        ("cd frontend && npx vitest run --reporter=json", [npx, "vitest", "run", "--reporter=default", "--reporter=json",
                                                           "--outputFile.json=" + str(vitest_json)], ROOT / "frontend", "vitest.log"),
        ("cd frontend && npm run build", [npm, "run", "build"], ROOT / "frontend", "npm-build.log"),
    ]
    for label, cmd, cwd, log in steps:
        print("Running %s ..." % label, flush=True)
        code, secs = run(cmd, cwd, logs / log)
        commands.append({"command": label, "exitCode": code, "seconds": secs, "log": str(logs / log)})
        print("  exit %s in %ss" % (code, secs))
        if label.endswith("verify") and code != 0:
            print("  backend build failed; see %s. Continuing with the reports that exist." % (logs / log))

    if not JAR.exists():
        raise SystemExit("Missing %s: run the backend build first (without --skip-build)." % JAR)

    work = logs / "api"
    work.mkdir()
    print("Starting the packaged API ...", flush=True)
    api = Api(JAR, work)
    print("  listening on 127.0.0.1:%d after %.1f s" % (api.port, api.startup_seconds))
    try:
        observed, perf, rule_count = api_cases(api)
    finally:
        api.stop()

    junit = junit_results()
    vitest = vitest_results(vitest_json)
    subjects = {}
    with open(TESTING / "TEST_CASES.csv", encoding="utf-8") as f:
        planned = list(csv.DictReader(f))
    for row in planned:
        subjects[row["Test ID"]] = row["Rule / subject"]

    results = {}
    for row in planned:
        tc = row["Test ID"]
        ok, actual, evidence = observed.get(tc, (None, "", ""))
        parts_ok = [] if ok is None else [ok]
        notes = [] if ok is None else ["%s" % evidence]
        if tc in JUNIT_EVIDENCE:
            j_ok, j_text = junit_case(junit, JUNIT_EVIDENCE[tc])
            if j_ok is not None:
                parts_ok.append(j_ok)
                notes.append("JUnit: " + j_text)
                if not actual:
                    actual = "automated real-process tests %s" % ("passed" if j_ok else "FAILED")
        if tc in VITEST_EVIDENCE and vitest:
            files = VITEST_EVIDENCE[tc]
            missing = [f for f in files if f not in vitest]
            v_ok = not missing and all(vitest[f][0] for f in files)
            parts_ok.append(v_ok)
            notes.append("Vitest: " + ", ".join("%s (%d tests)" % (f, vitest[f][1]) if f in vitest else f + " missing" for f in files))
            if not actual:
                actual = "UI integration tests %s" % ("passed" if v_ok else "FAILED")
        status = "NOT RUN" if not parts_ok else ("PASS" if all(parts_ok) else "FAIL")
        if status == "NOT RUN":
            actual = actual or "No evidence in this run (JUnit or Vitest report missing)."
        results[tc] = {"subject": subjects[tc], "status": status, "actual": actual, "evidence": "; ".join(notes)}

    stamp = "%s at %s" % (env["startedAt"][:10], env["commit"][:7])
    data = {"environment": env, "commands": commands, "performance": perf, "ruleCount": rule_count, "cases": results}
    counts = {s: sum(1 for r in results.values() if r["status"] == s) for s in ("PASS", "FAIL", "NOT RUN")}
    print("\nResult: %d PASS, %d FAIL, %d NOT RUN" % (counts["PASS"], counts["FAIL"], counts["NOT RUN"]))
    for t, r in sorted(results.items()):
        if r["status"] != "PASS":
            print("  %s %s: %s" % (t, r["status"], r["actual"][:200]))
    if args.no_docs:
        print(json.dumps(data, indent=2)[:4000])
        return 1 if counts["FAIL"] else 0

    (TESTING / "system-test-results.json").write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    update_test_cases(results, "CG-40 run " + stamp)
    rtm = update_rtm(results, stamp)
    verdict, _ = write_report(env, commands, results, perf, rtm, rule_count, TESTING / "TEST_EXECUTION_REPORT.md")
    print("RTM rows updated: %d (%d FAILED)" % (len(rtm), sum(1 for _, s in rtm if s == "FAILED")))
    print("Verdict: %s" % verdict)
    print("Wrote docs/testing/system-test-results.json, TEST_CASES.csv, RTM.csv and TEST_EXECUTION_REPORT.md")
    return 1 if counts["FAIL"] else 0


if __name__ == "__main__":
    sys.exit(main())
