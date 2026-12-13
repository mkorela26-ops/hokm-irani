#!/usr/bin/env python3
"""Guarded scheduled coding agent. It can propose changes, never merge them."""
import json, os, pathlib, subprocess, sys, urllib.request, urllib.error

ROOT = pathlib.Path.cwd()
API_KEY = os.environ["GROQ_API_KEY"]
MODEL = os.environ.get("GROQ_MODEL", "openai/gpt-oss-120b")
GITHUB_REPOSITORY = os.environ["GITHUB_REPOSITORY"]
BRANCH = "bot/maintenance-" + os.environ.get("GITHUB_RUN_ID", "manual")

ALLOWED = ("app/src/main/java/ir/hokm/irani/", "app/src/test/", "README.md")
MAX_FILE = 14000
MAX_CONTEXT = 10000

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
for name in tracked:
    if name.startswith(ALLOWED) and pathlib.Path(name).is_file():
        try:
            content = pathlib.Path(name).read_text(encoding="utf-8")
        except (UnicodeDecodeError, OSError):
            continue
        if len(content) <= MAX_FILE:
            files[name] = content
context = json.dumps(files, ensure_ascii=False)
context = context[:MAX_CONTEXT]

instructions = """You are a cautious senior Android/Kotlin engineer maintaining the Hokm Irani card game.
Inspect the supplied tracked source and propose at most ONE small, high-confidence improvement that fixes a demonstrable bug, adds a meaningful regression test, or improves reliability. Do not invent missing files or APIs. Preserve existing behavior and Persian UI. Never change game rules unless a bug is unambiguous. Never add dependencies, credentials, network calls, telemetry, ads, or modify workflows/build configuration. Do not touch generated/binary assets.
Return ONLY valid JSON: {"summary":"short description","files":[{"path":"repo/relative/path","content":"COMPLETE new file content"}]}.
If no safe improvement is justified, return {"summary":"No safe change identified","files":[]}.
Allowed paths are app/src/main/java/ir/hokm/irani/ and README.md. Do not create new files, including tests. Only modify paths that already exist in the supplied tracked snapshot. Each file must be a complete replacement, not a patch. Maximum 2 files. Do not include markdown fences."""
payload = {
    "model": MODEL,
    "messages": [
        {"role": "system", "content": instructions},
        {"role": "user", "content": "Review this repository snapshot and suggest one safe improvement.\n\n" + context}
    ],
    "max_tokens": 2200,
    "response_format": {"type": "json_object"}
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
try:
    proposal = json.loads(text_out)
except json.JSONDecodeError as error:
    print("Model returned invalid or truncated JSON:", error, file=sys.stderr)
    print("Raw model response (up to 6000 chars):", text_out[:6000], file=sys.stderr)
    raise SystemExit(1)
if not isinstance(proposal, dict):
    raise SystemExit("Model response must be a JSON object")
summary = str(proposal.get("summary", "Automated maintenance proposal"))[:180]
changes = proposal.get("files", [])
if not isinstance(changes, list) or len(changes) > 3:
    raise SystemExit("Rejected: invalid proposal size")
if not changes:
    print(summary)
    sys.exit(0)

for item in changes:
    path = item.get("path", "")
    content = item.get("content")
    if not isinstance(path, str) or not path.startswith(ALLOWED) or ".." in pathlib.PurePosixPath(path).parts:
        raise SystemExit("Rejected unsafe path: " + repr(path))
    if path not in files:
        raise SystemExit("Rejected new or untracked file: " + repr(path))
    if not isinstance(content, str) or len(content) > 30000:
        raise SystemExit("Rejected invalid file content")
    target = ROOT / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(content, encoding="utf-8")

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
