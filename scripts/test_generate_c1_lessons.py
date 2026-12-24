import copy
import unittest
import contextlib
import io
import csv
import json
from pathlib import Path
import tempfile
import urllib.parse
from collections import Counter
from generate_c1_lessons import (AREAS, DEFAULT_PREFIX, digest, eligible, latest_families,
    make_plan, validate_plan, existing_plan_lessons, publish, transfer_plan, write_results, partition)


def questions():
    result = []
    for area in AREAS:
        for i in range(80):
            result.append({'id': f'{area}-{i:03}', 'questionKey': DEFAULT_PREFIX + f'{area}:{i:03}',
                'status': 'APPROVED', 'publishedVersionId': f'v-{area}-{i}', 'reviewedAt': '2026-12-03T01:00:00Z',
                'content': {'area': area, 'level': 'C1', 'knowledgeTitle': f'topic-{i%10}'}})
    return result


class MemoryApi:
    def __init__(self):
        self.lessons = {}; self.writes = 0; self.fail_after_create = False

    def call(self, method, path, body=None):
        route = urllib.parse.urlsplit(path)
        if route.path == '/api/admin/lessons' and method == 'GET':
            params = urllib.parse.parse_qs(route.query)
            page = int(params['page'][0]); size = int(params['size'][0])
            items = list(self.lessons.values())
            return copy.deepcopy({'items': items[page*size:(page+1)*size], 'size': size, 'totalElements': len(items)})
        if method == 'POST' and route.path == '/api/admin/lessons':
            self.writes += 1
            identity = str(len(self.lessons)+1)
            lesson = {'id': identity, 'version': 0, 'content': copy.deepcopy(body['content']),
                      'status': 'DRAFT', 'publishedLessonId': None}
            self.lessons[identity] = lesson
            if self.fail_after_create:
                self.fail_after_create = False
                raise RuntimeError('Simulated timeout after committed creation')
            return copy.deepcopy(lesson)
        identity = route.path.split('/')[4]
        if method == 'GET':
            return copy.deepcopy(self.lessons[identity])
        assert route.path.endswith('/publish')
        lesson = self.lessons[identity]
        assert body['version'] == lesson['version']
        self.writes += 1
        lesson.update(status='PUBLISHED', version=lesson['version']+1, publishedLessonId='learner-'+identity)
        return copy.deepcopy(lesson)


