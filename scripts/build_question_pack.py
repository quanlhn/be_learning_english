"""Build the original 800-question pack; stdlib only. No network or DB writes."""
import argparse
import collections
import csv
import hashlib
import json
from pathlib import Path
import uuid
import wave

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'data' / 'question-pack-b2-c1-800'
NAME = 'question-pack-b2-c1-800-v1'
AREAS = ('VOCABULARY', 'GRAMMAR', 'PRONUNCIATION', 'READING', 'LISTENING')


def uid(key):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, NAME + ':' + key))


def dump(value):
    return json.dumps(value, ensure_ascii=False, separators=(',', ':'))


def rows(file):
    return [line.strip() for line in (PACK / file).read_text(encoding='utf-8-sig').splitlines()
            if line.strip() and not line.startswith('#')]


def build():
    questions, audio = [], {}
    counts = collections.Counter()

    def add(level, area, focus, text, choices, explanation, context=None, transcript=None, audio_key=None):
        counts[level, area] += 1
        number = counts[level, area]
        key = f'pack:20261202:{level}:{area}:{number:03}'
        # Exactly twenty correct A/B/C/D answers per 80-question group.
        correct_index = (number - 1) % 4
        options = list(choices[1:])
        options.insert(correct_index, choices[0])
        media_id = uid('audio:' + audio_key) if audio_key else None
        definition = {
            'type': 'SINGLE_CHOICE',
            'prompt': {'instruction': {
                'VOCABULARY': 'Chọn nghĩa phù hợp của từ trong ngữ cảnh.',
                'GRAMMAR': 'Chọn phương án hoàn thành câu đúng ngữ pháp.',
                'PRONUNCIATION': 'Nghe mẫu giọng Mỹ và xác định âm tiết mang trọng âm chính.',
                'READING': 'Đọc đoạn văn và chọn đáp án được văn bản hỗ trợ tốt nhất.',
                'LISTENING': 'Nghe bản ghi và chọn đáp án phù hợp nhất.',
            }[area], 'text': text, 'context': context,
                'options': [{'id': chr(65 + i), 'text': option} for i, option in enumerate(options)],
                'tiles': [], 'sentences': [], 'errorSegments': [],
                'audioUrl': '/api/learning/media/' + media_id if media_id else None},
            'rules': {'acceptedText': [], 'correctOptionIds': [chr(65 + correct_index)],
                      'acceptedOrders': [], 'correctEvidenceIds': [], 'errorSegmentId': None,
                      'caseSensitive': False, 'ignoreTerminalPunctuation': True},
            'explanation': explanation, 'example': None, 'transcript': transcript, 'hint': None,
        }
        content = {'area': area, 'level': level,
                   'templateKey': {'VOCABULARY': 'VOCAB_EN_VI', 'GRAMMAR': 'GRAMMAR_CHOICE',
                                   'PRONUNCIATION': 'PRONUNCIATION_CHOICE', 'READING': 'READING_CHOICE',
                                   'LISTENING': 'LISTENING_CHOICE'}[area],
                   'title': f'{level} {area} {number:03} - {focus}'[:160],
                   'knowledgeKey': key, 'knowledgeTitle': focus[:200], 'definition': definition,
                   'mediaId': media_id, 'locale': 'en-US' if media_id else None,
                   'segments': [], 'vocabularySenseId': None}
        # English-to-English vocabulary uses the existing single-choice vocabulary template.
        questions.append({'id': uid(key), 'questionKey': key, 'content': content,
                          'audioFile': 'audio/' + audio_key + '.wav' if audio_key else ''})

    lexicon = [line.split('|') for line in rows('lexicon.txt')]
    for level in ('B2', 'C1'):
        words = [r for r in lexicon if r[0] == level]
        assert len(words) == 80, (level, len(words))
        for i, (_, word, stress, meaning, sentence) in enumerate(words):
            distractors = [words[(i + offset) % len(words)][3] for offset in (7, 29, 51)]
            add(level, 'VOCABULARY', word, f'In this sentence, what does "{word}" mean?',
                [meaning] + distractors, f'"{word}" ở đây có nghĩa: {meaning}. Ngữ cảnh: {sentence}', context=sentence)
            audio_key = f'{level.lower()}-pronunciation-{i+1:03}'
            audio[audio_key] = {'id': uid('audio:' + audio_key), 'text': word,
                                'level': level, 'kind': 'PRONUNCIATION'}
            stress = int(stress)
            label = ['First syllable', 'Second syllable', 'Third syllable', 'Fourth syllable or later']
            correct = label[min(stress, 4) - 1]
            add(level, 'PRONUNCIATION', word, f'Where is the primary stress in "{word}"?',
                [correct] + [s for s in label if s != correct],
                f'Trong cách đọc en-US của "{word}", trọng âm chính rơi vào âm tiết thứ {stress}. '
                'Chỉ xét trọng âm chính; một từ dài có thể còn có trọng âm phụ.',
                transcript=word, audio_key=audio_key)

    for line in rows('grammar.txt'):
        level, focus, explanation, variants = line.split('|')
        for variant in variants.split('~'):
            stem, correct, *distractors = variant.split('^')
            assert len(distractors) == 3
            add(level, 'GRAMMAR', focus, stem, [correct] + distractors,
                explanation + f' Đáp án: {correct}. Câu hoàn chỉnh: {stem.replace("___", correct)}')

    for filename in ('reading.txt', 'listening.txt'):
        cases = []
        for line in rows(filename):
            if line.startswith('@'):
                level, area, case_key, title = line[1:].split('|')
                cases.append({'level': level, 'area': area, 'key': case_key, 'title': title, 'rows': []})
            else:
                fields = line.split('|')
                assert len(fields) == 6, (filename, line)
                cases[-1]['rows'].append(fields)
        for case in cases:
            assert len(case['rows']) == 8
            passage = ' '.join(r[0] for r in case['rows'])
            audio_key = None
            if case['area'] == 'LISTENING':
                audio_key = f'{case["level"].lower()}-listening-{case["key"]}'
                audio[audio_key] = {'id': uid('audio:' + audio_key), 'text': passage,
                                    'level': case['level'], 'kind': 'LISTENING'}
            for evidence, prompt, correct, *distractors in case['rows']:
                add(case['level'], case['area'], case['title'], prompt, [correct] + distractors,
                    f'Đáp án: {correct} Bằng chứng trong nội dung gốc: "{evidence}"',
                    context=passage if case['area'] == 'READING' else None,
                    transcript=passage if audio_key else None, audio_key=audio_key)

    expected = {(level, area): 80 for level in ('B2', 'C1') for area in AREAS}
    assert dict(counts) == expected, counts
    assert len({q['id'] for q in questions}) == 800
    assert len({(q['content']['area'], q['content']['level'],
                 q['content']['definition']['prompt']['text'],
                 q['content']['definition']['prompt']['context']) for q in questions}) == 800
    questions.sort(key=lambda q: (q['content']['level'], q['content']['area'], q['questionKey']))
    for q in questions:
        c = q['content']; d = c['definition']; options = d['prompt']['options']
        assert len(options) == 4 and len({o['text'].strip().lower() for o in options}) == 4, q['questionKey']
        assert len(dump(c)) <= 65536
        assert d['rules']['correctOptionIds'][0] in [o['id'] for o in options]
        assert c['mediaId'] is not None if c['area'] in ('PRONUNCIATION', 'LISTENING') else c['mediaId'] is None
    (PACK / 'questions.json').write_text(dump(questions) + '\n', encoding='utf-8')
    with (PACK / 'questions.csv').open('w', encoding='utf-8-sig', newline='') as file:
        fields = ['question_key', 'level', 'skill', 'template', 'title', 'instruction', 'question',
                  'passage', 'option_A', 'option_B', 'option_C', 'option_D', 'correct_option',
                  'correct_answer', 'explanation', 'transcript', 'audio_file', 'status']
        writer = csv.DictWriter(file, fieldnames=fields); writer.writeheader()
        for q in questions:
            c = q['content']; d = c['definition']; p = d['prompt']; correct = d['rules']['correctOptionIds'][0]
            options = {o['id']: o['text'] for o in p['options']}
            writer.writerow(dict(question_key=q['questionKey'], level=c['level'], skill=c['area'],
                template=c['templateKey'], title=c['title'], instruction=p['instruction'], question=p['text'],
                passage=p['context'] or '', **{'option_' + k: v for k, v in options.items()},
                correct_option=correct, correct_answer=options[correct], explanation=d['explanation'],
                transcript=d['transcript'] or '', audio_file=q['audioFile'], status='DRAFT'))
    manifest = [{'key': key, **value} for key, value in sorted(audio.items())]
    (PACK / 'audio-manifest.json').write_text(dump(manifest) + '\n', encoding='utf-8')
    print(dump({'questions': len(questions), 'audio_files': len(manifest),
                'counts': {level + '/' + area: counts[level, area] for level, area in sorted(counts)}}))
    return questions, manifest


