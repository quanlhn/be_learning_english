"""Builds data/lesson-pack-v*/lessons/*.json and audio/ from the reviewed text files in source/.

Usage: python -I scripts/build_lesson_pack.py --assets <dic-asset directory> [--pack data/lesson-pack-v1]
Every quoted piece of evidence must occur verbatim in its passage or transcript, otherwise the build stops.
"""
import argparse, collections, csv, hashlib, json, random, re, shutil, subprocess, sys, wave
from pathlib import Path

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parent.parent
AREAS = {'grammar': 'GRAMMAR', 'pron': 'PRONUNCIATION', 'reading': 'READING', 'listening': 'LISTENING', 'vocab': 'VOCABULARY'}
TOPICS = {
    'GRAMMAR': ['tenses:Thì của động từ', 'verb-forms:Khuyết thiếu, bị động và dạng V-ing', 'nouns-comparison:Danh từ, mạo từ và so sánh',
                'conditionals:Câu điều kiện và điều ước', 'clauses-linkers:Mệnh đề, tường thuật và từ nối', 'emphasis:Đảo ngữ và nhấn mạnh',
                'academic-writing:Văn viết học thuật'],
    'PRONUNCIATION': ['vowels:Phân biệt nguyên âm', 'consonants:Phân biệt phụ âm', 'final-sounds:Âm cuối', 'word-stress:Trọng âm từ',
                      'connected-speech:Nối âm và rút gọn', 'shadowing:Nhại theo mẫu', 'spelling-sound:Chữ viết và cách đọc'],
    'READING': ['people:Con người', 'places:Địa điểm', 'culture-science:Văn hóa và khoa học', 'life-health:Sự sống và sức khỏe',
                'earth-space:Trái Đất và vũ trụ', 'classics:Văn bản kinh điển', 'mind-society:Tâm lý và xã hội', 'work-design:Công việc và thiết kế',
                'vietnam:Việt Nam'],
    'LISTENING': ['life-culture:Đời sống và văn hóa', 'word-use:Cách dùng từ và ngữ pháp', 'idioms:Thành ngữ', 'history:Lịch sử',
                  'nature-science:Thiên nhiên và khoa học', 'work-study:Công việc và học tập', 'mind-society:Tâm lý và xã hội'],
    'VOCABULARY': ['food:Ăn uống', 'home-city:Nhà cửa và đô thị', 'health:Sức khỏe', 'leisure:Sở thích và giải trí', 'work-money:Công việc và tiền bạc',
                   'shopping-clothes:Mua sắm và trang phục', 'education-language:Giáo dục và ngôn ngữ', 'technology-media:Công nghệ và truyền thông',
                   'nature-environment:Thiên nhiên và môi trường', 'people-relationships:Con người và quan hệ', 'society-culture:Xã hội và văn hóa',
                   'science-space:Khoa học và vũ trụ', 'travel-time:Du lịch và thời gian', 'collocations:Kết hợp từ', 'idioms:Thành ngữ'],
}
# source/ uses finer labels; learners see topics with enough lessons to practise.
GROUPS = {
    'GRAMMAR': {'modals': 'verb-forms', 'passive': 'verb-forms', 'verb-patterns': 'verb-forms', 'nouns': 'nouns-comparison', 'comparison': 'nouns-comparison',
                'clauses': 'clauses-linkers', 'linkers': 'clauses-linkers', 'reported-speech': 'clauses-linkers', 'cohesion': 'academic-writing', 'academic-style': 'academic-writing'},
    'PRONUNCIATION': {},
    'READING': {'language': 'culture-science', 'history': 'culture-science', 'science': 'culture-science', 'health': 'life-health', 'nature': 'life-health'},
    'LISTENING': {'daily-life': 'life-culture', 'travel': 'life-culture', 'communication': 'life-culture', 'culture': 'life-culture', 'vocabulary-use': 'word-use',
                  'grammar-talk': 'word-use', 'nature': 'nature-science', 'earth-space': 'nature-science', 'technology': 'nature-science'},
    'VOCABULARY': {},
}
ABBREVIATIONS = re.compile(r'(?:\b(?:Mr|Mrs|Ms|Dr|St|Jr|vs|etc|No|e\.g|i\.e|p\.m|a\.m|c\.p)|\b[A-Z])\.$')
errors = []
# Later packs shuffle the options in the file itself and list their lessons after those of earlier packs.
shuffled, first_position, version = False, 0, 1


