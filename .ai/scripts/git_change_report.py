#!/usr/bin/env python3
"""Draft a changed-file report; does NOT verify behavior or tests."""
import argparse
import re
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[2]
p = argparse.ArgumentParser()
p.add_argument('--task', required=True)
p.add_argument('--base', default='HEAD')
args = p.parse_args()
if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9_-]{0,79}', args.task):
    p.error('--task must be a simple ID of letters, numbers, underscores or hyphens')
if args.base.startswith('-'):
    p.error('--base must be a revision, not a Git option')

def git(*parts):
    r = subprocess.run(['git', *parts], cwd=ROOT, capture_output=True, text=True, encoding='utf-8', errors='replace')
    if r.returncode:
        raise SystemExit(r.stderr.strip() or 'Git command failed')
    return r.stdout.strip()

git('rev-parse', '--show-toplevel')
changed = git('diff', '--name-only', args.base, '--')
untracked = git('ls-files', '--others', '--exclude-standard')
files = sorted(set(filter(None, (changed + '\n' + untracked).splitlines())))
out = ROOT / '.ai' / 'tasks' / args.task / 'RESULT.md'
out.parent.mkdir(parents=True, exist_ok=True)
if out.exists():
    raise SystemExit(f'{out} already exists. Refusing to overwrite.')
lines = [f'# {args.task} - Draft Result', '', '## Changed files', *([f'- `{f}`' for f in files] or ['- None detected']), '', '## Implementation', '- TODO: verified functional changes', '', '## Tests', '- TODO: exact commands and observed results', '', '## Risks', '- TODO', '', '## Memory updates', '- TODO', '']
out.write_text('\n'.join(lines), encoding='utf-8')
print(f'Wrote {out.relative_to(ROOT)}')
