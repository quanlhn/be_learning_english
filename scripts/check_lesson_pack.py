"""Checks a built lesson pack without a database. Exits with 1 when a rule is broken.

Usage: python -I scripts/check_lesson_pack.py [--pack data/lesson-pack-v2] [--against data/lesson-pack-v1 ...] [--sources <dic-asset>]
The format rules repeat AuthoringValidator, QuestionCodec and QuestionGrader, so a pack that passes here is expected to import.
It proves that stored answers are consistent with the data, not that they are correct English: that needs a person to read them.
"""
import argparse, collections, html, json, re, sys
from pathlib import Path

sys.stdout.reconfigure(encoding='utf-8')
ROOT = Path(__file__).resolve().parent.parent
TEMPLATES = {'VOCAB_EN_VI': ('VOCABULARY', 'SINGLE_CHOICE'), 'VOCAB_VI_EN': ('VOCABULARY', 'SINGLE_CHOICE'), 'VOCAB_ASSEMBLY': ('VOCABULARY', 'WORD_ASSEMBLY'),
             'VOCAB_CLOZE': ('VOCABULARY', 'TEXT_INPUT'), 'GRAMMAR_CHOICE': ('GRAMMAR', 'SINGLE_CHOICE'), 'GRAMMAR_CLOZE': ('GRAMMAR', 'TEXT_INPUT'),
             'GRAMMAR_ORDER': ('GRAMMAR', 'SENTENCE_ORDER'), 'GRAMMAR_CORRECTION': ('GRAMMAR', 'ERROR_CORRECTION'),
             'PRONUNCIATION_CHOICE': ('PRONUNCIATION', 'SINGLE_CHOICE'), 'PRONUNCIATION_SHADOWING': ('PRONUNCIATION', 'SELF_RECORDING'),
             'READING_CHOICE': ('READING', 'SINGLE_CHOICE'), 'READING_EVIDENCE': ('READING', 'READING_EVIDENCE'), 'READING_TEXT': ('READING', 'TEXT_INPUT'),
             'LISTENING_CHOICE': ('LISTENING', 'SINGLE_CHOICE'), 'LISTENING_CLOZE': ('LISTENING', 'TEXT_INPUT')}
VIETNAMESE = re.compile('[ăâđêôơưàáảãạằắẳẵặầấẩẫậèéẻẽẹềếểễệìíỉĩịòóỏõọồốổỗộờớởỡợùúủũụừứửữựỳýỷỹỵ]', re.I)
MAX_LONGEST, MIN_POSITION, MAX_POSITION, NEAR = .40, .15, .35, .80
LENGTHS = {'READING': {'B1': (170, 320), 'B2': (250, 420), 'C1': (320, 560), 'C2': (380, 700)},
           'LISTENING': {'B1': (130, 300), 'B2': (180, 380), 'C1': (230, 480), 'C2': (280, 600)}}
MAX_COPIED, RUN = .60, 5  # a run of five words or more that makes up 60% of the sentence
errors, warnings = [], []


def load(pack):
    lessons = []
    for path in sorted((pack / 'lessons').glob('*.json')): lessons += json.loads(path.read_text(encoding='utf-8'))['lessons']
    return lessons


def normal(text): return re.sub(r'[.!?]+$', '', ' '.join(text.replace('’', "'").replace('‘', "'").split()).lower()).rstrip()


def stem(question):
    prompt = question['definition']['prompt']
    if prompt.get('tiles') and question['definition']['type'] == 'SENTENCE_ORDER': return normal(question['definition']['example'])
    return normal(prompt['text'] + (' ' + question['audio'] if question.get('audio') else ''))


def words(text): return frozenset(re.findall(r"[\w']+", re.sub(r'\([^)]*\)', '', text.lower())))


