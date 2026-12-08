package com.vpcoe.webguard.bayesian;

/**
 * Represents a word in the Bayesian spam filter with its spam/good occurrence counts.
 */
public class Word {

    private String word;
    private int spamCount;
    private int goodCount;

    public Word(String word) {
        this.word = word;
        this.spamCount = 0;
        this.goodCount = 0;
    }

    public Word(String word, int spamCount, int goodCount) {
        this.word = word;
        this.spamCount = spamCount;
        this.goodCount = goodCount;
    }

    public String getWord() {
        return word;
    }

    public void setWord(String word) {
        this.word = word;
    }

    public int getSpamCount() {
        return spamCount;
    }

    public void setSpamCount(int spamCount) {
        this.spamCount = spamCount;
    }

    public int getGoodCount() {
        return goodCount;
    }

    public void setGoodCount(int goodCount) {
        this.goodCount = goodCount;
    }

    public void incrementSpam() {
        this.spamCount++;
    }

    public void incrementGood() {
        this.goodCount++;
    }

    /**
     * Calculate the probability that this word indicates spam.
     * Uses a smoothed probability estimate to avoid zero-probability issues.
     * Returns a value between 0.0 (very good) and 1.0 (very spam).
     */
    public double getPSpam() {
        if (spamCount == 0 && goodCount == 0) {
            return 0.5; // No data, assume neutral
        }
        // Smoothed Bayesian probability (Laplace smoothing)
        double pSpamGivenWord = (spamCount + 0.5) / (spamCount + goodCount + 1.0);
        return pSpamGivenWord;
    }

    /**
     * Returns how "interesting" this word is for spam detection.
     * Words with probability furthest from 0.5 are most interesting.
     */
    public double getInterestingness() {
        return Math.abs(getPSpam() - 0.5);
    }

    @Override
    public String toString() {
        return String.format("Word{word='%s', spamCount=%d, goodCount=%d, pSpam=%.4f}",
                word, spamCount, goodCount, getPSpam());
    }
}
