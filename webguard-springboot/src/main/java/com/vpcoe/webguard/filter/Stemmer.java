package com.vpcoe.webguard.filter;

import org.springframework.stereotype.Component;

/**
 * Full Porter Stemmer implementation.
 * Reduces English words to their base/root form.
 * Based on the original Porter Stemmer algorithm.
 */
@Component
public class Stemmer {

    private char[] b;
    private int i;     // offset into b
    private int i_end; // offset to end of stemmed word
    private int j;
    private int k;

    private static final int INC = 200;

    public Stemmer() {
        b = new char[INC];
        i = 0;
        i_end = 0;
    }

    /**
     * Stem a single word and return the stemmed form.
     */
    public synchronized String stem(String word) {
        if (word == null || word.isEmpty()) return word;

        // Reset state
        b = new char[word.length() + INC];
        i = 0;
        i_end = 0;

        char[] chars = word.toLowerCase().toCharArray();
        for (char c : chars) {
            add(c);
        }
        stem();
        return toString();
    }

    public void add(char ch) {
        if (i == b.length) {
            char[] new_b = new char[i + INC];
            System.arraycopy(b, 0, new_b, 0, i);
            b = new_b;
        }
        b[i++] = ch;
    }

    private boolean cons(int i) {
        switch (b[i]) {
            case 'a': case 'e': case 'i': case 'o': case 'u': return false;
            case 'y': return (i == 0) || !cons(i - 1);
            default: return true;
        }
    }

    private int m() {
        int n = 0;
        int idx = 0;
        while (true) {
            if (idx > j) return n;
            if (!cons(idx)) break;
            idx++;
        }
        idx++;
        while (true) {
            while (true) {
                if (idx > j) return n;
                if (cons(idx)) break;
                idx++;
            }
            idx++;
            n++;
            while (true) {
                if (idx > j) return n;
                if (!cons(idx)) break;
                idx++;
            }
            idx++;
        }
    }

    private boolean vowelinstem() {
        for (int idx = 0; idx <= j; idx++)
            if (!cons(idx)) return true;
        return false;
    }

    private boolean doublec(int j) {
        if (j < 1) return false;
        if (b[j] != b[j - 1]) return false;
        return cons(j);
    }

    private boolean cvc(int i) {
        if (i < 2 || !cons(i) || cons(i - 1) || !cons(i - 2)) return false;
        int ch = b[i];
        if (ch == 'w' || ch == 'x' || ch == 'y') return false;
        return true;
    }

    private boolean ends(String s) {
        int l = s.length();
        int o = k - l + 1;
        if (o < 0) return false;
        for (int idx = 0; idx < l; idx++)
            if (b[o + idx] != s.charAt(idx)) return false;
        j = k - l;
        return true;
    }

    private void setto(String s) {
        int l = s.length();
        int o = j + 1;
        for (int idx = 0; idx < l; idx++)
            b[o + idx] = s.charAt(idx);
        k = j + l;
    }

    private void r(String s) {
        if (m() > 0) setto(s);
    }

    private void step1ab() {
        if (b[k] == 's') {
            if (ends("sses")) k -= 2;
            else if (ends("ies")) setto("i");
            else if (b[k - 1] != 's') k--;
        }
        if (ends("eed")) {
            if (m() > 0) k--;
        } else if ((ends("ed") || ends("ing")) && vowelinstem()) {
            k = j;
            if (ends("at")) setto("ate");
            else if (ends("bl")) setto("ble");
            else if (ends("iz")) setto("ize");
            else if (doublec(k)) {
                k--;
                int ch = b[k];
                if (ch == 'l' || ch == 's' || ch == 'z') k++;
            } else if (m() == 1 && cvc(k)) setto("e");
        }
    }

    private void step1c() {
        if (ends("y") && vowelinstem()) b[k] = 'i';
    }

