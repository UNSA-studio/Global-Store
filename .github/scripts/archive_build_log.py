"""Commit a failed build log only; never stage or overwrite source changes."""
from __future__ import annotations

import os
from pathlib import Path
import re
import subprocess
import tempfile
import time

LOG_NAME = "BUILD_FAILURE_LOG.md"
MAX_LOG_BYTES = 1_500_000
MARKER = re.compile(r"<!-- globalstore-ci-run: (\d+) attempt: (\d+) -->")


def git(root: Path, *args: str, check: bool = True) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", "-C", str(root), *args],
        check=check, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        timeout=60,
    )


def redact(text: str) -> str:
    for key in ("GITHUB_TOKEN", "GH_TOKEN", "ACTIONS_RUNTIME_TOKEN"):
        value = os.environ.get(key, "")
        if value:
            text = text.replace(value, "[REDACTED]")
    text = re.sub(
        r"-----BEGIN [A-Z ]*PRIVATE KEY-----.*?-----END [A-Z ]*PRIVATE KEY-----",
        "[REDACTED PRIVATE KEY]", text, flags=re.DOTALL,
    )
    text = re.sub(r"\bgh[pousr]_[A-Za-z0-9_]{20,}\b", "[REDACTED TOKEN]", text)
    text = re.sub(r"\bgithub_pat_[A-Za-z0-9_]{20,}\b", "[REDACTED TOKEN]", text)
    text = re.sub(
        r"(?i)(authorization\s*[:=]\s*(?:bearer|basic)\s+)\S+",
        r"\1[REDACTED]", text,
    )
    text = re.sub(
        r"(?i)((?:password|access_token|client_secret)\s*[=:]\s*)[^\s,;]+",
        r"\1[REDACTED]", text,
    )
    return text


def render(log: Path, source: str, repository: str, run_id: int, attempt: int) -> str:
    text = redact(log.read_text(encoding="utf-8", errors="replace"))
    encoded = text.encode("utf-8")
    truncated = len(encoded) > MAX_LOG_BYTES
    if truncated:
        text = encoded[-MAX_LOG_BYTES:].decode("utf-8", errors="replace")
    runs = re.findall(r"`+", text)
    fence = "`" * max(3, max((len(x) + 1 for x in runs), default=3))
    lines = [
        "# Build failure log", "",
        f"<!-- globalstore-ci-run: {run_id} attempt: {attempt} -->",
        f"- Source commit: `{source}`",
        f"- Run: https://github.com/{repository}/actions/runs/{run_id}",
        f"- Attempt: {attempt}",
        "- Status: **failed** (this file is not evidence of a successful build).",
        "- Scope: the source commit above; newer commits may have fixed this failure.",
    ]
    if truncated:
        lines.append(f"- Log truncated: only the final {MAX_LOG_BYTES:,} UTF-8 bytes are retained.")
    lines.extend(["", fence + "text", text.rstrip(), fence, ""])
    return "\n".join(lines)


def archive(root: Path, report: str, source: str, run_id: int, attempt: int) -> bool:
    branch = "main"
    with tempfile.TemporaryDirectory(prefix="globalstore-ci-") as temporary:
        worktree = Path(temporary) / "checkout"
        registered = False
        try:
            for retry in range(4):
                git(root, "fetch", "--no-tags", "origin",
                    f"+refs/heads/{branch}:refs/remotes/origin/{branch}")
                if not registered:
                    git(root, "worktree", "add", "--detach", str(worktree), f"origin/{branch}")
                    registered = True
                else:
                    # This disposable worktree contains only this script's log commit.
                    git(worktree, "reset", "--hard", f"origin/{branch}")
                target = worktree / LOG_NAME
                if target.exists():
                    old = target.read_text(encoding="utf-8", errors="replace")
                    marker = MARKER.search(old)
                    if marker and tuple(map(int, marker.groups())) > (run_id, attempt):
                        print("A newer failure is already archived; leaving it unchanged.")
                        return False
                    if old == report:
                        print("The failure log is already archived.")
                        return False
                from build_status import render, newer, tests_from
                status = worktree / "BUILD_STATUS.md"
                if status.exists() and newer(status.read_text(), run_id, attempt):
                    print("A newer build outcome is already recorded.")
                    return False
                status.write_text(render("failure", source, run_id, attempt, os.environ["GITHUB_REPOSITORY"], tests_from(root)), encoding="utf-8")
                target.write_text(report, encoding="utf-8")
                git(worktree, "add", "--", LOG_NAME, "BUILD_STATUS.md")
                git(worktree, "-c", "user.name=github-actions[bot]", "-c",
                    "user.email=41898282+github-actions[bot]@users.noreply.github.com",
                    "commit", "-m",
                    f"ci: archive failing build {source[:12]} [skip ci]")
                result = git(worktree, "push", "origin", f"HEAD:refs/heads/{branch}", check=False)
                if result.returncode == 0:
                    print(f"Archived {LOG_NAME} for build {run_id}, attempt {attempt}.")
                    return True
                print(f"Log push attempt {retry + 1} failed; retrying against current main.")
                if retry == 3:
                    raise RuntimeError("Unable to archive failure log after four push attempts. Check contents: write and branch protection.")
                time.sleep(retry + 1)
            return False
        finally:
            if registered:
                git(root, "worktree", "remove", "--force", str(worktree), check=False)


def main() -> None:
    root = Path(os.environ.get("GITHUB_WORKSPACE", Path(__file__).resolve().parents[2])).resolve()
    source = os.environ["GITHUB_SHA"]
    repository = os.environ["GITHUB_REPOSITORY"]
    run_id = int(os.environ["GITHUB_RUN_ID"])
    attempt = int(os.environ.get("GITHUB_RUN_ATTEMPT", "1"))
    if os.environ.get("GITHUB_REF") != "refs/heads/main":
        raise RuntimeError("Failure logs are only published from main builds.")
    log = root / "ci-build.log"
    if not log.is_file():
        raise RuntimeError("Build log is missing; refusing to archive an empty or misleading report.")
    report = render(log, source, repository, run_id, attempt)
    archive(root, report, source, run_id, attempt)


if __name__ == "__main__":
    main()
