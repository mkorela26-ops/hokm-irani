#!/usr/bin/env python3
"""Guarded scheduled coding agent. It can propose changes, never merge them."""
import json, os, pathlib, subprocess, sys, urllib.request, urllib.error

ROOT = pathlib.Path.cwd()
API_KEY = os.environ["GROQ_API_KEY"]
MODEL = os.environ.get("GROQ_MODEL", "openai/gpt-oss-120b")
GITHUB_REPOSITORY = os.environ["GITHUB_REPOSITORY"]
BRANCH = "bot/maintenance-" + os.environ.get("GITHUB_RUN_ID", "manual") + "-attempt-" + os.environ.get("GITHUB_RUN_ATTEMPT", "1")

ALLOWED = ("app/src/main/java/ir/hokm/irani/", "README.md")
MAX_FILE = 14000
MAX_CONTEXT = 16000

def run(*args, check=True):
    result = subprocess.run(args, cwd=ROOT, check=False, text=True, capture_output=True)
    if check and result.returncode != 0:
        print("COMMAND FAILED:", " ".join(args), file=sys.stderr)
        if result.stdout.strip():
            print("\n--- stdout ---\n" + result.stdout[-12000:], file=sys.stderr)
        if result.stderr.strip():
            print("\n--- stderr ---\n" + result.stderr[-12000:], file=sys.stderr)
        raise subprocess.CalledProcessError(
            result.returncode, args, output=result.stdout, stderr=result.stderr
        )
    return result

tracked = run("git", "ls-files").stdout.splitlines()
files = {}
# Keep autonomous edits away from rule engines, card models, networking and game-state logic.
SENSITIVE_FILES = {
    "BackendApi.kt", "TrickRules.kt", "Card.kt", "CardModel.kt",
    "GameEngine.kt", "GameState.kt", "GameRules.kt", "DealRules.kt",
}
for name in tracked:
    if name.startswith(ALLOWED) and pathlib.Path(name).name not in SENSITIVE_FILES and pathlib.Path(name).is_file():
        try:
            content = pathlib.Path(name).read_text(encoding="utf-8")
        except (UnicodeDecodeError, OSError):
            continue
        if len(content) <= MAX_FILE:
            files[name] = content
context_items = {}
remaining = MAX_CONTEXT
for name, source in sorted(files.items()):
    if remaining <= 0:
        break
    excerpt = source[:min(3500, remaining)]
    context_items[name] = excerpt
    remaining -= len(excerpt)
context = json.dumps(context_items, ensure_ascii=False)

instructions = """You are a cautious senior Android/Kotlin engineer maintaining the Hokm Irani card game.
Inspect the supplied tracked source and propose at most ONE tiny, high-confidence bug fix.
IMPORTANT: Return a SMALL SEARCH/REPLACE PATCH, never a complete file. This keeps the response short.
Return ONLY valid JSON with this exact shape:
{"summary":"short description","findings":[{"path":"existing/repo/file.kt","issue":"specific observed issue","evidence":"short exact code evidence","severity":"low|medium"}],"files":[{"path":"existing/repo/file.kt","old":"exact existing snippet (1-8 lines)","new":"replacement snippet (1-8 lines)"}]}
The findings array may contain up to 3 concrete, evidence-backed observations from the supplied source. Do not guess about runtime behavior or report generic best practices as bugs. If no safe patch is justified, still report any concrete findings, or use an empty findings array. If no safe improvement is obvious, return {"summary":"No safe change identified","findings":[],"files":[]}.
Rules: at most one file and one patch; old must be copied exactly from supplied source and occur exactly once; new must be concise; no new files, no tests, no dependencies, no credentials, no network calls, no telemetry, no workflows/build files, no generated/binary assets. Never edit BackendApi.kt, TrickRules.kt, Card.kt, CardModel.kt, GameEngine.kt, GameState.kt, GameRules.kt, DealRules.kt, networking, serialization, card rules, scoring, or server integration. Restrict proposals to low-risk presentation-only UI changes. Do not alter gameplay behavior or card legality. Prefer a tiny local UI correction only when its surrounding code proves the fix. Preserve existing behavior and Persian UI. Do not invent APIs or game rules. If a safe local patch cannot be made confidently, return an empty files array. JSON only, no markdown fences."""
payload = {
    "model": MODEL,
    "messages": [
        {"role": "system", "content": instructions},
        {"role": "user", "content": "Review this repository snapshot and suggest one safe improvement.\n\n" + context}
    ],
    "max_tokens": 1600
}
req = urllib.request.Request(
    "https://api.groq.com/openai/v1/chat/completions",
    data=json.dumps(payload).encode(),
    headers={
        "Authorization": "Bearer " + API_KEY,
        "Content-Type": "application/json",
        "User-Agent": "HokmIraniMaintenanceAgent/1.0 (+https://github.com/mkorela26-ops/hokm-irani)",
    },
    method="POST"
)
try:
    with urllib.request.urlopen(req, timeout=180) as response:
        result = json.loads(response.read())