def fields(text): return [part.strip() for part in text.split(' | ')]
def straight(text): return text.replace('’', "'").replace('‘', "'").replace('“', '"').replace('”', '"')
def parts(values, prefix): return [{'id': f'{prefix}{i + 1}', 'text': value} for i, value in enumerate(values)]
def seeded(text): return random.Random(hashlib.sha256(text.encode()).hexdigest())


def sentences(paragraph):
    result, start = [], 0
    for match in re.finditer(r'[.!?…]+["\')\]]*\s+(?=["\'(\[]?[A-Z0-9])', paragraph):
        piece = paragraph[start:match.end()].strip()
        if ABBREVIATIONS.search(piece): continue
        result.append(piece); start = match.end()
    if paragraph[start:].strip(): result.append(paragraph[start:].strip())
    return result


def locate(paragraphs, snippet, where):
    """Returns (paragraph index, sentence) for a snippet that must occur verbatim, ignoring case."""
    needle = straight(snippet).lower()
    for index, paragraph in enumerate(paragraphs):
        for sentence in sentences(paragraph):
            if needle in straight(sentence).lower(): return index, sentence
        if needle in straight(paragraph).lower(): return index, paragraph
    errors.append(f'{where}: evidence not found: {snippet}')
    return 0, paragraphs[0]


def read_source(path):
    lesson = None
    for number, line in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
        line = line.strip()
        if not line: continue
        if line.startswith('# '):
            if lesson: yield lesson
            lesson = {'head': fields(line[2:]), 'rows': [], 'where': f'{path.name}:{number}'}
        else: lesson['rows'].append((line[0], line[1:].lstrip(' |').rstrip(), f'{path.name}:{number}'))
    if lesson: yield lesson


def rules(text=(), option=None, orders=(), evidence=(), segment=None):
    return {'acceptedText': list(text), 'correctOptionIds': [option] if option else [], 'acceptedOrders': list(orders),
            'correctEvidenceIds': list(evidence), 'errorSegmentId': segment, 'caseSensitive': False, 'ignoreTerminalPunctuation': True}


def question(template, kind, instruction, text, rule, explanation, **extra):
    prompt = {'instruction': instruction, 'text': text}
    for name in ('context', 'options', 'tiles', 'sentences', 'errorSegments'):
        if name in extra: prompt[name] = extra[name]
    definition = {'type': kind, 'prompt': prompt, 'rules': rule, 'explanation': explanation, 'example': extra.get('example'),
                  'transcript': extra.get('transcript'), 'hint': extra.get('hint')}
    return {'templateKey': template, 'title': text.replace('\n', ' ')[:150], 'definition': definition, 'segments': extra.get('segments', []),
            'audio': extra.get('audio'), 'audioCredit': extra.get('credit'), 'locale': extra.get('locale')}


def answers(text, where, stem=''):
    values = [value.strip() for value in text.split(' / ') if value.strip()]
    if not values: errors.append(f'{where}: no accepted answer')
    for value in list(values):
        if '$' in stem and re.fullmatch(r'[\d,]+', value): values.append('$' + value)
    return list(dict.fromkeys(values))


def theory(rows):
    card = {'points': [], 'examples': [], 'pitfalls': [], 'words': []}
    for kind, body, where in rows:
        if kind == 'R':
            title, text = body.split(' :: ', 1); card['points'].append({'title': title, 'body': text})
        elif kind == 'V':
            english, vietnamese = body.split(' = ', 1); card['examples'].append({'english': english, 'vietnamese': vietnamese})
        elif kind == 'X':
            wrong, rest = body.split(' > ', 1); right, reason = rest.split(' :: ', 1)
            card['pitfalls'].append({'wrong': wrong, 'right': right, 'reason': reason})
        elif kind == 'K':
            for entry in body.split(' ; '):
                term, meaning = entry.split(' = ', 1); card['words'].append({'term': term.strip(), 'ipa': None, 'meaning': meaning.strip()})
    return card


def choice(template, instruction, text, values, explanation, where, **extra):
    if len({value.lower() for value in values}) != len(values): errors.append(f'{where}: repeated option')
    right = values[0]
    if shuffled: values = list(values); seeded(text + '|' + right).shuffle(values)
    return question(template, 'SINGLE_CHOICE', instruction, text, rules(option=f'o{values.index(right) + 1}'), explanation, options=parts(values, 'o'), **extra)