class LessonGenerationTest(unittest.TestCase):
    def setUp(self):
        self.questions = questions()
        self.plan = make_plan(self.questions, 'http://127.0.0.1:8080', 'c1-mix-v1', 20261203)

    def validate(self, plan=None, source=None):
        validate_plan(plan or self.plan, source or self.questions, 'http://127.0.0.1:8080', 'c1-mix-v1', 20261203, 15, DEFAULT_PREFIX)

    def run_publish(self, api):
        existing = existing_plan_lessons(api, self.plan)
        with contextlib.redirect_stdout(io.StringIO()):
            return publish(api, self.plan, existing)

    def test_75_lessons_have_15_to_20_unique_questions_with_balanced_reuse(self):
        self.validate()
        self.assertEqual(len(self.plan['lessons']), 75)
        for area in AREAS:
            items = [q for q in self.plan['lessons'] if q['area']==area]
            self.assertTrue(all(15 <= len(q['questionIds']) <= 20 for q in items))
            self.assertTrue(all(len(q['questionIds']) == len(set(q['questionIds'])) for q in items))
            self.assertEqual(len(set(i for q in items for i in q['questionIds'])), 80)
            counts=Counter(i for q in items for i in q['questionIds'])
            self.assertGreater(sum(counts.values()),80)
            self.assertLessEqual(max(counts.values())-min(counts.values()),1)

    def test_duplicate_within_a_lesson_and_out_of_range_size_are_rejected(self):
        changed=copy.deepcopy(self.plan)
        changed['lessons'][0]['questionIds'][1]=changed['lessons'][0]['questionIds'][0]
        changed['sha256']=digest(changed)
        with self.assertRaises(RuntimeError): self.validate(plan=changed)
        changed=copy.deepcopy(self.plan)
        changed['lessons'][0]['questionIds']=changed['lessons'][0]['questionIds'][:14]
        changed['sha256']=digest(changed)
        with self.assertRaises(RuntimeError): self.validate(plan=changed)

    def test_custom_fixed_sizes_and_small_pool_do_not_duplicate_within_lesson(self):
        source=self.questions[:15]
        batches=partition(source,15,42)
        self.assertTrue(all(len(batch)==15 and len({q['id'] for q in batch})==15 for batch in batches))
        for size in (15,20):
            batches=partition(self.questions[:80],15,42,size,size)
            self.assertTrue(all(len(batch)==size for batch in batches))
        with self.assertRaises(ValueError): partition(source,15,42,20,15)
        with self.assertRaises(ValueError): partition(source,15,42,15,51)

    def test_large_pool_is_covered_without_exceeding_max_size(self):
        batches=partition(self.questions[:80],4,42)
        self.assertTrue(all(len(batch)==20 for batch in batches))
        self.assertEqual(len({q['id'] for batch in batches for q in batch}),80)
        with self.assertRaises(RuntimeError): partition(self.questions[:80],3,42)

    def test_legacy_format_1_plan_can_resume_and_transfer_unchanged(self):
        legacy=copy.deepcopy(self.plan)
        legacy['format']=1
        for key in ('minQuestionsPerLesson','maxQuestionsPerLesson','allowQuestionReuse'): legacy.pop(key)
        for area in AREAS:
            source=[q['id'] for q in self.questions if q['content']['area']==area]
            offset=0
            for i,lesson in enumerate(q for q in legacy['lessons'] if q['area']==area):
                size=6 if i < 5 else 5
                lesson['questionIds']=source[offset:offset+size]; offset+=size
        legacy['sha256']=digest(legacy)
        self.validate(plan=legacy)
        rebound=transfer_plan(legacy,self.questions,'http://localhost:8080')
        validate_plan(rebound,self.questions,'http://localhost:8080','c1-mix-v1',20261203,15,DEFAULT_PREFIX)

    def test_size_settings_are_pinned_by_plan(self):
        with self.assertRaises(RuntimeError):
            validate_plan(self.plan,self.questions,self.plan['baseUrl'],'c1-mix-v1',20261203,15,DEFAULT_PREFIX,16,20)

    def test_seed_is_repeatable_and_input_order_does_not_change_plan(self):
        self.assertEqual(self.plan, make_plan(list(reversed(self.questions)), self.plan['baseUrl'], 'c1-mix-v1', 20261203))
        for lesson in self.plan['lessons']:
            learner_text = lesson['title'] + lesson['objective'] + lesson['topicTitle']
            self.assertNotIn('c1-mix', learner_text)
            self.assertNotIn('seed', learner_text)
        other = make_plan(self.questions, self.plan['baseUrl'], 'c1-mix-v1', 42)
        self.assertNotEqual(other['lessons'], self.plan['lessons'])

    def test_only_approved_c1_pack_families_are_selected(self):
        extra = copy.deepcopy(self.questions[:3])
        extra[0]['content']['level']='B2'; extra[1]['status']='DRAFT'; extra[2]['questionKey']='unrelated'
        self.assertEqual(eligible(extra, DEFAULT_PREFIX), [])
        newer = copy.deepcopy(self.questions[0]); newer['id']='new'; newer['reviewedAt']='2026-12-03T02:00:00Z'
        unique = latest_families(self.questions+[newer])
        self.assertEqual(len(unique),400)
        self.assertIn('new', [q['id'] for q in unique])

    def test_too_few_questions_fails_before_any_writes(self):
        with self.assertRaises(RuntimeError):
            make_plan(self.questions[75:], self.plan['baseUrl'], 'c1-mix-v1', 20261203)

    def test_source_content_or_approval_changes_stop_publication(self):
        changed = copy.deepcopy(self.questions); changed[0]['content']['knowledgeTitle']='edited'
        with self.assertRaises(RuntimeError): self.validate(source=changed)
        changed = copy.deepcopy(self.questions); changed[0]['status']='DRAFT'
        with self.assertRaises(RuntimeError): self.validate(source=changed)

    def test_plan_hash_and_duplicate_coverage_are_rejected(self):
        changed = copy.deepcopy(self.plan); changed['lessons'][0]['questionIds'][0]='missing'
        with self.assertRaises(RuntimeError): self.validate(plan=changed)
        changed['sha256']=digest(changed)
        with self.assertRaises(RuntimeError): self.validate(plan=changed)

    def test_publication_is_repeatable_without_new_lessons(self):
        api = MemoryApi()
        self.assertEqual(len(self.run_publish(api)),75)
        self.assertEqual(len(api.lessons),75)
        writes = api.writes
        self.assertEqual(len(self.run_publish(api)),75)
        self.assertEqual(api.writes,writes)
        self.assertTrue(all(q['status']=='PUBLISHED' for q in api.lessons.values()))

    def test_committed_creation_after_timeout_is_resumed(self):
        api = MemoryApi(); api.fail_after_create=True
        with self.assertRaises(RuntimeError): self.run_publish(api)
        self.assertEqual(len(api.lessons),1)
        self.run_publish(api)
        self.assertEqual(len(api.lessons),75)
        self.assertTrue(all(q['status']=='PUBLISHED' for q in api.lessons.values()))

    def test_conflicting_existing_lesson_stops_before_any_more_writes(self):
        api = MemoryApi(); self.run_publish(api)
        api.lessons['75']['content']['title']='Manual edit'
        writes = api.writes
        with self.assertRaises(RuntimeError): self.run_publish(api)
        self.assertEqual(api.writes,writes)

    def test_transfer_rebinds_local_ids_versions_and_preserves_grouping(self):
        target = copy.deepcopy(self.questions)
        for q in target: q['id']='ubuntu-'+q['id']; q['publishedVersionId']='ubuntu-'+q['publishedVersionId']
        rebound = transfer_plan(self.plan,target,'http://localhost:8080')
        validate_plan(rebound,target,'http://localhost:8080','c1-mix-v1',20261203,15,DEFAULT_PREFIX)
        for old,new in zip(self.plan['lessons'],rebound['lessons']):
            self.assertEqual(new['questionIds'], ['ubuntu-'+q for q in old['questionIds']])
        target[0]['content']['knowledgeTitle']='different content'
        with self.assertRaises(RuntimeError): transfer_plan(self.plan,target,'http://localhost:8080')

    def test_exported_report_and_csv_cover_75_lessons_with_reuse(self):
        api=MemoryApi(); result=self.run_publish(api)
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/'plan.json'
            report=write_results(path,self.plan,result)
            self.assertEqual(json.loads(report.read_text())['planSha256'],self.plan['sha256'])
            with path.with_suffix('.csv').open(encoding='utf-8-sig',newline='') as file:
                rows=list(csv.DictReader(file))
            self.assertEqual(len(rows),75)
            self.assertEqual(sum(int(r['question_count']) for r in rows),sum(len(q['questionIds']) for q in self.plan['lessons']))
            self.assertTrue(all(15 <= int(r['question_count']) <= 20 for r in rows))
            self.assertTrue(all(r['published_lesson_id'] for r in rows))


if __name__ == '__main__':
    unittest.main()
