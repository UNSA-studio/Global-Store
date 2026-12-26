from pathlib import Path
lines=Path('ci-build.log').read_text(errors='replace').splitlines()
for i,line in enumerate(lines):
    if any(k in line for k in ('error:', 'What went wrong:', 'Could not resolve', 'tests completed,', 'Execution failed for task')):
        msg=' | '.join(lines[max(0,i-1):i+10]).replace('%','%25')
        print('::error title=Cloud build diagnostic::'+msg[:5000])
