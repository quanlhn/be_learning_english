#!/usr/bin/env python3
"""Report potentially stale memory using mtimes; not a semantic verifier."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[2]
GROUPS = {
    'platform': ('src/main/java/com/learningenglish/LearningEnglishApplication.java',
                 'src/main/java/com/learningenglish/shared', 'src/main/resources/application.yml',
                 'src/main/resources/application-prod.yml', 'src/test/java/com/learningenglish/ApplicationIT.java',
                 'src/test/resources', 'pom.xml'),
    'account': ('src/main/java/com/learningenglish/account', 'src/test/java/com/learningenglish/account',
                'src/main/resources/db/migration/V2__create_accounts_and_learning_preferences.sql'),
    'reference': ('src/reference', 'src/reference-test'),
}
report = {'method': 'mtime heuristic; copying/touching files can invalidate conclusions', 'modules': []}
for module, folders in GROUPS.items():
    summary = ROOT / '.ai/modules' / module / 'SUMMARY.md'
    paths = []
    for folder in folders:
        base = ROOT / folder
        paths.extend([base] if base.is_file() else [p for p in base.rglob('*') if p.is_file()])
    newer = [p.relative_to(ROOT).as_posix() for p in paths
             if not summary.exists() or p.stat().st_mtime > summary.stat().st_mtime]
    report['modules'].append({'module': module, 'missing_summary': not summary.exists(),
                              'potentially_newer_source': sorted(newer)})
out = ROOT / '.ai/generated/memory-check.json'
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
print(f'Wrote {out.relative_to(ROOT)}; manual source review remains required')