def grade(definition):
    """Submits the stored answer the way the learner's client would and applies QuestionGrader's rules."""
    prompt, rules, kind = definition['prompt'], definition['rules'], definition['type']
    ids = lambda name: [part['id'] for part in prompt.get(name) or []]
    if kind == 'SINGLE_CHOICE': return len(rules['correctOptionIds']) == 1 and rules['correctOptionIds'][0] in ids('options')
    if kind == 'READING_EVIDENCE':
        return rules['correctOptionIds'][0] in ids('options') and bool(rules['correctEvidenceIds']) and set(rules['correctEvidenceIds']) <= set(ids('sentences'))
    accepted = [normal(value) for value in rules['acceptedText']]
    if not accepted or not all(accepted) or len(accepted) > 20: return False
    if kind == 'WORD_ASSEMBLY':
        letters = sorted(part['text'].lower() for part in prompt['tiles'])
        return all(len(letter) == 1 and letter.strip() for letter in letters) and all(sorted(value) == letters for value in accepted)
    if kind == 'SENTENCE_ORDER':
        texts = {part['id']: part['text'] for part in prompt['tiles']}; orders = rules['acceptedOrders']
        return bool(orders) and all(sorted(order) == sorted(texts) for order in orders) and normal(' '.join(texts[i] for i in orders[0])) in accepted
    if kind == 'ERROR_CORRECTION':
        wrong = {part['id']: part['text'] for part in prompt['errorSegments']}.get(rules['errorSegmentId'])
        return wrong is not None and normal(wrong) not in accepted
    return True


def check(lesson, question, number):
    where = f"{lesson['key']} #{number}"
    def need(valid, message):
        if not valid: errors.append(f'{where}: {message}')
    definition = question['definition']; prompt = definition['prompt']; kind = definition['type']
    need(TEMPLATES.get(question['templateKey']) == (lesson['area'], kind), 'template does not match the skill or type')
    need(re.fullmatch('[A-Za-z0-9:_-]{1,120}', question['knowledgeKey']), 'invalid knowledge key')
    need(0 < len(question['title']) <= 160 and 0 < len(question['knowledgeTitle']) <= 200, 'title length')
    need(prompt['instruction'].strip() and prompt['text'].strip(), 'empty instruction or text')
    need(len(json.dumps(definition, ensure_ascii=False)) < 60000, 'too large')
    for name in ('options', 'tiles', 'sentences', 'errorSegments'):
        parts = prompt.get(name) or []
        need(len(parts) <= 50 and len({part['id'] for part in parts}) == len(parts) and all(re.fullmatch('[A-Za-z0-9_-]{1,80}', part['id']) and part['text'].strip() for part in parts), f'invalid {name}')
    audio = lesson['area'] in ('LISTENING', 'PRONUNCIATION')
    need(bool(question.get('audio')) == audio, 'audio does not match the skill')
    explanation = definition.get('explanation') or ''
    need(len(explanation) >= 45 and VIETNAMESE.search(explanation), 'explanation is missing, too short or not Vietnamese')
    if kind == 'SELF_RECORDING': return
    need(not re.search(r'đáp án [A-D]\b|phương án [A-D]\b', explanation), 'explanation names an option letter, but options are shuffled')
    need(grade(definition), 'the stored answer is not graded as correct')
    if kind == 'SINGLE_CHOICE':
        texts = [normal(part['text']) for part in prompt['options']]
        need(2 <= len(texts) <= 8 and len(set(texts)) == len(texts), 'options must be 2 to 8 different texts')
        right = next(part['text'] for part in prompt['options'] if part['id'] in definition['rules']['correctOptionIds'])
        if question['templateKey'] in ('VOCAB_VI_EN', 'GRAMMAR_CHOICE') and '___' in prompt['text'] and len(right) > 4 and re.search(rf'\b{re.escape(right.lower())}\b', prompt['text'].lower()):
            warnings.append(f'{where}: the answer "{right}" is already in the sentence')
    if kind == 'TEXT_INPUT':
        need(prompt['text'].count('___') == 1 or lesson['area'] == 'READING', 'one gap expected')
        # "(r…: …)" promises the first letter of every accepted answer.
        promised = re.search(r'([a-z])…', prompt['text'])
        if promised: need(all(normal(value).startswith(promised[1]) for value in definition['rules']['acceptedText']), 'an accepted answer does not start with the promised letter')