def grammar(lesson):
    key, level, topic, title, objective = lesson['head']
    card, items = theory(lesson['rows']), []
    hint = f"{card['points'][0]['title']}: {card['points'][0]['body']}"
    for kind, body, where in lesson['rows']:
        if kind in 'RVX': continue
        f = fields(body)
        if len(f) != {'C': 6, 'G': 3, 'O': 2, 'F': 3}[kind]: errors.append(f'{where}: {len(f)} fields'); continue
        if kind == 'C':
            full = f[0].replace('___', f[1], 1) if f[0].count('___') == 1 and f[1] != 'no article' else None
            items.append(choice('GRAMMAR_CHOICE', 'Chọn phương án đúng.', f[0], f[1:5], f[5], where, example=full, hint=hint))
        elif kind == 'G':
            accepted = answers(f[1], where, f[0])
            full = re.sub(r'\s*\([^)]*\)', '', f[0]).replace('___', accepted[0], 1)
            items.append(question('GRAMMAR_CLOZE', 'TEXT_INPUT', 'Điền vào chỗ trống. Từ trong ngoặc là gợi ý.', f[0], rules(accepted), f[2],
                                  example=full[0].upper() + full[1:], hint=hint))
        elif kind == 'O':
            tiles = [tile.strip() for tile in f[0].split(' / ')]
            order = list(range(len(tiles)))
            seeded(body).shuffle(order)
            if order == sorted(order): order.reverse()
            shown = [{'id': f't{position + 1}', 'text': tiles[original]} for position, original in enumerate(order)]
            correct = [f't{order.index(original) + 1}' for original in range(len(tiles))]
            sentence = ' '.join(tiles)
            sentence = sentence if sentence[-1] in '.?!' else sentence + '.'
            items.append(question('GRAMMAR_ORDER', 'SENTENCE_ORDER', 'Bấm các thẻ theo đúng thứ tự, dùng hết tất cả các thẻ.', 'Xếp thành một câu hoàn chỉnh.',
                                  rules([sentence], orders=[correct]), f[1], tiles=shown, example=sentence, hint=hint))
            items[-1]['title'] = sentence[:150]
        else:
            segments = [segment.strip() for segment in re.split(r'\s*/\s*', f[0])]
            wrong = [i for i, segment in enumerate(segments) if '*' in segment]
            if len(wrong) != 1: errors.append(f'{where}: mark one wrong segment'); continue
            marked = segments[wrong[0]]
            piece = re.search(r'\*(.+?)\*', marked).group(1)
            before, after = marked.split(f'*{piece}*')
            clean = []
            for i, segment in enumerate(segments):  # keep the wrong words as their own segment
                clean += [segment] if i != wrong[0] else [part.strip() for part in (before, piece, after) if part.strip()]
            index = clean.index(piece)
            accepted = answers(f[1], where, f[0])
            fixed = ' '.join(accepted[0] if i == index else part for i, part in enumerate(clean))
            items.append(question('GRAMMAR_CORRECTION', 'ERROR_CORRECTION', 'Chọn phần sai rồi viết lại phần đó cho đúng.', ' '.join(clean),
                                  rules(accepted, segment=f'e{index + 1}'), f[2], errorSegments=parts(clean, 'e'), example=fixed[0].upper() + fixed[1:], hint=hint))
    return finish('GRAMMAR', key, level, topic, title, objective, 10, card, [], items, shared=title)


