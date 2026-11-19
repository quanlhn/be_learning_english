#!/usr/bin/env python3
"""Summarize task-document availability without rewriting task results."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[2]
tasks = []
for folder in sorted((ROOT / '.ai/tasks').iterdir()):
    if not folder.is_dir():
        continue
    entry = {'task': folder.name, 'documents': []}
    for name in ('REQUIREMENT.md', 'PLAN.md', 'RESULT.md'):
        path = folder / name
        if path.exists():
            first = next((line.strip('# ') for line in path.read_text(encoding='utf-8').splitlines()
                          if line.strip()), '')
            entry['documents'].append({'path': path.relative_to(ROOT).as_posix(), 'title': first})
    tasks.append(entry)
out = ROOT / '.ai/generated/task-summary.json'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps(tasks, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
print(f'Wrote {out.relative_to(ROOT)}: {len(tasks)} tasks; read RESULT for verified outcomes')
