from pathlib import Path
import re
import xml.etree.ElementTree as ET
MARKER = re.compile(r'<!-- globalstore-build-run: (\d+) attempt: (\d+) -->')
def tests_from(root):
    result = dict(tests=0, failures=0, errors=0, skipped=0)
    for path in (Path(root) / 'build/test-results/test').glob('TEST-*.xml'):
        try:
            suite = ET.parse(path).getroot()
        except ET.ParseError:
            result['errors'] += 1
            continue
        for key in result:
            result[key] += int(suite.get(key, '0'))
    return result
def render(state, source, run_id, attempt, repository, counts=None, digest=''):
    if state not in ('success', 'failure'):
        raise ValueError('Unknown build outcome')
    counts = counts or {}
    lines = [f'<!-- globalstore-build-run: {run_id} attempt: {attempt} -->', '# Latest build status / 最新构建状态', '', f'**Result / 结果：{state.upper()}**', '', f'- Source commit / 实际构建源码：`{source}`', f'- Run / 运行：{run_id}，attempt {attempt}', f'- Run URL: https://github.com/{repository}/actions/runs/{run_id}', '- This describes the source commit above, not every later commit on main.']
    if counts:
        lines += [f'- Java tests: {counts.get("tests", 0)}; failures: {counts.get("failures", 0)}; errors: {counts.get("errors", 0)}; skipped: {counts.get("skipped", 0)}']
    if digest:
        lines += [f'- Published jar SHA256: `{digest}`', '- Artifact: `dist/GlobalStore-1.0.0.jar`; matching provenance: `dist/BUILD_INFO.json`.']
    if state == 'success':
        lines += ['', 'BUILD_FAILURE_LOG.md is historical evidence from an older failed run; it does not mean this build failed.', '旧失败日志予以保留，不代表以上构建失败。是否成功请按源码提交与运行编号核对。']
    else:
        lines += ['', 'See BUILD_FAILURE_LOG.md for this failed run. No jar from this run was published.', '本次失败没有发布新的 jar；dist 中可能仍是上一次成功构建，请检查来源信息。']
    return '\n'.join(lines) + '\n'
def newer(text, run_id, attempt):
    m = MARKER.search(text)
    return bool(m and tuple(map(int, m.groups())) > (run_id, attempt))
def historical_failure(text, source, run_id):
    sep = '<!-- historical-build-failure -->'
    body = text.split(sep, 1)[-1].lstrip() if sep in text else text
    return f'> 历史失败日志。最新源码 `{source}` 已在运行 {run_id} 构建成功。请先查看 BUILD_STATUS.md，不要将下列旧错误当成当前错误。\n\n{sep}\n\n{body}'
