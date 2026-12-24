"""Collects the files for Import-VocabularyV1.ps1 and build_vocabulary_pack.py in data/vocabulary-v1. Writes nothing in dic-asset.

Usage: python scripts/prepare_vocabulary_import.py [--source ../../dic-asset]
Vietnamese meanings are filled from data/oxford_meanings_vi.csv, so a finished translation needs no rebuild of dic-asset/out.
The published Oxford CSV leaves A1 and A2 blank; oxford_low_levels.csv in the target folder puts them back.
--full-levels names an Oxford CSV built with A1 and A2 kept and rewrites that file from it.
"""
import argparse, collections, csv, hashlib, shutil, sys
from pathlib import Path

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parent.parent


def read(path):
    with open(path, encoding='utf-8-sig', newline='') as file: return list(csv.DictReader(file))


def sense(row):
    """Names one Oxford sense without copying its definition."""
    return row['headword'], row['entry_type'], row['part_of_speech'], row['sense_no'], hashlib.sha256(row['definition_en'].encode()).hexdigest()[:16]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', type=Path, default=ROOT.parent.parent / 'dic-asset')
    parser.add_argument('--target', type=Path, default=ROOT / 'data/vocabulary-v1')
    parser.add_argument('--full-levels', type=Path)
    options = parser.parse_args(); options.target.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(options.source / 'topic_map.csv', options.target / 'topic_map.csv')
    for old in options.target.glob('vocab-v1__*.csv'): old.unlink()
    for source in ('academic-collocation-list', 'idiom-lists', 'oxford-topics'):
        # The date in the name sorts, so the last file is the newest build.
        path = sorted((options.source / 'out').glob(f'vocab-v1__{source}__*.csv'))[-1]
        rows = read(path); target = options.target / path.name
        if source == 'oxford-topics':
            meanings = {(r['headword'], r['part_of_speech'], r['definition_en']): r['meaning_vi'].strip() for r in read(options.source / 'data/oxford_meanings_vi.csv')}
            low = options.target / 'oxford_low_levels.csv'; fields = ['headword', 'entry_type', 'part_of_speech', 'sense_no', 'definition_sha256_16', 'english_level']
            if options.full_levels:
                with open(low, 'w', encoding='utf-8', newline='') as file:
                    writer = csv.writer(file); writer.writerow(fields)
                    writer.writerows([*sense(r), r['english_level']] for r in read(options.full_levels) if r['english_level'] in ('A1', 'A2'))
            levels = {tuple(r[name] for name in fields[:5]): r['english_level'] for r in read(low)}
            added = 0
            for row in rows:
                if not row['meaning_vi']:
                    row['meaning_vi'] = meanings.get((row['headword'], row['part_of_speech'], row['definition_en']), '')
                    if row['meaning_vi']: row['meaning_vi_origin'] = 'machine'
                level = levels.get(sense(row), '')
                if not row['english_level'] and level: row['english_level'] = level; added += 1
                elif level and level != row['english_level']: raise SystemExit(f"Level conflict for {row['headword']}: {row['english_level']} and {level}")
            print(f'Levels added: {added}')
        with open(target, 'w', encoding='utf-8', newline='') as file:
            writer = csv.DictWriter(file, fieldnames=list(rows[0]), quoting=csv.QUOTE_ALL); writer.writeheader(); writer.writerows(rows)
        print(f"{path.name}: {len(rows)} rows, {sum(not r['meaning_vi'] for r in rows)} without a Vietnamese meaning, levels {dict(sorted(collections.Counter(r['english_level'] or '-' for r in rows).items()))}")
    collocations = sorted((options.source / 'out').glob('collocation-v1__*.csv'))[-1]
    shutil.copyfile(collocations, options.target / collocations.name)


if __name__ == '__main__': main()
