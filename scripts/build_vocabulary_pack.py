"""Builds data/lesson-pack-v3: word lessons for every category, idiom lessons per topic, collocation lessons per pattern.

Usage: python scripts/build_vocabulary_pack.py [--input data/vocabulary-v1] [--pack data/lesson-pack-v3]
Run scripts/prepare_vocabulary_import.py first. The output only depends on the input, so importing it again changes nothing.
Only senses with a Vietnamese meaning are taught. Stops with an error when a category has no lesson.
"""
import argparse, collections, csv, hashlib, itertools, json, random, re, shutil, sys, unicodedata
from pathlib import Path

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parent.parent
LEVELS = ['B1', 'B2', 'C1', 'C2']
SIZE, SMALL = 8, 4
PARTS = {'noun': 'danh từ', 'verb': 'động từ', 'adjective': 'tính từ', 'adverb': 'trạng từ', 'preposition': 'giới từ', 'conjunction': 'liên từ',
         'pronoun': 'đại từ', 'determiner': 'từ hạn định', 'interjection': 'thán từ', 'idiom': 'thành ngữ', 'collocation': 'kết hợp từ', 'phrasal_verb': 'cụm động từ'}
# Topic names of the idiom lists that differ from the topic tree.
LIST_TOPICS = {'Cơ thể': 'body', 'Ăn uống': 'cooking-and-eating', 'Giao tiếp': 'language', 'Công việc và kinh doanh': 'working-life', 'Du lịch': 'holidays',
               'Màu sắc': 'colours-and-shapes', 'Sức khỏe': 'health-problems', 'Khoa học và công nghệ': 'scientific-research', 'Khởi đầu và kết thúc': 'change-cause-and-effect',
               'Thể thao': 'sports-other-sports', 'Môi trường': 'the-environment', 'Trung thực và lừa dối': 'personal-qualities', 'Quyền lực': 'politics',
               'Số lượng và mức độ': 'maths-and-measurement', 'Quyết định': 'preferences-and-decisions', 'Bí mật và riêng tư': 'people-in-society', 'Kiên nhẫn và chờ đợi': 'time'}
CREDITS = {'oxford-topics': ("Oxford Learner's Dictionaries", 'Oxford University Press; nghĩa tiếng Việt do máy dịch', 'https://www.oxfordlearnersdictionaries.com/topic/'),
           'idiom-lists': ('Idiom lists', 'tổng hợp từ các danh sách trên mạng; nghĩa tiếng Việt do máy dịch', None),
           'academic-collocation-list': ('Academic Collocation List', 'Pearson; nghĩa tiếng Việt do máy dịch', 'https://www.eapfoundation.com/vocab/academic/acl/')}
PATTERNS = {('adjective', 'noun'): ('adjective-noun', 'Tính từ + danh từ'), ('verb', 'noun'): ('verb-noun', 'Động từ + danh từ'), ('noun', 'noun'): ('noun-noun', 'Danh từ + danh từ'),
            ('adverb', 'adjective'): ('adverb-adjective', 'Trạng từ + tính từ'), ('adverb', 'past_participle'): ('adverb-participle', 'Trạng từ + phân từ'),
            ('verb', 'adjective'): ('verb-adjective', 'Động từ + tính từ'), ('verb', 'adverb'): ('verb-adverb', 'Động từ và trạng từ'), ('adverb', 'verb'): ('verb-adverb', 'Động từ và trạng từ')}


STOP = set('a an the of in on to for is are be at by with and or not no your my his its as it from up out off one do have get go sb sth someone something'.split())


def read(path):
    with open(path, encoding='utf-8-sig', newline='') as file: return list(csv.DictReader(file))
def slug(text): return re.sub('[^a-z0-9]+', '-', unicodedata.normalize('NFKD', text.lower()).encode('ascii', 'ignore').decode()).strip('-')
def digest(*values): return hashlib.sha256('\n'.join(values).encode()).hexdigest()[:10]
def lower(text): return text[:1].lower() + text[1:] if text[1:2].islower() else text
def plain(text): return re.sub(r'\s+', ' ', re.sub(r'\([^)]*\)', ' ', text)).strip(' ,;.').lower()
def pieces(text): return {plain(piece) for piece in re.split('[,;/]', re.sub(r'\([^)]*\)', '', text)) if plain(piece)}
def cut(text, length): return text if len(text) <= length else text[:length - 1].rsplit(' ', 1)[0] + '…'


