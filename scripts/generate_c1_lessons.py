"""Plan/create/publish C1 lessons with 15–20 questions and reuse across lessons (stdlib)."""
import argparse
from collections import Counter, defaultdict
from datetime import datetime
import csv
import getpass
import hashlib
import json
import os
from pathlib import Path
import random
import re
import sys
import urllib.parse

from approve_draft_questions import Api, approve

AREAS = ('VOCABULARY', 'GRAMMAR', 'PRONUNCIATION', 'READING', 'LISTENING')
LABELS = {'VOCABULARY': 'Vocabulary', 'GRAMMAR': 'Grammar', 'PRONUNCIATION': 'Pronunciation',
          'READING': 'Reading', 'LISTENING': 'Listening'}
DEFAULT_PREFIX = 'pack:20261202:C1:'
DEFAULT_RUN_ID = 'c1-mix-v2'


def pages(api, endpoint, query=None):
    result, seen, page = [], set(), 0
    while True:
        params = dict(query or {}, page=page, size=50)
        response = api.call('GET', endpoint + '?' + urllib.parse.urlencode(params))
        for item in response['items']:
            if item['id'] in seen:
                raise RuntimeError('List changed while paging; rerun without concurrent edits.')
            seen.add(item['id'])
            result.append(item)
        if not response['items'] or (page + 1) * response['size'] >= response['totalElements']:
            break
        page += 1
    return result


def eligible(questions, prefix):
    return [q for q in questions if q['status'] == 'APPROVED' and q.get('publishedVersionId')
            and q['content']['level'] == 'C1' and q['content']['area'] in AREAS
            and q['questionKey'].startswith(prefix)]


def latest_families(questions):
    families = {}
    def rank(q):
        when = q.get('reviewedAt') or q.get('updatedAt')
        return (datetime.fromisoformat(when.replace('Z', '+00:00')).timestamp() if when else 0, q['id'])
    for q in questions:
        if q['questionKey'] not in families or rank(q) > rank(families[q['questionKey']]):
            families[q['questionKey']] = q
    return sorted(families.values(), key=lambda q: q['id'])


def partition(questions, count, seed, min_questions=15, max_questions=20):
    """Sample unique questions within each lesson; balance reuse across the run."""
    if count < 1 or not 1 <= min_questions <= max_questions <= 50:
        raise ValueError('Require positive lesson count and 1 <= min <= max <= 50.')
    upper = min(max_questions, len(questions))
    if not min_questions <= len(questions) <= count * upper:
        raise RuntimeError(f'Need at least {min_questions} source questions and enough lesson capacity for all {len(questions)}; found capacity {count * upper}.')
    if len({q['id'] for q in questions}) != len(questions):
        raise RuntimeError('Duplicate source question IDs.')
    rng = random.Random(seed)
    source = sorted(questions, key=lambda item: item['id'])
    sizes = [rng.randint(min_questions, upper) for _ in range(count)]
    # If a large source pool needs more slots, expand random lessons within bounds.
    while sum(sizes) < len(source):
        index = rng.choice([i for i, size in enumerate(sizes) if size < upper])
        sizes[index] += 1
    usage, lessons = Counter(), []
    for size in sizes:
        lesson, used, topics = [], set(), Counter()
        for _ in range(size):
            choices = [q for q in source if q['id'] not in used]
            # Spread use across source questions, then prefer diverse topics.
            def score(q):
                return usage[q['id']], topics[q['content']['knowledgeTitle'].strip().lower()]
            best = min(map(score, choices))
            q = rng.choice([q for q in choices if score(q) == best])
            lesson.append(q); used.add(q['id']); usage[q['id']] += 1
            topics[q['content']['knowledgeTitle'].strip().lower()] += 1
        rng.shuffle(lesson)
        lessons.append(lesson)
    return lessons


def digest(plan):
    body = {k: v for k, v in plan.items() if k != 'sha256'}
    return hashlib.sha256(json.dumps(body, sort_keys=True, separators=(',', ':')).encode()).hexdigest()


def content_hash(question):
    return hashlib.sha256(json.dumps(question['content'], sort_keys=True, separators=(',', ':')).encode()).hexdigest()


def binding(question):
    return {'id': question['id'], 'questionKey': question['questionKey'],
            'publishedVersionId': question['publishedVersionId'], 'contentSha256': content_hash(question),
            'area': question['content']['area'], 'level': 'C1'}