def vocabulary(lesson):
    """Words, collocations and idioms: every question names the entry it practises, so review can swap questions of one entry."""
    key, level, topic, title, objective = lesson['head']
    card, items, entries = theory(lesson['rows']), [], {}
    for kind, body, where in lesson['rows']:
        if kind == 'W':
            term, ipa, meaning = fields(body); entries[term] = meaning
            card['words'].append({'term': term, 'ipa': None if ipa == '-' else f'/{ipa}/', 'meaning': meaning})
    for kind, body, where in lesson['rows']:
        if kind in 'RVXW': continue
        f = fields(body)
        if len(f) != {'M': 7, 'C': 7, 'A': 3, 'G': 4}.get(kind): errors.append(f'{where}: {len(f)} fields'); continue
        term = f[0]
        if term not in entries: errors.append(f'{where}: {term} is not on the theory card'); continue
        if kind in 'CG' and f[1].count('___') != 1: errors.append(f'{where}: one gap expected')
        meaning = f'Nghĩa cần tìm: {entries[term]}.'
        if kind == 'M':
            items.append(choice('VOCAB_EN_VI', 'Đoán nghĩa theo ngữ cảnh.', f'"{term}" trong câu sau nghĩa là gì? {f[1]}', f[2:6], f[6], where, example=f[1]))
        elif kind == 'C':
            items.append(choice('VOCAB_VI_EN', 'Chọn từ hoặc cụm từ hợp với câu.', f[1], f[2:6], f[6], where, example=f[1].replace('___', f[2]), hint=meaning))
        elif kind == 'A':
            letters = list(term.lower())
            if not term.isalpha(): errors.append(f'{where}: word assembly needs a single word'); continue
            seeded(body).shuffle(letters)
            if ''.join(letters) == term.lower(): letters.reverse()
            items.append(question('VOCAB_ASSEMBLY', 'WORD_ASSEMBLY', 'Ghép các chữ cái thành từ đúng.', f'{f[1]} ({len(letters)} chữ cái)', rules([term.lower()]), f[2],
                                  tiles=parts(letters, 't'), hint=f'Từ bắt đầu bằng chữ "{term[0].lower()}".'))
        else:
            accepted = answers(f[2], where, f[1])
            full = re.sub(r'\s*\([^)]*\)', '', f[1]).replace('___', accepted[0], 1)
            items.append(question('VOCAB_CLOZE', 'TEXT_INPUT', 'Điền vào chỗ trống. Phần trong ngoặc là gợi ý.', f[1], rules(accepted), f[3],
                                  example=full[0].upper() + full[1:], hint=meaning))
        items[-1]['entry'] = term
    unused = set(entries) - {item['entry'] for item in items}
    if unused: errors.append(f"{lesson['where']}: no question for {', '.join(sorted(unused))}")
    sources = [{'kind': 'WORD', 'key': term.lower(), 'title': term, 'credit': None, 'url': None} for term in entries]
    return finish('VOCABULARY', key, level, topic, title, objective, 8, card, sources, items)


def pronunciation(lesson, speech):
    key, level, topic, title, objective = lesson['head']
    card, items, words = theory(lesson['rows']), [], []
    hint = f"{card['points'][0]['title']}: {card['points'][0]['body']}"
    pairs = collections.defaultdict(dict)
    for kind, body, where in lesson['rows']:
        if kind == 'P': f = fields(body); pairs[f[0]][f[3]] = stressed(f[4])
    for kind, body, where in lesson['rows']:
        if kind in 'RVX': continue
        f = fields(body); voice = ('Zira', 'David')[len(items) % 2]
        common = {'hint': hint, 'credit': f'Giọng đọc tổng hợp Microsoft {voice}'}
        if kind == 'S':
            syllables = [part.lstrip('*') for part in f[1].split('-')]
            right = next(i for i, part in enumerate(f[1].split('-')) if part.startswith('*'))
            shapes = ['-'.join('ˈ' + part.upper() if i == j else part.lower() for j, part in enumerate(syllables)) for i in range(len(syllables))]
            shapes.insert(0, shapes.pop(right)); words.append(f[0])
            items.append(choice('PRONUNCIATION_CHOICE', 'Nghe và chọn cách đặt trọng âm chính.', f'Trọng âm chính của từ "{f[0]}" rơi vào đâu?', shapes,
                                f'"{f[0]}" đọc là /{f[2]}/. {f[3]}', where, example=f[0],
                                audio=speech.word(f[0], voice, f[2] if f[4:] == ['ipa'] else None), **common))  # "ipa" when the voice misreads the word
        elif kind == 'P':
            label = {'n': 'Danh từ', 'v': 'Động từ', 'a': 'Tính từ'}; other = next(name for name in pairs[f[0]] if name != f[3])
            values = [f'{label[f[3]]}: {pairs[f[0]][f[3]]}', f'{label[other]}: {pairs[f[0]][other]}']
            ipa = f[2] if f[3] == 'v' else f[1]; words.append(f[0])
            items.append(choice('PRONUNCIATION_CHOICE', 'Nghe trọng âm để đoán từ loại.', f'Bạn nghe "{f[0]}" ở dạng nào?', values,
                                f'Bạn nghe /{ipa}/. {f[5]}', where, example=f[0], audio=speech.word(f[0], voice, ipa), **common))
        elif kind == 'M':
            words += f[:2]
            items.append(choice('PRONUNCIATION_CHOICE', 'Nghe và chọn từ bạn nghe thấy.', 'Bạn nghe thấy từ nào? ' + ' / '.join(sorted(f[:2])), f[:2],
                                f'Bạn nghe "{f[0]}" /{f[2]}/, không phải "{f[1]}" /{f[3]}/. {f[4]}', where, example=f[0], audio=speech.word(f[0], voice), **common))
        elif kind == 'D':
            items.append(choice('PRONUNCIATION_CHOICE', 'Nghe cả câu và chọn câu bạn nghe thấy.', 'Bạn nghe thấy câu nào?', f[:3],
                                f'Người đọc nói: "{f[0]}" {f[3]}', where, example=f[0], audio=speech.word(f[0], voice), **common))
            items[-1]['title'] = f[0]
        elif kind in 'NE':
            labels = ['/s/', '/z/', '/ɪz/'] if kind == 'N' else ['/t/', '/d/', '/ɪd/']
            labels.remove(f[1]); words.append(f[0])
            items.append(choice('PRONUNCIATION_CHOICE', 'Nghe và chọn cách đọc của đuôi từ.', f'Đuôi của "{f[0]}" đọc là gì?', [f[1]] + labels,
                                f'"{f[0]}" đọc là /{f[2]}/. {f[3]}', where, example=f[0], audio=speech.word(f[0], voice), **common))
        elif kind == 'Q':  # free question about one recording: spoken text, IPA or -, question, right answer, wrong answers, explanation
            if len(f) < 6: errors.append(f'{where}: {len(f)} fields'); continue
            if ' ' not in f[0]: words.append(f[0])
            items.append(choice('PRONUNCIATION_CHOICE', 'Nghe và chọn đáp án đúng.', f[2], f[3:-1], f[-1], where, example=f[0],
                                audio=speech.word(f[0], voice, None if f[1] == '-' else f[1]), **common))
        elif kind == 'H':
            lines = [fields(part) for part in body.split(' ;; ')]
            audio, spans = speech.passage([line[0] for line in lines], voice)
            segments = [{'startMs': a, 'endMs': b, 'text': line[0], 'focusNote': line[1]} for (a, b), line in zip(spans, lines)]
            text = ' '.join(line[0] for line in lines)
            items.append(question('PRONUNCIATION_SHADOWING', 'SELF_RECORDING', 'Nghe từng câu, nhại theo rồi ghi âm để tự so sánh.', text, None,
                                  'Hoạt động tự đánh giá: so sánh nhịp, trọng âm và âm cuối của bạn với bản mẫu.', transcript=text, segments=segments,
                                  audio=audio, locale='en-US', **common))
        else: errors.append(f'{where}: unknown row {kind}')
    sources = [{'kind': 'WORD', 'key': word.lower(), 'title': word, 'credit': None, 'url': None} for word in dict.fromkeys(words)]
    return finish('PRONUNCIATION', key, level, topic, title, objective, 8 if topic == 'shadowing' else 6, card, sources, items, shared=title)