def quote(value):
    return "'" + str(value).replace("'", "''") + "'"


def finalize(questions, manifest):
    media = []
    for item in manifest:
        path = PACK / 'audio' / (item['key'] + '.wav')
        payload = path.read_bytes()
        with wave.open(str(path), 'rb') as wav:
            assert (wav.getnchannels(), wav.getsampwidth(), wav.getframerate(), wav.getcomptype()) == (1, 2, 16000, 'NONE'), path
            duration = round(wav.getnframes() * 1000 / wav.getframerate())
            assert 0 < duration <= 300000 and len(payload) <= 10485760
        media.append((item, payload, duration, hashlib.sha256(payload).hexdigest()))
    sql = [r'\set ON_ERROR_STOP on', 'BEGIN;', "SET LOCAL lock_timeout='10s';",
           "SET LOCAL statement_timeout='120s';",
           "SELECT pg_advisory_xact_lock(hashtext('question-pack-b2-c1-800-v1'));",
           "DO $$ BEGIN IF to_regclass('public.authoring_question') IS NULL OR to_regclass('public.authoring_media') IS NULL THEN RAISE EXCEPTION 'Deploy BE migrations through V13 before importing this pack'; END IF; END $$;",
           r'\if :{?admin_email}', r'\else', r"\set admin_email ''", r'\endif',
           "CREATE TEMP TABLE pack_actor ON COMMIT DROP AS SELECT a.id FROM learner_account a JOIN account_role r ON r.account_id=a.id WHERE r.role='ADMIN' AND (:'admin_email'='' OR a.email=lower(:'admin_email')) ORDER BY a.id LIMIT 1;",
           "DO $$ BEGIN IF (SELECT COUNT(*) FROM pack_actor) <> 1 THEN RAISE EXCEPTION 'Create the first ADMIN through the bootstrap API before importing'; END IF; END $$;",
           'CREATE TEMP TABLE pack_media(id UUID PRIMARY KEY,title TEXT,duration_ms INT,size_bytes INT,sha256 TEXT,payload BYTEA) ON COMMIT DROP;',
           'CREATE TEMP TABLE pack_question(id UUID PRIMARY KEY,question_key TEXT UNIQUE,area TEXT,english_level TEXT,template_key TEXT,title TEXT,body_json TEXT) ON COMMIT DROP;']
    for item, payload, duration, sha in media:
        values = [quote(item['id']), quote(item['key']), str(duration), str(len(payload)), quote(sha), "decode(" + quote(payload.hex()) + ",'hex')"]
        sql.append('INSERT INTO pack_media VALUES (' + ','.join(values) + ');')
    for q in questions:
        c = q['content']
        values = [q['id'], q['questionKey'], c['area'], c['level'], c['templateKey'], c['title'], dump(c)]
        sql.append('INSERT INTO pack_question VALUES (' + ','.join(map(quote, values)) + ');')
    sql += [
        "DO $$ BEGIN IF EXISTS(SELECT 1 FROM pack_question p JOIN authoring_question q ON q.id=p.id WHERE q.question_key IS DISTINCT FROM p.question_key OR q.body_json::jsonb IS DISTINCT FROM p.body_json::jsonb) THEN RAISE EXCEPTION 'Existing pack questions have been edited; import stopped without overwriting'; END IF; IF EXISTS(SELECT 1 FROM pack_media p JOIN shadowing_media m ON m.id=p.id WHERE m.sha256 IS DISTINCT FROM p.sha256 OR m.payload IS DISTINCT FROM p.payload OR m.deleted_at IS NOT NULL) THEN RAISE EXCEPTION 'Existing audio differs; import stopped'; END IF; END $$;",
        "INSERT INTO shadowing_media(id,content_type,size_bytes,duration_ms,sha256,storage_provider,payload,created_at) SELECT id,'audio/wav',size_bytes,duration_ms,sha256,'POSTGRES',payload,CURRENT_TIMESTAMP FROM pack_media WHERE TRUE ON CONFLICT(id) DO NOTHING;",
        "INSERT INTO authoring_media(id,uploaded_by,title,source_credit,created_at) SELECT p.id,a.id,p.title,'Original practice scripts; synthetic en-US audio generated with Windows Microsoft Zira Desktop.',CURRENT_TIMESTAMP FROM pack_media p CROSS JOIN pack_actor a WHERE TRUE ON CONFLICT(id) DO NOTHING;",
        "INSERT INTO authoring_question_family(question_key) SELECT question_key FROM pack_question WHERE TRUE ON CONFLICT(question_key) DO NOTHING;",
        "INSERT INTO authoring_question(id,question_key,area,english_level,template_key,title,status,version,body_json,created_by,updated_by,created_at,updated_at) SELECT p.id,p.question_key,p.area,p.english_level,p.template_key,p.title,'DRAFT',0,p.body_json,a.id,a.id,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM pack_question p CROSS JOIN pack_actor a WHERE TRUE ON CONFLICT(id) DO NOTHING;",
    ]
    for q in questions:
        sql.append("INSERT INTO authoring_event(id,draft_id,actor_id,action,version,note,created_at) SELECT " + quote(uid('event:' + q['id'])) + ',' + quote(q['id']) + ",a.id,'CREATED',0,'Operator import: question-pack-b2-c1-800-v1; editorial review required',CURRENT_TIMESTAMP FROM pack_actor a WHERE TRUE ON CONFLICT(id) DO NOTHING;")
    sql += ["DO $$ BEGIN IF (SELECT COUNT(*) FROM authoring_question q JOIN pack_question p ON p.id=q.id) <> 800 OR (SELECT COUNT(*) FROM shadowing_media m JOIN pack_media p ON p.id=m.id WHERE m.payload IS NOT NULL) <> 180 THEN RAISE EXCEPTION 'Pack counts do not match'; END IF; END $$;",
            'SELECT q.english_level,q.area,COUNT(*) AS pack_questions FROM authoring_question q JOIN pack_question p ON p.id=q.id GROUP BY q.english_level,q.area ORDER BY q.english_level,q.area;', 'COMMIT;']
    (PACK / 'import.sql').write_text('\n'.join(sql) + '\n', encoding='utf-8')
    report = {'pack': NAME, 'questions': 800, 'audio_files': len(media), 'status': 'DRAFT',
              'audio_bytes': sum(len(m[1]) for m in media),
              'files': {f: hashlib.sha256((PACK / f).read_bytes()).hexdigest()
                        for f in ('questions.csv', 'questions.json', 'audio-manifest.json', 'import.sql')}}
    (PACK / 'validation.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(dump(report))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(); parser.add_argument('--finalize', action='store_true')
    args = parser.parse_args(); questions, manifest = build()
    if args.finalize:
        finalize(questions, manifest)