def make_plan(questions, base_url, run_id, seed, count=15, prefix=DEFAULT_PREFIX, min_questions=15, max_questions=20):
    selected = latest_families(eligible(questions, prefix))
    plan = {'format': 2, 'baseUrl': base_url, 'runId': run_id, 'seed': seed,
            'level': 'C1', 'prefix': prefix, 'lessonsPerSkill': count, 'questions': [], 'lessons': [],
            'minQuestionsPerLesson': min_questions, 'maxQuestionsPerLesson': max_questions, 'allowQuestionReuse': True}
    for area in AREAS:
        source = [q for q in selected if q['content']['area'] == area]
        try:
            batches = partition(source, count, f'{seed}:{area}', min_questions, max_questions)
        except RuntimeError as error:
            raise RuntimeError(f'{area}: {error} Approve/import enough C1 questions before publication.') from None
        for q in source:
            plan['questions'].append(binding(q))
        for number, batch in enumerate(batches, 1):
            key = f'{run_id}-{area.lower()}-{number:02}'
            plan['lessons'].append({'title': f'C1 {LABELS[area]} Mix {number:02} [{run_id}]',
                'objective': f'Mixed C1 {LABELS[area]} practice; seed {seed}; {len(batch)} approved questions.',
                'area': area, 'level': 'C1', 'topicKey': key,
                'topicTitle': f'C1 Mixed {LABELS[area]}', 'questionIds': [q['id'] for q in batch]})
    plan['sha256'] = digest(plan)
    return plan


def transfer_plan(source, questions, base_url):
    if source.get('format') not in (1, 2) or source.get('sha256') != digest(source):
        raise RuntimeError('Source plan format/hash mismatch.')
    available = {q['questionKey']: q for q in latest_families(eligible(questions, source['prefix']))}
    result = json.loads(json.dumps(source))
    result['baseUrl'] = base_url
    result['sourcePlanSha256'] = source['sha256']
    result['questions'] = []
    mapping = {}
    for old in source['questions']:
        q = available.get(old['questionKey'])
        if q is None or content_hash(q) != old['contentSha256'] or q['content']['area'] != old['area']:
            raise RuntimeError('Target source missing/unapproved/different: ' + old['questionKey'])
        mapping[old['id']] = q['id']
        result['questions'].append(binding(q))
    for lesson in result['lessons']:
        lesson['questionIds'] = [mapping[i] for i in lesson['questionIds']]
    result['sha256'] = digest(result)
    return result


def validate_plan(plan, questions, base_url, run_id, seed, count, prefix, min_questions=15, max_questions=20):
    if plan.get('format') not in (1, 2) or plan.get('sha256') != digest(plan):
        raise RuntimeError('Plan format/hash mismatch. Do not edit an applied plan.')
    expected = {'baseUrl': base_url, 'runId': run_id, 'seed': seed, 'lessonsPerSkill': count,
                'prefix': prefix, 'level': 'C1'}
    if plan['format'] == 2:
        if not 1 <= min_questions <= max_questions <= 50:
            raise RuntimeError('Invalid lesson size range.')
        expected.update(minQuestionsPerLesson=min_questions, maxQuestionsPerLesson=max_questions, allowQuestionReuse=True)
    if any(plan.get(k) != v for k, v in expected.items()):
        raise RuntimeError('Plan belongs to different settings/server. Reuse its settings or select a new run ID and plan file.')
    current = {q['id']: q for q in eligible(questions, prefix)}
    bindings = {}
    for pinned in plan['questions']:
        q = current.get(pinned['id'])
        if q is None or any(pinned[k] != q[k] for k in ('questionKey', 'publishedVersionId')) or any(pinned[k] != q['content'][k] for k in ('area', 'level')) or pinned['contentSha256'] != content_hash(q):
            raise RuntimeError('A planned source question is missing/changed/unapproved: ' + pinned['id'])
        if pinned['id'] in bindings:
            raise RuntimeError('Duplicate plan source ID.')
        bindings[pinned['id']] = pinned
    used, topics, areas, lengths = [], set(), Counter(), defaultdict(list)
    for lesson in plan['lessons']:
        area, ids = lesson['area'], lesson['questionIds']
        lower, upper = (min_questions, max_questions) if plan['format'] == 2 else (1, 50)
        if area not in AREAS or lesson['level'] != 'C1' or not lower <= len(ids) <= upper or len(ids) != len(set(ids)):
            raise RuntimeError('Invalid planned lesson.')
        if lesson['topicKey'] in topics or any(i not in bindings or bindings[i]['area'] != area for i in ids):
            raise RuntimeError('Invalid question mapping or duplicate topic key.')
        topics.add(lesson['topicKey']); areas[area] += 1; lengths[area].append(len(ids)); used.extend(ids)
    if areas != Counter({a: count for a in AREAS}) or set(used) != set(bindings):
        raise RuntimeError('Plan must cover every selected question across all five skills.')
    if plan['format'] == 1:
        if len(used) != len(set(used)) or any(max(sizes) - min(sizes) > 1 for sizes in lengths.values()):
            raise RuntimeError('Legacy plan must use each question once with balanced sizes.')
    else:
        usage = Counter(used)
        for area in AREAS:
            frequencies = [usage[qid] for qid, item in bindings.items() if item['area'] == area]
            if max(frequencies) - min(frequencies) > 1:
                raise RuntimeError('Question reuse is not balanced across lessons.')