def stressed(text): return '-'.join('ˈ' + part[1:].upper() if part.startswith('*') else part for part in text.split('-'))


SPOKEN = {'Đông Sơn': 'Dong Son', 'phở': 'fuh'}  # Vietnamese words the English voices spell out or misread; learners still see the real spelling


def original(lesson, area, speech):
    """A text or script written for this pack: P rows are its paragraphs or turns, a Y row gives each speaker a voice."""
    slug, level, topic, title, objective = lesson['head']
    paragraphs = [body for kind, body, _ in lesson['rows'] if kind == 'P']
    item = {'title': title, 'url': None, 'credit': 'Bài đọc do Claude (AI) viết cho ứng dụng', 'duration': 0, 'file': None}
    if area == 'LISTENING':
        voices = dict(entry.split(' = ') for entry in next(body for kind, body, _ in lesson['rows'] if kind == 'Y').split(' ; '))
        spoken, readers = [], []
        for paragraph in paragraphs:
            name, colon, words = paragraph.partition(': ')
            if colon and name in voices: spoken.append(words); readers.append(voices[name])
            else: spoken.append(paragraph); readers.append(next(iter(voices.values())))
        for word, sound in SPOKEN.items(): spoken = [text.replace(word, sound) for text in spoken]
        item['credit'] = f"Kịch bản do Claude (AI) viết; giọng đọc tổng hợp Microsoft {', '.join(sorted(set(readers)))}"
        item['file'], spans = speech.passage(spoken, readers); item['duration'] = spans[-1][1]
    return f'v{version}-{slug}', level, topic, title, objective, item, paragraphs


