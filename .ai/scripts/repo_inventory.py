#!/usr/bin/env python3
"""Create path-only inventory without reading Java source contents."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / '.ai' / 'generated' / 'repo-inventory.json'
EXCLUDE = {'.git', '.gradle', '.idea', '.vscode', '.ai', '.agents', 'target', 'build', 'out', 'node_modules'}
EXTENSIONS = {'.java', '.kt', '.xml', '.gradle', '.properties', '.yaml', '.yml', '.sql'}
paths = []
for folder in ('src', 'pom.xml', 'build.gradle', 'build.gradle.kts', 'settings.gradle', 'settings.gradle.kts'):
    base = ROOT / folder
    if base.is_file():
        paths.append(base.relative_to(ROOT).as_posix())
    elif base.is_dir():
        for p in base.rglob('*'):
            if not p.is_file() or any(t in EXCLUDE for t in p.relative_to(ROOT).parts):
                continue
            if p.suffix.lower() in EXTENSIONS:
                paths.append(p.relative_to(ROOT).as_posix())
OUT.parent.mkdir(parents=True, exist_ok=True)
unique = sorted(set(paths))
OUT.write_text(json.dumps({'paths': unique, 'count': len(unique)}, ensure_ascii=False, indent=2), encoding='utf-8')
print(f'Wrote {OUT.relative_to(ROOT)} with {len(unique)} paths')