def existing_plan_lessons(api, plan):
    wanted = {lesson['topicKey']: lesson for lesson in plan['lessons']}
    found = {}
    for old in pages(api, '/api/admin/lessons'):
        key = old['content']['topicKey']
        if key not in wanted:
            continue
        if key in found or old['content'] != wanted[key] or old['status'] not in ('DRAFT', 'PUBLISHED'):
            raise RuntimeError('Existing lesson conflicts with the plan: ' + key)
        if old['status'] == 'PUBLISHED' and not old.get('publishedLessonId'):
            raise RuntimeError('Published lesson has no learner lesson ID: ' + key)
        found[key] = old
    return found


def publish(api, plan, existing):
    completed = []
    for content in plan['lessons']:
        key = content['topicKey']
        old = existing.get(key)
        if old is None:
            old = api.call('POST', '/api/admin/lessons', {'version': 0, 'content': content})
        if old['content'] != content:
            raise RuntimeError('Server lesson differs from plan: ' + key)
        # Re-read immediately before publication to notice concurrent edits.
        path = '/api/admin/lessons/' + urllib.parse.quote(old['id'], safe='')
        old = api.call('GET', path)
        if old['content'] != content:
            raise RuntimeError('Lesson changed before publication: ' + key)
        if old['status'] == 'DRAFT':
            old = api.call('POST', path + '/publish', {'version': old['version'], 'note': 'Operator mixed C1 lesson publication'})
        if old['status'] != 'PUBLISHED' or not old.get('publishedLessonId'):
            raise RuntimeError('Lesson publication failed: ' + key)
        completed.append({'topicKey': key, 'adminLessonId': old['id'], 'publishedLessonId': old['publishedLessonId']})
        print(f'Published/verified {len(completed)}/{len(plan["lessons"])}: {key}', flush=True)
    return completed