def tokens(text): return re.findall(r"[a-z0-9']+", text.replace('’', "'").replace('‘', "'").lower())


def check_copies(lessons, sources):
    """Compares every sentence with the idiom pages and the dictionary pages of the taught words; both were only meant to supply words."""
    pages, dictionary = list((sources / 'raw').glob('*.html')), sources / 'cache/definition'
    if not pages or not dictionary.is_dir():
        print(f'Copied sentences: SKIPPED, no source pages in {sources}'); return
    sentences, taught = [], set()
    for lesson in lessons:
        if lesson['area'] == 'PRONUNCIATION': continue
        for word in lesson['theory']['words'] or []: taught.update(tokens(word['term']))
        sentences += [(f"{lesson['key']} #{number}", question['definition']['example']) for number, question in enumerate(lesson['questions'], 1) if question['definition'].get('example')]
        sentences += [(f"{lesson['key']} theory", example['english']) for example in theory_sentences(lesson)]
    taught -= {'a', 'the', 'of', 'in', 'on', 'to', 'for', 'is', 'your', 'someone', 'something', "someone's"}
    pages += [path for path in dictionary.rglob('*') if path.is_file() and re.sub(r'[_\d]+$', '', path.name.split('.')[0]).split('-')[0] in taught]
    grams = collections.defaultdict(set)
    for index, (_, sentence) in enumerate(sentences):
        own = tokens(sentence)
        for start in range(len(own) - RUN + 1): grams[tuple(own[start:start + RUN])].add(index)
    best, total = {}, 0
    for path in pages:
        for groups in re.findall(r'<span class="x"[^>]*>(.*?)</span>\s*</li>|<td[^>]*>(.*?)</td>|<(?:li|p|em)\b[^>]*>(.*?)</(?:li|p|em)>', path.read_text(encoding='utf-8', errors='ignore'), flags=re.S):
            original = ' '.join(html.unescape(re.sub(r'<[^>]+>', '', ''.join(groups))).split())
            if not 12 < len(original) < 220: continue
            total += 1; other = tokens(original)
            for index in {index for start in range(len(other) - RUN + 1) for index in grams.get(tuple(other[start:start + RUN]), ())}:
                length = longest_run(tokens(sentences[index][1]), other)
                if length > best.get(index, (0, ''))[0]: best[index] = length, original
    copied = {index: found for index, found in best.items() if found[0] >= MAX_COPIED * len(tokens(sentences[index][1]))}
    print(f'Copied sentences: {len(copied)} of {len(sentences)} share at least {MAX_COPIED:.0%} of their words in a row with one of {total} sentences on {len(pages)} source pages')
    for index, (length, original) in copied.items(): errors.append(f'{sentences[index][0]}: copied from a source page: {sentences[index][1]} <- {original}')


def theory_sentences(lesson): return lesson['theory']['examples'] + [{'english': item['right']} for item in lesson['theory']['pitfalls']]


def longest_run(one, other):
    best, previous = 0, [0] * (len(other) + 1)
    for word in one:
        current = [0] * (len(other) + 1)
        for place, candidate in enumerate(other, 1):
            if word == candidate: current[place] = previous[place - 1] + 1; best = max(best, current[place])
        previous = current
    return best


def share(part, whole): return f'{part}/{whole} ({part / whole:.0%})' if whole else '0'