ALL_MEANINGS, ALL_SYNONYMS = collections.defaultdict(set), collections.defaultdict(set)
def remember(rows):
    """Every sense of every word, so that no wrong option is right in another of its senses."""
    for row in rows:
        ALL_MEANINGS[row['headword'].lower()] |= pieces(row['meaning_vi'])
        ALL_SYNONYMS[row['headword'].lower()] |= {value.strip().lower() for value in row['synonyms'].split('|') if value.strip()}


# The course follows British spelling; a learner who types the American one is also right.
AMERICAN = [(rf'\b(arm|behavi|cand|clam|col|endeav|fav|ferv|flav|glam|harb|hon|hum|lab|neighb|od|parl|rig|rum|sav|savi|splend|tum|val|vap|vig)our', r'\1or'),
            (r'\b(calib|cent|fib|lit|lust|meag|met|\w*met|\w*lit|sab|somb|spect|\w*theat)re\b', r'\1er'), (r'\b(defen|offen|preten|licen)ce\b', r'\1se'), (r'\bgrey', 'gray'),
            (r'\b(anal|paral)yse', r'\1yze'), (r'\b(cancel|counsel|jewel|label|marvel|model|travel|level|quarrel|signal|tunnel|dial)l(ed|er|ing|ery|ous|or)\b', r'\1\2'),
            (r'\bprogramme\b', 'program'), (r'\b(enrol|fulfil)(?!l)', r'\1l'), (r'\bleukaemi', 'leukemi'), (r'\bmediaeval\b', 'medieval'), (r'\bpractis', 'practic'), (r'\bmanoeuvr', 'maneuver'), (r'\baluminium\b', 'aluminum'), (r'\bmoustache', 'mustache'), (r'\bplough', 'plow'), (r'\bsceptic', 'skeptic'),
            (r'\bmould', 'mold'), (r'\bpyjamas\b', 'pajamas'), (r'\bjewellery\b', 'jewelry'), (r'\btyre', 'tire'), (r'\bcheque', 'check'), (r'\bcosy\b', 'cozy'), (r'\bspecialit(y|ies)\b', r'specialt\1')]
def spellings(term):
    """The headword first, then its other accepted spellings. -ize and -ise are both British."""
    found = [term, *(re.sub(pattern, new, term, flags=re.I) for pattern, new in AMERICAN)]
    found += [re.sub(r'(?<=[a-z]{3})iz(e|es|ed|er|ers|ing|ation|ations)\b', r'is\1', one) for one in found]
    return list(dict.fromkeys(found))