def write_results(plan_file, plan, result):
    report = Path(str(plan_file) + '.result.json')
    report.write_text(json.dumps({'planSha256': plan['sha256'], 'baseUrl': plan['baseUrl'], 'published': result}, indent=2) + '\n', encoding='utf-8')
    by_key = {item['topicKey']: item for item in result}
    by_id = {item['id']: item['questionKey'] for item in plan['questions']}
    with plan_file.with_suffix('.csv').open('w', encoding='utf-8-sig', newline='') as file:
        writer = csv.writer(file)
        writer.writerow(['topic_key','level','skill','title','question_count','question_keys','admin_lesson_id','published_lesson_id'])
        for lesson in plan['lessons']:
            item = by_key[lesson['topicKey']]
            writer.writerow([lesson['topicKey'], lesson['level'], lesson['area'], lesson['title'], len(lesson['questionIds']),
                ';'.join(by_id[q] for q in lesson['questionIds']), item['adminLessonId'], item['publishedLessonId']])
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', default='http://127.0.0.1:8080')
    parser.add_argument('--email', default='admin@quanlhn.com')
    parser.add_argument('--credentials-file', help='Private Windows helper credentials file; otherwise prompts for password.')
    parser.add_argument('--lessons-per-skill', type=int, default=15)
    parser.add_argument('--min-questions', type=int, default=15)
    parser.add_argument('--max-questions', type=int, default=20)
    parser.add_argument('--seed', type=int, default=20261203)
    parser.add_argument('--run-id', default=DEFAULT_RUN_ID)
    parser.add_argument('--prefix', default=DEFAULT_PREFIX, help='Question family prefix; default limits selection to original C1 pack.')
    parser.add_argument('--plan', help='Persistent JSON plan; keep for safe resume.')
    parser.add_argument('--source-plan', help='Windows plan to reproduce on another server; validates source content and remaps local version IDs.')
    parser.add_argument('--approve-source', action='store_true', help='Explicitly submit/approve matching C1 source drafts first; requires --publish.')
    parser.add_argument('--publish', action='store_true', help='Create and publish all planned lessons; default only saves a preview plan.')
    args = parser.parse_args()
    if args.approve_source and (not args.publish or not args.prefix):
        raise ValueError('--approve-source requires --publish and a nonempty question prefix.')
    if not re.fullmatch('[a-z0-9-]{1,48}', args.run_id) or not 1 <= args.lessons_per_skill <= 999:
        raise ValueError('Use a 1–48 character lowercase run ID and 1–999 lessons per skill.')
    if not 1 <= args.min_questions <= args.max_questions <= 50:
        raise ValueError('Require 1 <= --min-questions <= --max-questions <= 50.')
    plan_file = Path(args.plan or (args.run_id + '.json')).resolve()
    lock = Path(str(plan_file) + '.lock')
    try:
        fd = os.open(lock, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    except FileExistsError:
        raise RuntimeError('Plan is locked by another run. Do not run concurrently. After a crash, check the server before removing: ' + str(lock)) from None
    os.close(fd)
    api = None
    try:
        api = Api(args.base_url)
        if args.credentials_file:
            fields = dict(line.split(': ', 1) for line in Path(args.credentials_file).read_text(encoding='utf-8-sig').splitlines() if ': ' in line)
            if fields.get('Email', '').lower() != args.email.lower() or not fields.get('Password'):
                raise ValueError('Credentials file email/format mismatch.')
            password = fields['Password']
        else:
            password = getpass.getpass('Admin password: ')
        login = api.call('POST', '/api/auth/login', {'email': args.email, 'password': password})
        password = None
        api.token = login['accessToken']
        if 'ADMIN' not in login['account']['roles']:
            raise RuntimeError('ADMIN required.')
        if args.approve_source:
            draft_sources = pages(api, '/api/admin/questions', {'level': 'C1'})
            draft_sources = [q for q in draft_sources if q['status'] in ('DRAFT', 'PENDING_REVIEW')
                             and q['content']['level'] == 'C1' and q['questionKey'].startswith(args.prefix)]
            print(f'Explicit source approval: {len(draft_sources)} matching C1 drafts.', flush=True)
            approve(api, draft_sources)
        questions = pages(api, '/api/admin/questions', {'level': 'C1', 'status': 'APPROVED'})
        source = json.loads(Path(args.source_plan).read_text(encoding='utf-8')) if args.source_plan else None
        if plan_file.exists():
            plan = json.loads(plan_file.read_text(encoding='utf-8'))
            if source and plan.get('sourcePlanSha256') != source.get('sha256'):
                raise RuntimeError('Existing target plan belongs to another source plan.')
        else:
            plan = transfer_plan(source, questions, api.base) if source else make_plan(questions, api.base, args.run_id, args.seed, args.lessons_per_skill, args.prefix, args.min_questions, args.max_questions)
            validate_plan(plan, questions, api.base, args.run_id, args.seed, args.lessons_per_skill, args.prefix, args.min_questions, args.max_questions)
            with plan_file.open('x', encoding='utf-8') as file:
                json.dump(plan, file, ensure_ascii=False, indent=2)
        validate_plan(plan, questions, api.base, args.run_id, args.seed, args.lessons_per_skill, args.prefix, args.min_questions, args.max_questions)
        existing = existing_plan_lessons(api, plan)
        for area in AREAS:
            items = [lesson for lesson in plan['lessons'] if lesson['area'] == area]
            print(f'{area}: {len(items)} lessons, {sum(len(i["questionIds"]) for i in items)} questions; sizes {dict(sorted(Counter(len(i["questionIds"]) for i in items).items()))}')
        print('Plan: ' + str(plan_file), flush=True)
        if not args.publish:
            print('Preview only. Rerun with the same settings and --publish to create/publish.')
            return
        result = publish(api, plan, existing)
        report = write_results(plan_file, plan, result)
        print(f'Done: {len(result)} lessons published/verified. Report: {report}')
    finally:
        try:
            if api is not None and api.token:
                try:
                    api.call('POST', '/api/auth/logout')
                except RuntimeError:
                    print('Could not revoke this script login token.', file=sys.stderr)
        finally:
            lock.unlink(missing_ok=True)


if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, ValueError, KeyError, OSError) as error:
        print(str(error), file=sys.stderr)
        print('Stopped. Earlier publications remain. Keep the plan/settings and rerun to resume; do not delete the plan.', file=sys.stderr)
        sys.exit(1)
    except KeyboardInterrupt:
        print('\nStopped. Keep the plan and rerun to resume.', file=sys.stderr)
        sys.exit(130)
