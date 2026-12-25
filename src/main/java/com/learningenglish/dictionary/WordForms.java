package com.learningenglish.dictionary;

import java.util.*;

/** Guesses the dictionary form of an inflected English word: went, children, stopped. The caller keeps only guesses that are real entries. */
final class WordForms {
    private static final Map<String, List<String>> IRREGULAR = new HashMap<>();
    static {
        // base: its other forms
        for (String line : """
                be: am is are was were been being|bear: bore borne|beat: beaten|become: became|begin: began begun|bend: bent|bind: bound|bite: bit bitten|bleed: bled|blow: blew blown
                break: broke broken|breed: bred|bring: brought|build: built|burn: burnt|buy: bought|catch: caught|choose: chose chosen|cling: clung|come: came|creep: crept|deal: dealt
                dig: dug|do: did done does|draw: drew drawn|dream: dreamt|drink: drank drunk|drive: drove driven|eat: ate eaten|fall: fell fallen|feed: fed|feel: felt|fight: fought
                find: found|flee: fled|fling: flung|fly: flew flown flies|forbid: forbade forbidden|forget: forgot forgotten|forgive: forgave forgiven|freeze: froze frozen|get: got gotten
                give: gave given|go: went gone goes|grind: ground|grow: grew grown|hang: hung|have: has had|hear: heard|hide: hid hidden|hold: held|keep: kept|kneel: knelt|know: knew known
                lay: laid|lead: led|lean: leant|leap: leapt|learn: learnt|leave: left|lend: lent|lie: lay lain lying|light: lit|lose: lost|make: made|mean: meant|meet: met|mistake: mistook mistaken
                overcome: overcame|pay: paid|prove: proven|ride: rode ridden|ring: rang rung|rise: rose risen|run: ran|say: said|see: saw seen|seek: sought|sell: sold|send: sent|sew: sewn
                shake: shook shaken|shine: shone|shoot: shot|show: shown|shrink: shrank shrunk|sing: sang sung|sink: sank sunk|sit: sat|sleep: slept|slide: slid|smell: smelt|speak: spoke spoken
                spell: spelt|spend: spent|spill: spilt|spin: spun|spit: spat|spoil: spoilt|spring: sprang sprung|stand: stood|steal: stole stolen|stick: stuck|sting: stung|stink: stank stunk
                strike: struck|strive: strove striven|swear: swore sworn|sweep: swept|swell: swollen|swim: swam swum|swing: swung|take: took taken|teach: taught|tear: tore torn|tell: told
                think: thought|throw: threw thrown|undergo: underwent undergone|understand: understood|undertake: undertook undertaken|undo: undid undone|wake: woke woken|wear: wore worn|weave: wove woven
                weep: wept|win: won|wind: wound|withdraw: withdrew withdrawn|write: wrote written|tie: tying|die: dying
                child: children|man: men|woman: women|person: people|foot: feet|tooth: teeth|goose: geese|mouse: mice|ox: oxen|louse: lice|knife: knives|wife: wives|life: lives|leaf: leaves
                half: halves|shelf: shelves|self: selves|wolf: wolves|thief: thieves|loaf: loaves|calf: calves|scarf: scarves|analysis: analyses|crisis: crises|basis: bases|thesis: theses
                hypothesis: hypotheses|phenomenon: phenomena|criterion: criteria|datum: data|medium: media|bacterium: bacteria|curriculum: curricula|fungus: fungi|cactus: cacti|nucleus: nuclei
                good: better best|well: better best|bad: worse worst|far: further furthest farther farthest|little: less least|many: more most|much: more most""".split("[|\\n]")) {
            String[] parts = line.strip().split(": ");
            for (String form : parts[1].split(" ")) { IRREGULAR.computeIfAbsent(form, key -> new ArrayList<>()).add(parts[0]); }
        }
    }
    private WordForms() { }

    /** Best guess first, never the word itself; empty for a word that is already in its plain form. */
    static List<String> bases(String word) {
        var found = new LinkedHashSet<>(IRREGULAR.getOrDefault(word, List.of()));
        if (word.endsWith("'s")) { found.add(word.substring(0, word.length() - 2)); }
        if (word.endsWith("ies")) { stem(found, word, 3, "y"); }
        if (word.endsWith("es")) { stem(found, word, 2, ""); }
        if (word.endsWith("s") && !word.endsWith("ss")) { stem(found, word, 1, ""); }
        if (word.endsWith("ied")) { stem(found, word, 3, "y"); }
        for (String ending : List.of("ed", "ing")) {
            if (!word.endsWith(ending)) { continue; }
            int length = word.length() - ending.length();
            // stopped: the doubled letter goes first, because "stopp" is no word while "stop" is; "add" keeps its own.
            if (length > 3 && word.charAt(length - 1) == word.charAt(length - 2)) { stem(found, word, ending.length() + 1, ""); }
            // hoping is from hope, because hop would double its letter; singing is from sing, not singe.
            boolean silent = length > 2 && !vowel(word.charAt(length - 1)) && vowel(word.charAt(length - 2)) && !vowel(word.charAt(length - 3));
            stem(found, word, ending.length(), silent ? "e" : "");
            stem(found, word, ending.length(), silent ? "" : "e");
        }
        found.remove(word);
        return List.copyOf(found);
    }
    private static boolean vowel(char letter) { return "aeiou".indexOf(letter) >= 0; }
    private static void stem(Set<String> found, String word, int cut, String add) {
        String stem = word.substring(0, word.length() - cut);
        if (stem.length() + add.length() >= 3 || Set.of("go", "do", "be").contains(stem + add)) { found.add(stem + add); }
    }
}