def main():
    parser = argparse.ArgumentParser(); parser.add_argument('--pack', type=Path, default=ROOT / 'data/lesson-pack-v2')
    parser.add_argument('--against', type=Path, nargs='*', default=[ROOT / 'data/lesson-pack-v1'])
    parser.add_argument('--sources', type=Path, default=ROOT.parent.parent / 'dic-asset')
    options = parser.parse_args(); lessons = load(options.pack); previous = [lesson for pack in options.against for lesson in load(pack)]
    pairs = [(lesson, question, number) for lesson in lessons for number, question in enumerate(lesson['questions'], 1)]
    for lesson in lessons:
        where, theory = lesson['key'], lesson['theory']
        if not re.fullmatch('[a-z0-9-]{1,100}', where): errors.append(f'{where}: invalid lesson key')
        if lesson['level'] not in ('B1', 'B2', 'C1', 'C2') or not re.fullmatch('[a-z0-9-]{1,80}', lesson['topicKey']): errors.append(f'{where}: invalid level or topic')
        if not 0 < len(lesson['title']) <= 160 or not lesson['objective']: errors.append(f'{where}: title or objective')
        if not 4 <= len(lesson['questions']) <= 12: errors.append(f"{where}: {len(lesson['questions'])} questions, expected 4 to 12")
        texts = lesson['area'] in ('READING', 'LISTENING')  # these cards hold a strategy and key words instead of example sentences
        if not theory['points'] or (len(theory['words'] or []) < 5 if texts else not theory['examples']): errors.append(f'{where}: theory card is incomplete')
        if lesson['area'] == 'VOCABULARY' and len(theory['words']) != 8: errors.append(f"{where}: {len(theory['words'])} words, expected 8")
        asked = {stem(question) for question in lesson['questions']} | {normal(question['definition'].get('example') or '') for question in lesson['questions']}
        for example in theory_sentences(lesson):
            if normal(example['english']) in asked: errors.append(f"{where}: theory shows the answer of a question: {example['english']}")
        passage = next((question['definition']['prompt'].get('context') or question['definition'].get('transcript') for question in lesson['questions']), None) if texts else None
        if passage and re.search(r'-v\d+-', where):  # written for the pack, so its length and layout are ours to decide
            size, blocks = len(passage.split()), passage.count('\n\n') + 1; low, high = LENGTHS[lesson['area']][lesson['level']]
            if not low <= size <= high: errors.append(f'{where}: {size} words, expected {low} to {high}')
            if blocks < 3: errors.append(f'{where}: the text needs at least three paragraphs')
    for lesson, question, number in pairs: check(lesson, question, number)

    # Duplicates inside the pack and against earlier packs.
    old_keys, old_knowledge = {lesson['key'] for lesson in previous}, {question['knowledgeKey'] for lesson in previous for question in lesson['questions']}
    for key, count in collections.Counter(lesson['key'] for lesson in lessons).items():
        if count > 1 or key in old_keys: errors.append(f'{key}: lesson key is already used')
    for key in {question['knowledgeKey'] for _, question, _ in pairs} & old_knowledge: errors.append(f'{key}: knowledge point is already used by an earlier pack')
    titles = {(lesson['area'], normal(lesson['title'])) for lesson in previous}
    for lesson in lessons:
        if (lesson['area'], normal(lesson['title'])) in titles: errors.append(f"{lesson['key']}: lesson title is already used by an earlier pack")
    terms = collections.defaultdict(list)
    for lesson in lessons:
        if lesson['area'] == 'VOCABULARY':
            for word in lesson['theory']['words']: terms[word['term'].lower()].append(lesson['key'])
    for term, used in terms.items():
        if len(used) > 1: errors.append(f"{term}: taught in {', '.join(used)}")
    seen = collections.defaultdict(list)
    for lesson in previous:
        for number, question in enumerate(lesson['questions'], 1): seen[stem(question)].append(f"{lesson['key']} #{number}")
    old_stems = [(words(text), where[0]) for text, where in seen.items()]
    stems = [(stem(question), f"{lesson['key']} #{number}") for lesson, question, number in pairs]
    for text, where in stems:
        if seen[text]: errors.append(f'{where}: same question as {seen[text][0]}')
        seen[text].append(where)
    # Pronunciation questions share one fixed wording and differ only in the word, so similar text says nothing there.
    fresh = [(words(re.sub(r'^".*?" trong câu sau nghĩa là gì\?', '', text)), where) for text, where in stems if not where.startswith('pronunciation-')]
    for index, (one, where) in enumerate(fresh):
        if len(one) < 4: continue
        for other, place in old_stems + fresh[:index]:
            if len(one & other) >= NEAR * len(one | other): warnings.append(f'{where}: almost the same sentence as {place}')

    # Balance of multiple-choice options.
    print(f'Lessons {len(lessons)}, questions {len(pairs)}')
    table = collections.Counter((lesson['area'], lesson['level']) for lesson in lessons); asked = collections.Counter((lesson['area'], lesson['level']) for lesson, _, _ in pairs)
    for key in sorted(table): print(f'  {key[0]:<14}{key[1]}  {table[key]:>3} lessons {asked[key]:>4} questions')
    for topic, count in sorted(collections.Counter((lesson['area'], lesson['topicTitle']) for lesson in lessons).items()): print(f'  {topic[0]:<14}{topic[1]}: {count}')
    print('Types', dict(collections.Counter(question['definition']['type'] for _, question, _ in pairs)))
    groups = collections.defaultdict(list)
    for lesson, question, _ in pairs:
        if question['definition']['type'] in ('SINGLE_CHOICE', 'READING_EVIDENCE') and len(question['definition']['prompt']['options']) == 4:
            groups['all'].append(question); groups[lesson['area']].append(question); groups[f"{lesson['area']} {lesson['level']}"].append(question); groups[question['templateKey']].append(question)
    print('Multiple choice with four options: how often the right one is strictly longest / strictly shortest, then its position A B C D')
    for name, questions in groups.items():
        longest = shortest = 0; places = collections.Counter()
        for question in questions:
            options_ = question['definition']['prompt']['options']; right = question['definition']['rules']['correctOptionIds'][0]
            lengths = {part['id']: len(part['text']) for part in options_}; others = [length for key, length in lengths.items() if key != right]
            longest += lengths[right] > max(others); shortest += lengths[right] < min(others); places[[part['id'] for part in options_].index(right)] += 1
        total = len(questions)
        print(f"  {name:<18} longest {share(longest, total)}, shortest {share(shortest, total)}, position {' '.join(str(places[i]) for i in range(4))}")
        if total >= 40:
            if longest > MAX_LONGEST * total: errors.append(f'{name}: the right option is the longest too often')
            if shortest > MAX_LONGEST * total: errors.append(f'{name}: the right option is the shortest too often')
            if any(not MIN_POSITION <= places[i] / total <= MAX_POSITION for i in range(4)): errors.append(f'{name}: positions are not balanced')
    lengths = sorted(len(question['definition']['explanation']) for _, question, _ in pairs)
    print(f'Explanations: {len(lengths)} of {len(pairs)}, shortest {lengths[0]}, median {lengths[len(lengths) // 2]} characters')
    print(f"Compared with {len(previous)} earlier lessons, {sum(len(lesson['questions']) for lesson in previous)} questions")
    check_copies(lessons, options.sources)
    missing = {question['audio'] for _, question, _ in pairs if question.get('audio') and not (options.pack / 'audio' / question['audio']).is_file()}
    if missing: errors.append(f'{len(missing)} audio files are missing; build the pack first')
    for message in warnings: print('WARNING', message)
    for message in errors: print('ERROR', message)
    print(f'{len(errors)} errors, {len(warnings)} warnings (format, consistency, duplicates, balance; not whether the English is right)'); sys.exit(1 if errors else 0)


main()
