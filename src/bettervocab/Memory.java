package bettervocab;

import static java.lang.Math.*;

/** Cross-day DHP model. Time and half-life are measured in days. */
final class Memory {
    enum Answer {
        KNOWN("认识", 0), FUZZY("模糊", 5), FORGOT("忘记", 2);
        final String text;
        final int retryAfter;
        Answer(String text, int retryAfter) {
            this.text = text;
            this.retryAfter = retryAfter;
        }
    }

    int firstDay, lastDay, dueDay, difficulty, reviewDays, retryAt;
    double halfLife;
    boolean mastered;
    Answer firstAnswer;

    double recall(int day) {
        return pow(0.5, max(0, day - lastDay) / halfLife);
    }

    // Display the full planned interval on a log scale. Only a new plan changes it.
    int progressPercent() {
        return mastered ? 100 : progressPercent(dueDay - lastDay);
    }

    static int progressPercent(int days) {
        if (days >= 365) return 100;
        return min(99, (int) round(100 * log1p(max(0, days)) / log1p(365)));
    }

    // MaiMemo DHP parameters (Ye, Su & Cao, KDD 2022). See licenses/SSP-MMC.txt.
    private static double updatedHalfLife(double halfLife, int difficulty, double probability, boolean success) {
        double loss = 1 - probability;
        if (success) {
            return halfLife * (1 + exp(3.81) * pow(difficulty, -0.534)
                    * pow(halfLife, -0.127) * pow(loss, 0.97));
        }
        return exp(-0.041) * pow(difficulty, -0.041) * pow(halfLife, 0.377) * pow(loss, -0.227);
    }

    // Preview and submission use the same calculation. Same-day retries keep the first plan.
    private int plan(int day, Answer answer, int initialDifficulty, boolean commit) {
        if (reviewDays > 0 && lastDay == day) return dueDay - day;
        int level = difficulty;
        double span = halfLife;
        if (reviewDays == 0) {
            level = initialDifficulty;
            span = -log(2) / log(max(0.925 - 0.05 * level, 0.025));
        }
        // A first encounter has no measured interval. Use the model's one-day prior.
        double p = reviewDays == 0 ? pow(0.5, 1 / span) : recall(day);
        double success = updatedHalfLife(span, level, p, true);
        double lapse = updatedHalfLife(span, level, p, false);
        switch (answer) {
            case KNOWN:
                span = success;
                break;
            case FUZZY:
                span = sqrt(success * lapse);
                level = min(18, level + 1);
                break;
            case FORGOT:
                span = lapse;
                level = min(18, level + 2);
                break;
        }
        // Local three-way policy. Project the forgetting curve to 85% retention.
        int gap = max(1, (int) round(span * log(0.85) / log(0.5)));
        if (answer == Answer.FUZZY) gap = min(4, gap);
        if (answer == Answer.FORGOT) gap = 1;
        if (commit) {
            if (reviewDays == 0) firstDay = day;
            difficulty = level;
            halfLife = span;
            dueDay = day + gap;
            firstAnswer = answer;
            lastDay = day;
            reviewDays++;
        }
        return gap;
    }

    int previewDays(int day, Answer answer, int initialDifficulty) {
        return plan(day, answer, initialDifficulty, false);
    }

    void record(int day, Answer answer, int initialDifficulty, int shown) {
        plan(day, answer, initialDifficulty, true);
        // Positions count intervening words, not minutes spent in a fight.
        retryAt = answer.retryAfter == 0 ? 0 : shown + answer.retryAfter;
    }
}