class Item:
    """One thing to learn: a headword with its leading sense in this category, or an idiom, or a collocation."""
    def __init__(self, row, kind, level, others=()):
        self.term, self.meaning, self.definition = row['headword'], row['meaning_vi'].strip(' .'), row['definition_en'].strip()
        self.kind, self.level, self.source = kind, level, row['source_key']
        self.part = row['entry_type'] if row['entry_type'] in ('idiom', 'collocation', 'phrasal_verb') else row['part_of_speech']
        self.example, self.ipa = row['example_en'].strip(), row['ipa_uk'] or row['ipa_us']
        self.patterns = [value for value in row['pattern'].split('|') if value]
        self.synonyms = {value.strip().lower() for value in row['synonyms'].split('|') if value.strip()}
        # Every translated sense of the word in this category is shown on its card.
        self.meanings = list(dict.fromkeys([self.meaning] + [other['meaning_vi'].strip(' .') for other in others if other['meaning_vi'].strip()]))
        self.knowledge = 'vocabulary:v3:' + (slug(self.term)[:60] or 'x') + '-' + digest(self.term, self.part, self.definition or self.meaning)
        self.pieces, self.words = pieces(self.meaning), set(re.findall(r'\w+', plain(self.meaning)))
        self.gap = self.find_gap(); self.blank = None; self.seen, self.hidden = set(), set()

    def find_gap(self):
        """The example with the headword taken out, when it stands there once and unchanged."""
        found = list(re.finditer(rf"(?<![\w'-]){re.escape(self.term)}(?![\w'-])", self.example, re.I)) if self.example else []
        if len(found) != 1: return None
        # "an ___" would rule out most of the options.
        return re.sub(r'\b([Aa])n? ___', lambda one: one[1] + '/' + one[1].lower() + 'n ___', self.example[:found[0].start()] + '___' + self.example[found[0].end():])

    def every(self): return self.pieces | ALL_MEANINGS[self.term.lower()]
    def alike(self): return self.synonyms | ALL_SYNONYMS[self.term.lower()]
    def told(self): return bool(re.search(rf"(?<!\w){re.escape(self.term.lower())}(?!\w)", self.meaning.lower()))

    def label(self): return PARTS.get(self.part, '')

    def clashes(self, other):
        """True when the two could both answer one question."""
        if self.term.lower() == other.term.lower() or self.pieces & other.every() or other.pieces & self.every(): return True
        if self.term.lower() in other.alike() or other.term.lower() in self.alike() or self.synonyms & other.synonyms: return True
        if self.definition and self.definition.lower() == other.definition.lower(): return True
        # "trốn" inside "trốn học": the shorter meaning is also true of the other word.
        if any(f' {one} ' in f' {two} ' or f' {two} ' in f' {one} ' for one in self.pieces for two in other.pieces): return True
        small, large = sorted((self.words, other.words), key=len)
        return bool(small) and len(small & large) >= .75 * len(small) and (len(small) > 1 or len(large) <= 2)


def distractors(item, pools, rng, usable=lambda other: True):
    chosen = []
    for pool in pools:
        candidates = [other for other in pool if other.part == item.part and usable(other)]
        rng.shuffle(candidates)
        for other in candidates:
            if len(chosen) == 3: return chosen
            if not item.clashes(other) and not any(other.clashes(one) for one in chosen): chosen.append(other)
    return chosen


def question(template, kind, instruction, text, item, explanation, rng, options=None, right=None, accepted=(), tiles=None, order=None, example=None, hint=None, title=None):
    prompt = {'instruction': instruction, 'text': text}; correct = []; orders = []
    if options:
        parts = [right] + options if right else list(options); rng.shuffle(parts)
        prompt['options'] = [{'id': f'o{index}', 'text': value} for index, value in enumerate(parts, 1)]
        ids = {part['text']: part['id'] for part in prompt['options']}
        if right: correct = [ids[right]]
        if order: orders = [[ids[value] for value in order]]
    if tiles: prompt['tiles'] = [{'id': f't{index}', 'text': value} for index, value in enumerate(tiles, 1)]
    return {'templateKey': template, 'title': cut(title or text, 160),
            'definition': {'type': kind, 'prompt': prompt, 'rules': {'acceptedText': list(accepted), 'correctOptionIds': correct, 'acceptedOrders': orders, 'correctEvidenceIds': [],
                                                                     'errorSegmentId': None, 'caseSensitive': False, 'ignoreTerminalPunctuation': True},
                           'explanation': explanation, 'example': example, 'transcript': None, 'hint': hint},
            'segments': [], 'audio': None, 'audioCredit': None, 'locale': None,
            'knowledgeKey': item.knowledge if item else None, 'knowledgeTitle': cut(item.term, 200) if item else None}


def explain(item):
    label = item.label(); text = f'"{item.term}"' + (f' ({label})' if label else '') + f' nghĩa là "{item.meaning}".'
    if item.definition: text += f' Định nghĩa tiếng Anh: {item.definition}.'.replace('..', '.')
    elif item.blank: text += ' Hãy nhớ cả cụm, vì tiếng Anh thường dùng hai từ này cùng nhau.'
    return text if len(text) >= 45 else text + ' Hãy đọc lại từ này cùng câu ví dụ để nhớ lâu hơn.'


