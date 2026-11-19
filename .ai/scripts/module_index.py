#!/usr/bin/env python3
"""Index Java paths by feature without reading source contents."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[2]
modules = {}
for source_set in ('main', 'test', 'reference', 'reference-test'):
    base = ROOT / 'src' / source_set / 'java' / 'com' / 'learningenglish'
    for path in sorted(base.rglob('*.java')):
        relative = path.relative_to(base)
        feature = relative.parts[0] if len(relative.parts) > 1 else 'platform'
        modules.setdefault(feature, []).append(path.relative_to(ROOT).as_posix())
out = ROOT / '.ai/generated/module-index.json'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps(modules, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
print(f'Wrote {out.relative_to(ROOT)}: {len(modules)} package groups')
