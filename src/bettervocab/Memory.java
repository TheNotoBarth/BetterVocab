package bettervocab;

import static java.lang.Math.*;

/** Cross-day DHP model. Time and half-life are measured in days. */
final class Memory {
    enum Answer {
        KNOWN("认识"), FUZZY("模糊"), FORGOT("忘记");
        final String text;
        Answer(String text) { this.text = text; }
    }

    int firstDay, lastDay, dueDay, difficulty, reviewDays, retryAt;
    double halfLife;
    double startFraction;
    boolean mastered;
    Answer firstAnswer;

    double recall(int day) {
        return pow(0.5, max(0, day - lastDay) / halfLife);
    }

    static double dayFraction() {
        return java.time.LocalTime.now().toNanoOfDay() / 86_400_000_000_000.0;
    }

    // Fraction of the scheduled interval remaining until the local due date.
    double progress(double now) {
        if (mastered) return 1;
        if (now >= dueDay) return 0;
        return min(1, (dueDay - now) / (dueDay - lastDay - startFraction));
    }

    // MaiMemo DHP parameters (Ye, Su & Cao, KDD 2022). See licenses/SSP-MMC.txt.
    private double updatedHalfLife(double probability, boolean success) {
        double loss = 1 - probability;
        if (success) {
            return halfLife * (1 + exp(3.81) * pow(difficulty, -0.534)
                    * pow(halfLife, -0.127) * pow(loss, 0.97));
        }
        return exp(-0.041) * pow(difficulty, -0.041) * pow(halfLife, 0.377) * pow(loss, -0.227);
    }

    private void plan(int day, Answer answer, int initialDifficulty) {
        if (reviewDays == 0) {
            firstDay = day;
            difficulty = initialDifficulty;
            halfLife = -log(2) / log(max(0.925 - 0.05 * difficulty, 0.025));
        }
        // A first encounter has no measured interval. Use the model's one-day prior.
        double p = reviewDays == 0 ? pow(0.5, 1 / halfLife) : recall(day);
        double success = updatedHalfLife(p, true);
        double lapse = updatedHalfLife(p, false);
        switch (answer) {
            case KNOWN:
                halfLife = success;
                break;
            case FUZZY:
                halfLife = sqrt(success * lapse);
                difficulty = min(18, difficulty + 1);
                break;
            case FORGOT:
                halfLife = lapse;
                difficulty = min(18, difficulty + 2);
                break;
        }
        // Local three-way policy. Project the forgetting curve to 85% retention.
        int gap = max(1, (int) round(halfLife * log(0.85) / log(0.5)));
        if (answer == Answer.FUZZY) gap = min(4, gap);
        if (answer == Answer.FORGOT) gap = 1;
        dueDay = day + gap;
        firstAnswer = answer;
        lastDay = day;
        startFraction = dayFraction();
        reviewDays++;
    }

    void record(int day, Answer answer, int initialDifficulty, int shown) {
        if (reviewDays == 0 || lastDay != day) plan(day, answer, initialDifficulty);
        // Positions count intervening words, not minutes spent in a fight.
        retryAt = answer == Answer.KNOWN ? 0 : shown + (answer == Answer.FUZZY ? 5 : 2);
    }
}