def en_vi(item, pools, rng):
    others = distractors(item, pools, rng)
    if len(others) < 3: return None
    asked = f'"{item.term}" trong câu sau nghĩa là gì? {item.example}' if item.gap else f'"{item.term}" nghĩa là gì?'
    return question('VOCAB_EN_VI', 'SINGLE_CHOICE', 'Chọn nghĩa đúng.', asked, item, explain(item), rng, [other.meaning for other in others], item.meaning,
                    example=item.example or None, hint=item.definition or None)

def definition(item, pools, rng):
    words = [word for word in re.findall('[a-z]+', item.term.lower()) if word not in STOP]
    if not item.definition or any(re.search(rf"\b{word if len(word) < 5 else word[:max(4, len(word) - 3)]}", item.definition.lower()) for word in words): return None
    others = distractors(item, pools, rng, lambda other: other.definition)
    if len(others) < 3: return None
    return question('VOCAB_DEFINITION', 'SINGLE_CHOICE', 'Chọn từ hoặc cụm từ đúng với định nghĩa.', item.definition, item, explain(item), rng, [other.term for other in others], item.term,
                    example=item.example or None, hint=f'Nghĩa tiếng Việt: {item.meaning}.')

def cloze(item, pools, rng):
    # The learner must not have read the sentence or the word before.
    if not item.gap or len(item.term) > 30 or item.example in item.seen or item.told() or len(item.term) < 2 or re.search(rf"(?<!\w){re.escape(item.term)}(?!\w)", item.gap, re.I): return None
    item.hidden.add(item.example)
    return question('VOCAB_CLOZE', 'TEXT_INPUT', 'Điền vào chỗ trống. Phần trong ngoặc là gợi ý.', f'{item.gap} ({item.term[0]}…: {item.meaning})', item, explain(item), rng,
                    accepted=spellings(item.term), example=item.example, hint=f'Từ cần điền có {len(item.term)} ký tự.')

def vi_en(item, pools, rng):
    others = distractors(item, pools, rng)
    if len(others) < 3: return None
    gap = item.gap if item.example not in item.seen else None
    if gap: item.hidden.add(item.example)
    text = f'{gap} (nghĩa cần tìm: {item.meaning})' if gap else f'Từ hoặc cụm từ nào nghĩa là "{item.meaning}"?'
    return question('VOCAB_VI_EN', 'SINGLE_CHOICE', 'Chọn từ hoặc cụm từ phù hợp.', text, item, explain(item), rng, [other.term for other in others], item.term,
                    example=item.example or None, hint=f'Bắt đầu bằng chữ "{item.term[0]}".')

def assembly(item, pools, rng):
    if not re.fullmatch('[a-z]{4,12}', item.term) or item.told(): return None
    letters = list(item.term)
    for _ in range(20):
        rng.shuffle(letters)
        if ''.join(letters) != item.term: break
    else: return None
    return question('VOCAB_ASSEMBLY', 'WORD_ASSEMBLY', 'Ghép các chữ cái thành từ đúng.', f'{item.meaning} ({len(letters)} chữ cái)', item, explain(item), rng, accepted=[item.term],
                    tiles=letters, example=item.example or None, hint=f'Từ bắt đầu bằng chữ "{item.term[0]}".')

def partner(item, pools, rng):
    """The missing word of an idiom or collocation."""
    if not item.blank: return None
    used, distinct = {item.blank.lower()}, []
    for pool in pools:
        distinct.append([])
        for other in rng.sample(pool, len(pool)):
            if other.blank and other.blank.lower() not in used and not item.fits(other.blank): used.add(other.blank.lower()); distinct[-1].append(other)
    others = [other.blank for other in distractors(item, distinct, rng)]
    if len(others) < 3: return None
    text = re.sub(rf"(?<![\w'-]){re.escape(item.blank)}(?![\w'-])", '___', item.term, count=1) + f' (nghĩa: {item.meaning})'
    return question('VOCAB_PARTNER', 'SINGLE_CHOICE', 'Chọn từ còn thiếu trong cụm.', text, item, explain(item), rng, others, item.blank, example=item.example or None,
                    hint=f'Từ còn thiếu bắt đầu bằng chữ "{item.blank[0]}".')

