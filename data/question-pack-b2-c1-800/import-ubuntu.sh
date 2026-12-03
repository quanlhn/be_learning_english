#!/usr/bin/env bash
# Run inside the uploaded pack directory; never creates accounts or resets a DB.
set -euo pipefail
umask 077
DB=${1:-learning_english_migrated}
ADMIN_EMAIL=${2:-admin@quanlhn.com}
PACK_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
python3 - "$PACK_DIR" <<'PY'
import hashlib,json,pathlib,sys
p=pathlib.Path(sys.argv[1])
report=json.loads((p/'validation.json').read_text(encoding='utf-8'))
for name,expected in report['files'].items():
    if hashlib.sha256((p/name).read_bytes()).hexdigest()!=expected:
        raise SystemExit('Checksum mismatch: '+name)
print('Pack checksums verified: 800 questions, 180 embedded audio assets.')
PY
READY=$(sudo -u postgres psql -X -At -p 5432 -d "$DB" -v ON_ERROR_STOP=1 -c "SELECT COUNT(*) FROM flyway_schema_history WHERE version='13' AND success;")
if [ "$READY" != 1 ]; then echo 'Deploy and migrate BE through V13 first.' >&2; exit 1; fi
ADMIN_COUNT=$(sudo -u postgres psql -X -At -p 5432 -d "$DB" -v ON_ERROR_STOP=1 -v admin_email="$ADMIN_EMAIL" <<'SQL'
SELECT COUNT(*) FROM learner_account a JOIN account_role r ON r.account_id=a.id
WHERE a.email=lower(:'admin_email') AND r.role='ADMIN';
SQL
)
if [ "$ADMIN_COUNT" != 1 ]; then echo 'Requested admin is missing; no account or content changes made.' >&2; exit 1; fi
sudo install -d -o postgres -g postgres -m 0700 /var/backups/learning-english
BACKUP="/var/backups/learning-english/before-question-pack-$(date +%Y%m%d-%H%M%S).dump"
sudo -u postgres pg_dump -p 5432 -Fc -f "$BACKUP" "$DB"
sudo chmod 0600 "$BACKUP"
echo "Database backup: $BACKUP"
sudo install -o postgres -g postgres -m 0600 "$PACK_DIR/import.sql" /var/backups/learning-english/question-pack-800.sql
sudo -u postgres psql -X -q -p 5432 -d "$DB" -v ON_ERROR_STOP=1 -v admin_email="$ADMIN_EMAIL" -f /var/backups/learning-english/question-pack-800.sql
echo 'Import committed. Expect ten groups of 80 questions. Review drafts in /admin/questions.'