    private void step2() {
        if (k == 0) return;
        switch (b[k - 1]) {
            case 'a':
                if (ends("ational")) { r("ate"); break; }
                if (ends("tional")) { r("tion"); break; }
                break;
            case 'c':
                if (ends("enci")) { r("ence"); break; }
                if (ends("anci")) { r("ance"); break; }
                break;
            case 'e':
                if (ends("izer")) { r("ize"); break; }
                break;
            case 'l':
                if (ends("bli")) { r("ble"); break; }
                if (ends("alli")) { r("al"); break; }
                if (ends("entli")) { r("ent"); break; }
                if (ends("eli")) { r("e"); break; }
                if (ends("ousli")) { r("ous"); break; }
                break;
            case 'o':
                if (ends("ization")) { r("ize"); break; }
                if (ends("ation")) { r("ate"); break; }
                if (ends("ator")) { r("ate"); break; }
                break;
            case 's':
                if (ends("alism")) { r("al"); break; }
                if (ends("iveness")) { r("ive"); break; }
                if (ends("fulness")) { r("ful"); break; }
                if (ends("ousness")) { r("ous"); break; }
                break;
            case 't':
                if (ends("aliti")) { r("al"); break; }
                if (ends("iviti")) { r("ive"); break; }
                if (ends("biliti")) { r("ble"); break; }
                break;
            case 'g':
                if (ends("logi")) { r("log"); break; }
                break;
        }
    }

    private void step3() {
        switch (b[k]) {
            case 'e':
                if (ends("icate")) { r("ic"); break; }
                if (ends("ative")) { r(""); break; }
                if (ends("alize")) { r("al"); break; }
                break;
            case 'i':
                if (ends("iciti")) { r("ic"); break; }
                break;
            case 'l':
                if (ends("ical")) { r("ic"); break; }
                if (ends("ful")) { r(""); break; }
                break;
            case 's':
                if (ends("ness")) { r(""); break; }
                break;
        }
    }

    private void step4() {
        if (k == 0) return;
        switch (b[k - 1]) {
            case 'a':
                if (ends("al")) break; else return;
            case 'c':
                if (ends("ance")) break;
                else if (ends("ence")) break; else return;
            case 'e':
                if (ends("er")) break; else return;
            case 'i':
                if (ends("ic")) break; else return;
            case 'l':
                if (ends("able")) break;
                else if (ends("ible")) break; else return;
            case 'n':
                if (ends("ant")) break;
                else if (ends("ement")) break;
                else if (ends("ment")) break;
                else if (ends("ent")) break; else return;
            case 'o':
                if (ends("ion") && j >= 0 && (b[j] == 's' || b[j] == 't')) break;
                else if (ends("ou")) break; else return;
            case 's':
                if (ends("ism")) break; else return;
            case 't':
                if (ends("ate")) break;
                else if (ends("iti")) break; else return;
            case 'u':
                if (ends("ous")) break; else return;
            case 'v':
                if (ends("ive")) break; else return;
            case 'z':
                if (ends("ize")) break; else return;
            default: return;
        }
        if (m() > 1) k = j;
    }

    private void step5() {
        j = k;
        if (b[k] == 'e') {
            int a = m();
            if (a > 1 || a == 1 && !cvc(k - 1)) k--;
        }
        if (b[k] == 'l' && doublec(k) && m() > 1) k--;
    }

    public void stem() {
        k = i - 1;
        if (k > 1) {
            step1ab();
            step1c();
            step2();
            step3();
            step4();
            step5();
        }
        i_end = k + 1;
        i = 0;
    }

    @Override
    public String toString() {
        return new String(b, 0, i_end);
    }

    /**
     * Stem all words in a text string.
     */
    public String stemText(String text) {
        if (text == null || text.isEmpty()) return text;

        StringBuilder result = new StringBuilder();
        String[] words = text.split("\\s+");
        for (int idx = 0; idx < words.length; idx++) {
            String word = words[idx].replaceAll("[^a-zA-Z]", "").toLowerCase();
            if (!word.isEmpty()) {
                result.append(stem(word));
                if (idx < words.length - 1) {
                    result.append(" ");
                }
            }
        }
        return result.toString().trim();
    }
}