def matching(key, items, rng):
    chosen = []
    for item in items:
        if len(chosen) < 5 and not any(item.clashes(one) for one in chosen): chosen.append(item)
    if len(chosen) < 3: return None
    meanings = [item.meaning for item in chosen]
    result = question('VOCAB_MATCHING', 'MATCHING', 'Nối mỗi từ với nghĩa đúng.', 'Nối từng từ hoặc cụm từ với nghĩa tiếng Việt của nó.', None,
                      'Đọc to từng từ cùng nghĩa của nó một lượt để nhớ theo cặp.', rng, meanings, tiles=[item.term for item in chosen],
                      order=meanings, title='Nối từ với nghĩa: ' + ', '.join(item.term for item in chosen))
    result['knowledgeKey'] = f'vocabulary:v3:match:{key}'[:120]; result['knowledgeTitle'] = cut('Nối nghĩa: ' + ', '.join(item.term for item in chosen), 200)
    return result


ROTATION = {'WORD': [en_vi, cloze, definition, assembly, vi_en], 'IDIOM': [en_vi, partner, definition, vi_en], 'COLLOCATION': [partner, en_vi, vi_en]}


def lesson(kind, level, items, topic, position, number, total, everyone):
    """topic: key, title, parent key, parent title, group title"""
    key = f"{kind.lower()}-v3-{topic['key']}"
    key = (key if len(key) <= 80 else key[:70].rstrip('-') + '-' + digest(key)) + f'-{level.lower()}-{digest(*sorted(item.term for item in items))[:6]}'
    rng = random.Random(key); questions = []; pools = [items, everyone['near'], everyone['far']]
    first = matching(key + '-1', items[:5], rng)
    if first: questions.append(first)
    makers = ROTATION[kind]; seen, hidden = set(), set()
    for item in items: item.seen, item.hidden = seen, hidden
    for turn in range(2 if len(items) < 6 else 1):
        for index, item in enumerate(items):
            asked = {entry['templateKey'] for entry in questions if entry['knowledgeKey'] == item.knowledge}
            for offset in range(len(makers)):
                made = makers[(index + number + turn + offset) % len(makers)](item, pools, rng)
                if made and made['templateKey'] not in asked:
                    questions.append(made)
                    if item.example: seen.add(item.example)
                    break
            else:
                if not asked: raise SystemExit(f'No question for {item.term} in {key}')
            if len(questions) >= 11 and turn: break
    if len(items) > 6:
        second = matching(key + '-2', items[::-1][:5], rng)
        if second: questions.append(second)
    points = []
    for item in items:
        if item.patterns: points.append({'title': item.term, 'body': 'Cấu trúc: ' + ', '.join(item.patterns[:3]) + '.'})
        elif len(item.synonyms) and kind == 'WORD': points.append({'title': item.term, 'body': 'Từ gần nghĩa: ' + ', '.join(sorted(item.synonyms)[:4]) + '.'})
    words = []
    for item in items:
        word = {'term': item.term, 'ipa': item.ipa or None, 'meaning': '; '.join(item.meanings[:4])}
        if item.label(): word['partOfSpeech'] = item.label()
        if item.example and item.example not in hidden: word['example'] = item.example
        words.append(word)
    noun = {'WORD': 'từ', 'IDIOM': 'thành ngữ', 'COLLOCATION': 'kết hợp từ'}[kind]
    return {'key': key, 'area': 'VOCABULARY', 'level': level, 'topicKey': topic['key'], 'topicTitle': topic['title'], 'topicPosition': position, 'lessonPosition': 1000 + number,
            'title': topic['title'] + (f' · Bài {number}' if total > 1 else ''), 'objective': cut(f'Học {len(items)} {noun}: ' + ', '.join(item.term for item in items) + '.', 480),
            'estimatedMinutes': max(5, len(questions)), 'theory': {'points': points[:4], 'examples': [], 'pitfalls': [], 'words': words},
            'sources': [{'kind': 'WORD', 'key': item.term[:120], 'title': item.term[:120], 'credit': None, 'url': None} for item in items]
                       + [{'kind': 'TEXT', 'key': source, 'title': CREDITS[source][0], 'credit': CREDITS[source][1], 'url': CREDITS[source][2]} for source in sorted({item.source for item in items})], 'questions': questions,
            'kind': kind, 'parentTopicKey': topic['parentKey'], 'parentTopicTitle': topic['parentTitle'], 'topicGroupTitle': topic['group']}


