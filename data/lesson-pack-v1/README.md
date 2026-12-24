# Lesson pack v1

136 lessons, 1,146 questions for Grammar, Pronunciation, Reading and Listening. Every question has an explanation in Vietnamese.

| Path | Content |
|---|---|
| `source/*.txt` | What people edit: theory, questions, explanations |
| `lessons/*.json` | Built from `source/`; read by the import command. Do not edit by hand |
| `used-sources.csv` | Recordings, texts and words already used, with the lessons that use them. Copied to `dic-asset/used_sources.csv` |
| `audio/`, `tts-cache/` | Built sound files, about 265 MB, not in Git |

## Rebuild

Needs Python, the `dic-asset` folder and the Windows voices Zira and David.

```powershell
python -I scripts/build_lesson_pack.py --assets <path to dic-asset>
```

The build stops on a repeated option, a short explanation, an evidence sentence missing from the text, leftover markup, or a source already used by another pack.

## Import

```powershell
scripts/Import-LessonPack.ps1 -HidePrevious
```

Local database only. The script makes a backup first, then approves and publishes every lesson. It can run again: unchanged lessons are skipped, changed ones get a new version. `-HidePrevious` hides older published lessons of the four skills; it deletes nothing.

## Next pack

Create `data/lesson-pack-v2/source`, check `used-sources.csv` or `/admin/sources` first, and build with `--pack`. The learner topics are listed in `TOPICS` and `GROUPS` in the build script.