def comprehension(lesson, area, assets, counters, speech):
    head = lesson['head']
    if any(kind == 'P' for kind, _, _ in lesson['rows']):
        source, level, topic, title, objective, item, paragraphs = original(lesson, area, speech)
    elif area == 'READING':
        source, span, level, topic, title, objective = head
        item = assets[source]; body = [p.strip() for p in item['text'].splitlines() if p.strip()]
        chosen = []
        for piece in span.split(','):
            first, _, last = piece.partition('-'); chosen += range(int(first), int(last or first) + 1)
        paragraphs = [body[i - 1].lstrip('# ').strip() for i in chosen]
    else:
        source, level, topic, title, objective = head
        item = assets[source]; paragraphs = [p.strip() for p in item['text'].splitlines() if p.strip()]
    counters[source] += 1
    key = f"{area.lower()}-{re.sub('[^a-z0-9]+', '-', source.lower()).strip('-')}-{counters[source]}"
    text = '\n\n'.join(paragraphs); items = []
    for kind, body, where in lesson['rows']:
        if kind in 'KPYRVX': continue
        f = fields(body); expected = {'C': 7, 'E': 7, 'T': 4, 'L': 4}[kind]
        if len(f) != expected: errors.append(f'{where}: {len(f)} fields, expected {expected}'); continue
        index, evidence = locate(paragraphs, f[-2], where)
        extra = {'example': evidence}
        if area == 'READING':
            extra['context'] = text
            extra['hint'] = 'Tìm lại thông tin ở nửa đầu bài đọc.' if index < len(paragraphs) / 2 else 'Tìm lại thông tin ở nửa sau bài đọc.'
        else:
            position = straight(text).lower().find(straight(evidence).lower()) / max(1, len(text))
            extra['transcript'] = text; extra['audio'] = item.get('file') or f'{source}.wav'; extra['credit'] = item['credit']; extra['locale'] = None
            extra['hint'] = f"Nghe lại phần {'đầu' if position < .34 else 'giữa' if position < .67 else 'cuối'} của bài."
        if kind == 'C':
            items.append(choice(f'{area}_CHOICE', 'Đọc bài và chọn đáp án đúng.' if area == 'READING' else 'Nghe và chọn đáp án đúng.', f[0], f[1:5], f[6], where, **extra))
        elif kind == 'E':
            around = [s for p in paragraphs for s in sentences(p)]
            at = around.index(evidence) if evidence in around else 0
            if evidence not in around: errors.append(f'{where}: evidence spans several sentences')
            first = max(0, min(at - 4 - seeded(body).randrange(3), len(around) - 9)); window = around[first:first + 9]
            marks = parts(window, 's'); values = f[1:5]
            if len({value.lower() for value in values}) != len(values): errors.append(f'{where}: repeated option')
            if shuffled: seeded(f[0] + '|' + f[1]).shuffle(values)
            items.append(question('READING_EVIDENCE', 'READING_EVIDENCE', 'Chọn đáp án, rồi chọn câu trong bài chứng minh đáp án đó.', f[0],
                                  rules(option=f'o{values.index(f[1]) + 1}', evidence=[m['id'] for m in marks if m['text'] == evidence]), f[6], options=parts(values, 'o'), sentences=marks, **extra))
        elif kind == 'T':
            items.append(question('READING_TEXT', 'TEXT_INPUT', 'Trả lời ngắn bằng thông tin trong bài.', f[0], rules(answers(f[1], where, f[0])), f[3], **extra))
        else:
            items.append(question('LISTENING_CLOZE', 'TEXT_INPUT', 'Nghe và điền vào chỗ trống.', f[0], rules(answers(f[1], where, f[0])), f[3], **extra))
    words = len(text.split())
    minutes = round(words / 130 + len(items) * .7) if area == 'READING' else round(item['duration'] / 60000 * 2 + len(items) * .5)
    source_row = {'kind': 'TEXT' if area == 'READING' else 'AUDIO', 'key': source, 'title': item['title'][:300], 'credit': item['credit'], 'url': item['url']}
    return finish(area, key, level, topic, title, objective, max(5, minutes), theory(lesson['rows']), [source_row], items)


unused_places = collections.defaultdict(list)

def spread(key, group, items):
    """Gives the right answers of a lesson all four places in turn; chance alone leaves short lessons lopsided."""
    draw, places = seeded(key), unused_places[group]
    for item in items:
        options, rule = item['definition']['prompt'].get('options') or [], item['definition']['rules'] or {}
        if len(options) != 4 or not rule.get('correctOptionIds'): continue
        if not places: places.extend(draw.sample(range(4), 4))
        right = next(part['text'] for part in options if part['id'] == rule['correctOptionIds'][0])
        values = [part['text'] for part in options if part['text'] != right]; values.insert(places.pop(), right)
        item['definition']['prompt']['options'] = parts(values, 'o'); rule['correctOptionIds'] = [f'o{values.index(right) + 1}']