def chunks(items, order):
    """Lessons of 4 to 8 items of one level; a level with fewer items joins its neighbour. order keeps related items together."""
    levels = {level: [item for item in items if item.level == level] for level in LEVELS}
    for level in LEVELS:
        if 0 < len(levels[level]) < SMALL:
            index = LEVELS.index(level); near = [other for other in sorted(LEVELS, key=lambda one: (abs(LEVELS.index(one) - index), LEVELS.index(one))) if other != level and levels[other]]
            if near: levels[near[0]] += levels[level]; levels[level] = []
    for level in LEVELS:
        chosen = sorted(levels[level], key=order)
        count = -(-len(chosen) // SIZE)
        for index in range(count):
            part = chosen[index * len(chosen) // count:(index + 1) * len(chosen) // count]
            if part: yield level, part


def build(kind, topics, near):
    lessons = []; far = list({id(item): item for _, items in topics for item in items}.values()); random.Random(1).shuffle(far); far = {part: list(group)[:400] for part, group in itertools.groupby(sorted(far, key=lambda item: item.part), key=lambda item: item.part)}
    for position, (topic, items) in enumerate(topics):
        parts = list(chunks(items, near)); everyone = {'near': items, 'far': [other for part in {item.part for item in items} for other in far[part]]}
        for number, (level, part) in enumerate(parts, 1): lessons.append(lesson(kind, level, part, topic, topic.get('position', 100 + position), number, len(parts), everyone))
    return lessons


def learner_level(levels, lowest='B1'):
    """Lessons only exist for B1 to C2: easier and unlabelled words go to the lowest one."""
    return max(min((level for level in levels if level in LEVELS), default=lowest) if all(level in LEVELS for level in levels) else lowest, lowest)


def word_topics(rows, tree):
    topics = {node['key']: node for node in tree if node['level'] == 'topic'}; groups = {node['key']: node for node in tree if node['level'] == 'category'}
    found = collections.defaultdict(lambda: collections.defaultdict(list)); idioms = collections.defaultdict(list)
    for row in rows:
        for name in filter(None, dict.fromkeys(row['topic'].split('|'))):
            if row['meaning_vi'].strip(): (idioms[name].append(row) if row['entry_type'] == 'idiom' else found[name][row['headword'].lower()].append(row))
    result = []
    for node in (node for node in tree if node['level'] == 'sublist'):
        parent = topics[node['parent']]; name = node['name_vi']; words = dict(found[name])
        if len(words) < SMALL:  # A category that is made of idioms still gets a word lesson.
            for row in idioms[name]: words.setdefault(row['headword'].lower(), []).append(row)
        items = []
        for senses in words.values():
            senses.sort(key=lambda row: (row['entry_type'] != 'word', int(row['sense_no'])))
            items.append(Item(senses[0], 'WORD', learner_level([row['english_level'] for row in senses]), senses[1:]))
        result.append(({'key': slug(node['key']), 'title': name, 'parentKey': 'topic-' + slug(node['parent']), 'parentTitle': parent['name_vi'], 'group': groups[parent['parent']]['name_vi']}, items))
    return result


def idiom_topics(oxford, lists, tree, assigned):
    topics = [node for node in tree if node['level'] == 'topic']; groups = {node['key']: node['name_vi'] for node in tree if node['level'] == 'category'}
    parents = {node['name_vi']: node['parent'] for node in tree if node['level'] == 'sublist'}; names = {node['name_vi']: node['key'] for node in topics} | LIST_TOPICS
    found = collections.defaultdict(dict); taught = set()
    def same(text): return re.sub(r"\b(sb|sth|somebody|someone|something|one|oneself|a|an|the|be|your)\b('s)?", '', text.lower().replace('’', "'")).split()
    for row in oxford + lists:
        if row['entry_type'] != 'idiom' or not row['meaning_vi'].strip(): continue
        identity = ' '.join(same(row['headword'])) or row['headword'].lower()
        labels = [label for label in row['topic'].split('|') if label]
        if row['source_key'] == 'oxford-topics': keys = list(dict.fromkeys(parents[label] for label in labels))
        else:
            if identity in taught: continue
            keys = list(dict.fromkeys(names[label] for label in labels)) or [assigned.get(row['headword'], '')]
        taught.add(identity)
        item = Item(row, 'IDIOM', learner_level([row['english_level']], 'C1') if row['english_level'] in ('C1', 'C2', '') else max(row['english_level'], 'B1'))
        words = [word for word in re.findall(r"[A-Za-z][A-Za-z'-]*", item.term) if word.lower() not in STOP and len(word) > 2 and len(re.findall(rf"(?<![\w'-]){re.escape(word)}(?![\w'-])", item.term)) == 1]
        # Headings such as "last Monday, etc." have no single missing word.
        item.blank = words[-1] if words and len(item.term.split()) > 1 and not re.search(r'\betc\b|…', item.term) else None; item.fits = lambda word: False
        for key in keys: found[key].setdefault(identity, item)
    result = []
    for node in topics:
        items = list(found[node['key']].values())
        if 0 < len(items) < SMALL:
            for identity, item in found[node['key']].items(): found[''].setdefault(identity, item)
        elif items: result.append(({'key': 'idiom-' + slug(node['key']), 'title': node['name_vi'], 'parentKey': None, 'parentTitle': None, 'group': groups[node['parent']]}, items))
    if found['']: result.append(({'key': 'idiom-general', 'title': 'Thành ngữ thông dụng khác', 'parentKey': None, 'parentTitle': None, 'group': None}, list(found[''].values())))
    return result


def collocation_topics(rows, details, oxford):
    levels = collections.defaultdict(set)
    for row in oxford: levels[row['headword'].lower()].add(row['english_level'])
    known = {row['headword']: row for row in details}; phrases = {row['headword'].lower() for row in rows}
    meanings = {row['headword']: row for row in rows}; groups = collections.defaultdict(list)
    for name, row in meanings.items():
        if not row['meaning_vi'].strip(): continue
        detail = known[name]; key, title = PATTERNS[detail['pos_1'], detail['pos_2']]
        words = [learner_level(levels.get(detail[word].lower(), {'C1'})) for word in ('word_1', 'word_2')]
        item = Item(row, 'COLLOCATION', max(words + ['B2']))
        item.part = 'collocation:' + key
        # The noun or main word has one clear answer; adverbs such as greatly and considerably do not.
        base = detail['word_1'] if detail['pos_2'] == 'adverb' else detail['word_2']; item.base = base.lower()
        exact = re.findall(rf"(?<![\w'-]){re.escape(base)}(?![\w'-])", item.term, re.I); item.blank = exact[0] if len(exact) == 1 else None
        item.fits = lambda word, term=item.term, blank=item.blank: blank and term.lower().replace(blank.lower(), word.lower()) in phrases
        item.label = lambda: 'kết hợp từ'
        groups[key, title].append(item)
    result = []
    for (key, title), items in sorted(groups.items(), key=lambda group: -len(group[1])):
        # Ranges of first letters with about eighty items each.
        letters = collections.Counter(item.base[0] for item in items); ranges = [[]]
        for letter in sorted(letters):
            if ranges[-1] and sum(letters[one] for one in ranges[-1]) + letters[letter] > 100: ranges.append([])
            ranges[-1].append(letter)
        if len(ranges) > 1 and sum(letters[one] for one in ranges[-1]) < SMALL: ranges[-2] += ranges.pop()
        for part in ranges:
            name = part[0].upper() + ('–' + part[-1].upper() if len(part) > 1 else '')
            result.append(({'key': f'collocation-{key}' + (f'-{part[0]}-{part[-1]}' if len(ranges) > 1 else ''), 'title': f'{title}: {name}' if len(ranges) > 1 else title,
                            'parentKey': f'collocation-{key}', 'parentTitle': title, 'group': 'Kết hợp từ học thuật'}, [item for item in items if item.base[0] in part]))
    return result


def verify(lessons, topics, kind):
    """Each promise of the pack, checked on the result."""
    problems = []; by_topic = collections.defaultdict(list)
    for entry in lessons: by_topic[entry['topicKey']].append(entry)
    for topic, items in topics:
        taught = {word['term'].lower() for entry in by_topic[topic['key']] for word in entry['theory']['words']}
        if not by_topic[topic['key']]: problems.append(f"{topic['key']}: no lesson")
        problems += [f"{topic['key']}: {item.term} is not taught" for item in items if item.term.lower() not in taught]
    for entry in lessons:
        where = entry['key']; asked = {question['knowledgeKey'] for question in entry['questions']}
        if not re.fullmatch('[a-z0-9-]{1,100}', where) or not re.fullmatch('[a-z0-9-]{1,80}', entry['topicKey']): problems.append(f'{where}: invalid key')
        if not SMALL <= len(entry['theory']['words']) <= SIZE or not SMALL <= len(entry['questions']) <= 12: problems.append(f"{where}: {len(entry['theory']['words'])} words, {len(entry['questions'])} questions")
        if len(asked) < len(entry['theory']['words']): problems.append(f'{where}: a word has no question')
        for number, made in enumerate(entry['questions'], 1):
            options = made['definition']['prompt'].get('options') or []; texts = [plain(option['text']) for option in options]
            if len(set(texts)) != len(texts) or not all(texts): problems.append(f'{where} #{number}: repeated or empty option')
            if made['definition']['type'] == 'SINGLE_CHOICE' and len(options) != 4: problems.append(f'{where} #{number}: {len(options)} options')
            if len(made['definition']['explanation']) < 45: problems.append(f'{where} #{number}: short explanation')
            if '|' in json.dumps(made, ensure_ascii=False): problems.append(f'{where} #{number}: raw separator')
    return problems


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--input', type=Path, default=ROOT / 'data/vocabulary-v1'); parser.add_argument('--pack', type=Path, default=ROOT / 'data/lesson-pack-v3')
    parser.add_argument('--partial', action='store_true', help='report problems but keep the pack; for a translation that is not finished')
    options = parser.parse_args(); one = lambda pattern: read(sorted(options.input.glob(pattern))[-1])
    tree, oxford, lists, collocations = read(options.input / 'topic_map.csv'), one('vocab-v1__oxford-topics__*.csv'), one('vocab-v1__idiom-lists__*.csv'), one('vocab-v1__academic-collocation-list__*.csv')
    assigned = {row['headword']: row['topic_key'] for row in read(options.input / 'assigned_topics.csv')}
    everything, problems = {}, []; remember(oxford + lists + collocations)
    alphabet = lambda item: (item.part, item.term.lower())
    for kind, topics, order in (('WORD', word_topics(oxford, tree), alphabet), ('IDIOM', idiom_topics(oxford, lists, tree, assigned), lambda item: item.term.lower()),
                                ('COLLOCATION', collocation_topics(collocations, one('collocation-v1__*.csv'), oxford), lambda item: (item.base, item.term.lower()))):
        made = build(kind, topics, order); everything[kind] = made; found = verify(made, topics, kind); problems += found
        print(f"{kind}: {len(topics)} topics, {len(made)} lessons, {sum(len(entry['questions']) for entry in made)} questions, {sum(len(items) for _, items in topics)} items, {len(found)} problems")
        print('  levels', dict(sorted(collections.Counter(entry['level'] for entry in made).items())), 'types', dict(collections.Counter(made_one['templateKey'] for entry in made for made_one in entry['questions'])))
    keys = collections.Counter(entry['key'] for made in everything.values() for entry in made); problems += [f'{key}: used twice' for key, count in keys.items() if count > 1]
    for problem in problems[:30]: print('PROBLEM', problem)
    if problems and not options.partial: raise SystemExit(f'{len(problems)} problems; nothing was written.')
    shutil.rmtree(options.pack / 'lessons', ignore_errors=True); (options.pack / 'lessons').mkdir(parents=True)
    for kind, made in everything.items():
        for index in range(0, len(made), 200):
            (options.pack / 'lessons' / f'{kind.lower()}-{index // 200 + 1:02}.json').write_text(json.dumps({'lessons': made[index:index + 200]}, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')


if __name__ == '__main__': main()
