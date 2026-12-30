package com.addf.backend.armature.help.internal;

/**
 * A light English stemmer for the help search (SPEC-INC-18, 18a): enough that {@code share}, {@code shares},
 * {@code shared}, and {@code sharing} are one word, and {@code libraries} is {@code library}. It is not a full Porter
 * stemmer: the guide is small and hand written, and a few plain rules are easier to read and to predict.
 *
 * <ol>
 *   <li>Plurals: {@code -ies} becomes {@code -y}; {@code -sses}, {@code -shes}, {@code -ches}, {@code -xes} lose
 *       {@code -es}; any other {@code -s} goes, except after {@code s}, {@code u}, or {@code i}.</li>
 *   <li>{@code -ing} and {@code -ed} go when three letters or more stay.</li>
 *   <li>A doubled final consonant left by that is made single ({@code stopp} to {@code stop}), except {@code ll},
 *       {@code ss}, and {@code zz}.</li>
 *   <li>A final {@code e} goes when three letters or more stay, so {@code share} and {@code shar(ing)} meet.</li>
 * </ol>
 */
final class EnglishStemmer {

    private EnglishStemmer() {
    }

    static String stem(String word) {
        if (word.length() < 4 || !word.chars().allMatch(Character::isLetter)) {
            return word;
        }
        String w = word;
        if (w.endsWith("ies") && w.length() > 4) {
            w = w.substring(0, w.length() - 3) + "y";
        } else if (w.endsWith("sses") || w.endsWith("shes") || w.endsWith("ches") || w.endsWith("xes")) {
            w = w.substring(0, w.length() - 2);
        } else if (w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")) {
            w = w.substring(0, w.length() - 1);
        }
        boolean cut = false;
        if (w.endsWith("ing") && w.length() - 3 >= 3) {
            w = w.substring(0, w.length() - 3);
            cut = true;
        } else if (w.endsWith("ed") && w.length() - 2 >= 3) {
            w = w.substring(0, w.length() - 2);
            cut = true;
        }
        if (cut && w.length() >= 2) {
            char last = w.charAt(w.length() - 1);
            if (last == w.charAt(w.length() - 2) && !isVowel(last) && last != 'l' && last != 's' && last != 'z') {
                w = w.substring(0, w.length() - 1);
            }
        }
        if (w.endsWith("e") && w.length() - 1 >= 3) {
            w = w.substring(0, w.length() - 1);
        }
        return w;
    }

    private static boolean isVowel(char letter) {
        return "aeiou".indexOf(letter) >= 0;
    }
}