positions = collections.Counter()

def finish(area, key, level, topic, title, objective, minutes, card, sources, items, shared=None):
    names = [entry.split(':', 1) for entry in TOPICS[area]]
    topic = GROUPS[area].get(topic, topic)
    order = next((i for i, (name, _) in enumerate(names) if name == topic), None)
    if order is None: errors.append(f'{key}: unknown topic {topic}'); order = 0
    positions[area, level, topic] += 1
    prefix = area.lower()
    if version > 3: spread(key, (area, level), items)
    for number, item in enumerate(items, 1):
        item['knowledgeKey'] = f'{prefix}:{key}' if shared else f'{prefix}:{key}:{number}'
        item['knowledgeTitle'] = (shared or title)[:200]
        if 'entry' in item:
            entry = item.pop('entry'); item['knowledgeTitle'] = entry[:200]
            item['knowledgeKey'] = f"{prefix}:{key}:{re.sub('[^a-z0-9]+', '-', entry.lower()).strip('-')}"
            if len(item['knowledgeKey']) > 120: errors.append(f'{key} #{number}: knowledge key is too long')
        text = item['definition']['explanation']
        shown = [item['definition']['prompt']['text'], text] + [part['text'] for name in ('options', 'tiles', 'errorSegments') for part in item['definition']['prompt'].get(name, [])]
        if any('|' in value or '*' in value for value in shown): errors.append(f'{key} #{number}: markup left in the text')
        if len(text) < 45: errors.append(f'{key} #{number}: explanation is too short')
    return {'key': key if key.startswith(prefix) else f'{prefix}-{key}', 'area': area, 'level': level, 'topicKey': topic, 'topicTitle': names[order][1],
            'topicPosition': order + 1, 'lessonPosition': first_position + positions[area, level, topic], 'title': title, 'objective': objective,
            'estimatedMinutes': minutes, 'theory': card, 'sources': sources, 'questions': items}