except urllib.error.HTTPError as error:
    # Print the provider's structured error so permission/model issues are diagnosable.
    details = error.read().decode("utf-8", errors="replace")[:4000]
    print(f"Groq API returned HTTP {error.code} {error.reason}")
    if details:
        print("Provider response:", details)
    raise SystemExit(1)
choices = result.get("choices", [])
if not choices:
    raise SystemExit("Provider returned no completion choices")
text_out = choices[0].get("message", {}).get("content", "")
if isinstance(text_out, list):
    text_out = "".join(part.get("text", "") for part in text_out if isinstance(part, dict))
if not isinstance(text_out, str) or not text_out.strip():
    raise SystemExit("Provider returned an empty completion")
text_out = text_out.strip()
if text_out.startswith("```"):
    text_out = text_out.split("\n", 1)[-1].rsplit("```", 1)[0].strip()
# Some reasoning models wrap the requested object in brief explanatory text.
# Extract the outermost JSON object without relying on provider JSON-mode validation.
if not text_out.startswith("{"):
    start, end = text_out.find("{"), text_out.rfind("}")
    if start >= 0 and end > start:
        text_out = text_out[start:end + 1]
try:
    proposal = json.loads(text_out)
except json.JSONDecodeError as error:
    print("Model returned invalid or truncated JSON:", error, file=sys.stderr)
    print("Raw model response (up to 6000 chars):", text_out[:6000], file=sys.stderr)
    raise SystemExit(1)
if not isinstance(proposal, dict):
    raise SystemExit("Model response must be a JSON object")
summary = str(proposal.get("summary", "Automated maintenance proposal"))[:180]
findings = proposal.get("findings", [])
if not isinstance(findings, list):
    findings = []
findings = [x for x in findings[:3] if isinstance(x, dict)]
report_lines = ["## Autonomous maintenance review", "", summary, ""]
if findings:
    report_lines.append("### Evidence-backed observations")
    for finding in findings:
        path = str(finding.get("path", "Unknown path"))[:180]
        issue = str(finding.get("issue", ""))[:400]
        evidence = str(finding.get("evidence", ""))[:500].replace("\\n", " ")
        severity = str(finding.get("severity", "unrated"))[:20]
        report_lines.extend([f"- **{severity} — {path}:** {issue}", f"  - Evidence: {evidence}"])
else:
    report_lines.append("No concrete source-level issue was identified in the inspected context.")
summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
if summary_path:
    with open(summary_path, "a", encoding="utf-8") as report:
        report.write("\\n".join(report_lines) + "\\n")
changes = proposal.get("files", [])
if not isinstance(changes, list):
    raise SystemExit("Rejected: files must be a JSON array")
if len(changes) > 1:
    print(f"Model proposed {len(changes)} patches; safely considering only the first.")
    changes = changes[:1]
if not changes:
    print(summary)
    sys.exit(0)

item = changes[0]
if not isinstance(item, dict):
    raise SystemExit("Rejected: patch entry must be an object")
path = item.get("path", "")
old = item.get("old")
new = item.get("new")
if not isinstance(path, str) or not path.startswith(ALLOWED) or ".." in pathlib.PurePosixPath(path).parts:
    raise SystemExit("Rejected unsafe path: " + repr(path))
if path not in files:
    raise SystemExit("Rejected new or untracked file: " + repr(path))
if not isinstance(old, str) or not old.strip() or not isinstance(new, str) or len(old) > 1800 or len(new) > 1800:
    raise SystemExit("Rejected invalid or oversized patch")
original = files[path]
if original.count(old) != 1:
    raise SystemExit("Rejected patch: old snippet must match exactly once in " + path)
updated = original.replace(old, new, 1)
target = ROOT / path
target.write_text(updated, encoding="utf-8")

run("git", "config", "user.name", "hokm-maintenance-bot")
run("git", "config", "user.email", "41898282+github-actions[bot]@users.noreply.github.com")
run("git", "checkout", "-b", BRANCH)
run("git", "add", "--", *[x["path"] for x in changes])
diff = run("git", "diff", "--cached", "--stat").stdout
if not diff.strip():
    print("No changes to propose")
    sys.exit(0)
run("git", "commit", "-m", "Propose automated game maintenance")
# Run the same unit-test task used by the normal Android pipeline.
run("gradle", "testDebugUnitTest")
run("git", "push", "--set-upstream", "origin", BRANCH)
body = summary + "\n\nGenerated by the scheduled maintenance agent. Unit tests passed. Review the diff carefully; this PR is never merged automatically."
run("gh", "pr", "create", "--title", "Automated maintenance: " + summary[:90], "--body", body, "--base", "main", "--head", BRANCH)
print("Created proposal PR: " + summary)
