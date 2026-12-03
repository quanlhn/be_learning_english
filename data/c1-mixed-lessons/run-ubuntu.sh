#!/usr/bin/env bash
set -euo pipefail
umask 077
# DB must match the BE's DB_URL. Other arguments are forwarded to the Python tool.
DB=${1:-learning_english_migrated}
if [ "$#" -gt 0 ]; then shift; fi
PACK_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$PACK_DIR"
if [ -f checksums.sha256 ]; then sha256sum -c checksums.sha256; fi
sudo install -d -o postgres -g postgres -m 0700 /var/backups/learning-english
BACKUP="/var/backups/learning-english/before-c1-lessons-$(date +%Y%m%d-%H%M%S).dump"
sudo -u postgres pg_dump -p 5432 -Fc -f "$BACKUP" "$DB"
sudo chmod 0600 "$BACKUP"
echo "Backup saved: $BACKUP"
python3 generate_c1_lessons.py --source-plan windows-plan.json --plan ubuntu-plan.json --publish "$@"
