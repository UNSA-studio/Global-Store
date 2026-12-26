from pathlib import Path
import hashlib
import json
import os
import shutil
import tempfile
import time
from archive_build_log import git
from build_status import tests_from, render, newer, historical_failure

def main():
    root = Path.cwd()
    source = os.environ['GITHUB_SHA']
    run_id = int(os.environ['GITHUB_RUN_ID'])
    attempt = int(os.environ.get('GITHUB_RUN_ATTEMPT', '1'))
    counts = tests_from(root)
    if counts['tests'] < 1 or any(counts[k] for k in ('failures', 'errors', 'skipped')):
        raise RuntimeError('Refusing to publish without a complete passing Java test run')
    jars = [p for p in (root / 'build/libs').glob('GlobalStore-*.jar') if not p.name.endswith(('-sources.jar', '-javadoc.jar'))]
    if len(jars) != 1:
        raise RuntimeError('Expected exactly one runnable jar')
    jar = jars[0]
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    allowed = {'BUILD_STATUS.md', 'BUILD_FAILURE_LOG.md', 'dist/GlobalStore-1.0.0.jar', 'dist/BUILD_INFO.json'}
    with tempfile.TemporaryDirectory(prefix='globalstore-publish-') as temp:
        worktree = Path(temp) / 'checkout'
        registered = False
        try:
            for retry in range(4):
                git(root, 'fetch', '--no-tags', 'origin', '+refs/heads/main:refs/remotes/origin/main')
                changed = set(git(root, 'diff', '--name-only', source, 'origin/main').stdout.splitlines())
                if changed - allowed:
                    print('Newer source exists on main; refusing to publish a stale jar or overwrite its build status.')
                    return
                if not registered:
                    git(root, 'worktree', 'add', '--detach', str(worktree), 'origin/main')
                    registered = True
                else:
                    git(worktree, 'reset', '--hard', 'origin/main')
                status = worktree / 'BUILD_STATUS.md'
                if status.exists() and newer(status.read_text(), run_id, attempt):
                    print('A newer build is already recorded.')
                    return
                (worktree / 'dist').mkdir(exist_ok=True)
                shutil.copy2(jar, worktree / 'dist/GlobalStore-1.0.0.jar')
                info = dict(source_commit=source, run_id=run_id, run_attempt=attempt, status='success', sha256=digest, bytes=jar.stat().st_size, java_tests=counts)
                (worktree / 'dist/BUILD_INFO.json').write_text(json.dumps(info, indent=2) + '\n')
                status.write_text(render('success', source, run_id, attempt, os.environ['GITHUB_REPOSITORY'], counts, digest))
                paths = ['dist/GlobalStore-1.0.0.jar', 'dist/BUILD_INFO.json', 'BUILD_STATUS.md']
                failed = worktree / 'BUILD_FAILURE_LOG.md'
                if failed.exists():
                    failed.write_text(historical_failure(failed.read_text(), source, run_id))
                    paths.append('BUILD_FAILURE_LOG.md')
                git(worktree, 'add', '--', *paths)
                if git(worktree, 'diff', '--cached', '--quiet', check=False).returncode == 0:
                    return
                git(worktree, '-c', 'user.name=github-actions[bot]', '-c', 'user.email=41898282+github-actions[bot]@users.noreply.github.com', 'commit', '-m', f'ci: publish tested jar and build provenance {source[:12]} [skip ci]')
                result = git(worktree, 'push', 'origin', 'HEAD:refs/heads/main', check=False)
                if result.returncode == 0:
                    print(f'Published verified build {run_id}: {counts["tests"]} tests, SHA256 {digest}')
                    return
                time.sleep(retry + 1)
            raise RuntimeError('Failed to publish after four push attempts')
        finally:
            if registered:
                git(root, 'worktree', 'remove', '--force', str(worktree), check=False)
if __name__ == '__main__':
    main()