class Speech:
    """Collects synthesized clips; run() renders the missing ones with the Windows voices."""
    def __init__(self, pack): self.audio, self.cache, self.jobs, self.joined = pack / 'audio', pack / 'tts-cache', {}, []; self.cache.mkdir(exist_ok=True)

    def clip(self, text, voice, ipa=None):
        # The voices read a plain "e" as /eɪ/ and need "ɛ" for the vowel in "bed"; v1 keeps its published recordings.
        if ipa and shuffled: ipa = re.sub('e(?!ɪ)', 'ɛ', ipa).replace('uə', 'ʊə')
        name = hashlib.sha256(f'{voice}|{text}|{ipa}'.encode()).hexdigest()[:20] + '.wav'
        self.jobs[name] = {'file': str(self.cache / name), 'voice': voice, 'text': text, 'ipa': ipa}
        return name

    def word(self, text, voice, ipa=None):
        name = self.clip(text, voice, ipa); target = 'tts-' + name; self.joined.append((target, [name])); return target

    def passage(self, lines, voice):
        names = [self.clip(line, reader) for line, reader in zip(lines, [voice] * len(lines) if isinstance(voice, str) else voice)]
        target = 'tts-' + hashlib.sha256('|'.join(names).encode()).hexdigest()[:20] + '.wav'
        self.joined.append((target, names)); self.run()
        spans, at = [], 0
        for name in names:
            with wave.open(str(self.cache / name)) as clip: length = clip.getnframes() * 1000 // 16000
            spans.append((at, at + length)); at += length + 700
        return target, spans

    def run(self):
        missing = [job for name, job in self.jobs.items() if not (self.cache / name).exists()]
        if missing:
            manifest = self.cache / 'jobs.json'; manifest.write_text(json.dumps(missing, ensure_ascii=False), encoding='utf-8')
            subprocess.run(['powershell', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', str(ROOT / 'scripts/Generate-LessonPackAudio.ps1'), '-Manifest', str(manifest)], check=True)
            manifest.unlink()

    def write(self):
        self.run()
        for target, names in self.joined:
            with wave.open(str(self.audio / target), 'wb') as out:
                out.setnchannels(1); out.setsampwidth(2); out.setframerate(16000)
                for i, name in enumerate(names):
                    with wave.open(str(self.cache / name)) as clip: out.writeframes((b'\0' * 22400 if i else b'') + clip.readframes(clip.getnframes()))


def load(directory, kind):
    rows = {}
    with open(directory / 'manifest.csv', encoding='utf-8-sig', newline='') as file:
        for row in csv.DictReader(file):
            text = directory / row['text_file' if kind == 'text' else 'transcript_file']
            rows[row['id']] = {'title': row['title'], 'credit': row['source_credit'], 'url': row['source_url'], 'text': text.read_text(encoding='utf-8'),
                               'duration': int(row.get('duration_ms') or 0), 'audio': directory / row['audio_file'] if row.get('audio_file') else None}
    return rows


def main():
    global shuffled, first_position, version
    parser = argparse.ArgumentParser(); parser.add_argument('--assets', required=True, type=Path); parser.add_argument('--pack', type=Path, default=ROOT / 'data/lesson-pack-v1')
    options = parser.parse_args(); pack = options.pack.resolve()
    version = int(re.search(r'-v(\d+)$', pack.name).group(1)); shuffled = version > 1; first_position = 100 * (version - 1)
    texts = load(sorted(options.assets.glob('out/reading-pack__*'))[-1], 'text'); sounds = load(sorted(options.assets.glob('out/listening-pack__*'))[-1], 'audio')
    register = options.assets / 'used_sources.csv'
    taken = {}
    if register.exists():
        with open(register, encoding='utf-8-sig', newline='') as file:
            taken = {(row['kind'], row['key']): row['pack'] for row in csv.DictReader(file)}
    for name in ('lessons', 'audio'): shutil.rmtree(pack / name, ignore_errors=True); (pack / name).mkdir()
    speech, counters, lessons = Speech(pack), collections.Counter(), collections.defaultdict(list)
    for path in sorted((pack / 'source').glob('*.txt')):
        skill = path.stem.split('-')[0]
        for lesson in read_source(path):
            if skill == 'grammar': built = grammar(lesson)
            elif skill == 'pron': built = pronunciation(lesson, speech)
            elif skill == 'vocab': built = vocabulary(lesson)
            else: built = comprehension(lesson, AREAS[skill], {**sounds, **texts} if skill == 'reading' else sounds, counters, speech)
            lessons[AREAS[skill]].append(built)
    speech.write()
    used = collections.defaultdict(list)
    for area, values in lessons.items():
        for lesson in values:
            for source in lesson['sources']: used[source['kind'], source['key']].append((area, lesson, source))
    kinds = collections.defaultdict(set)
    for (kind, key), entries in used.items():
        if kind != 'WORD':
            kinds[key].add(kind)
            if taken.get((kind, key), pack.name) != pack.name: errors.append(f'{key}: already used by {taken[kind, key]}')
    errors.extend(f'{key}: used for both reading and listening' for key, value in kinds.items() if len(value) > 1)
    keys = [lesson['key'] for values in lessons.values() for lesson in values]
    errors.extend(f'{key}: duplicate lesson key' for key, count in collections.Counter(keys).items() if count > 1)
    if errors: print('\n'.join(errors)); sys.exit(f'{len(errors)} problem(s); nothing to import.')
    for lesson in lessons['LISTENING']:
        for source in lesson['sources']:
            if source['key'] in sounds: shutil.copyfile(sounds[source['key']]['audio'], pack / 'audio' / f"{source['key']}.wav")
    rows = [{'kind': kind, 'key': key, 'title': entries[0][2]['title'], 'pack': pack.name, 'lessons': ' '.join(sorted({entry[1]['key'] for entry in entries}))}
            for (kind, key), entries in sorted(used.items())]
    kept = [] if not register.exists() else [row for row in csv.DictReader(open(register, encoding='utf-8-sig', newline='')) if row['pack'] != pack.name]
    for target, content in ((pack / 'used-sources.csv', rows), (register, kept + rows)):
        with open(target, 'w', encoding='utf-8-sig', newline='') as file:
            writer = csv.DictWriter(file, ['kind', 'key', 'title', 'pack', 'lessons']); writer.writeheader(); writer.writerows(content)
    for area, values in lessons.items():
        for level in sorted({lesson['level'] for lesson in values}):
            chosen = [lesson for lesson in values if lesson['level'] == level]
            (pack / 'lessons' / f'{area.lower()}-{level.lower()}.json').write_text(json.dumps({'lessons': chosen}, ensure_ascii=False, indent=1), encoding='utf-8', newline='\n')
            print(area, level, len(chosen), 'lessons', sum(len(lesson['questions']) for lesson in chosen), 'questions')
        types = collections.Counter(q['definition']['type'] for lesson in values for q in lesson['questions']); print(' ', area, len(values), dict(types))


main()
