package app.morphed.extension.twitch.musicfilter;

/**
 * The Ear condom: turns the stream's sound down wherever it gets louder than the limit the viewer set, to the limit,
 * and back up smoothly once it's quieter again (a limiter: nothing goes silent). It comes last on the sound's way,
 * after the song removal.
 * <p>
 * Loudness is the RMS of a short window (WINDOW_S, both channels), in dB of full scale, as heard: the player's own
 * volume (applied after this, by Android) is counted in. The sound is held back half that window, so the window is
 * centred on the sample going out: the gain is down before a loud moment is heard. The gain falls fast (ATTACK_S),
 * stays down HOLD_S (no pumping between syllables) and comes back slowly (RELEASE_S). Off, it passes the sound
 * through, held back the same, so switching it never moves the sound against the picture.
 */
final class EarCondom {
    static final double WINDOW_S = 0.01;
    static final double ATTACK_S = 0.0015; // time constants
    static final double HOLD_S = 0.1;
    static final double RELEASE_S = 0.2;
    private static final double NEAR = Math.pow(10, 1 / 20.0); // a gain within 1 dB of the one held keeps it held

    final int window;
    final int delay;
    private final double[] powers; // the window's powers, a ring
    private double sum;
    private int at;
    private final float[][] held; // the sound held back, a ring
    private int heldAt;
    private final double attack;
    private final double release;
    private final int holdFor;
    private int hold;
    private double target = 1;
    double gain = 1;
    private double limitPower;

    EarCondom(int rate, int limitDb) {
        window = Math.max(2, (int) Math.round(WINDOW_S * rate));
        delay = window >> 1;
        powers = new double[window];
        held = new float[][]{new float[delay], new float[delay]};
        attack = 1 - Math.exp(-1 / (ATTACK_S * rate));
        release = 1 - Math.exp(-1 / (RELEASE_S * rate));
        holdFor = (int) Math.round(HOLD_S * rate);
        setLimit(limitDb);
    }

    void setLimit(int db) {
        limitPower = Math.pow(10, db / 10.0);
    }

    /**
     * One block, in place. volume: the player's (0 to 1), what's heard is the sound times it. on: limited; off, only
     * held back (the gain eases back to 1, so switching it off mid-loudness doesn't jump).
     */
    void process(float[] left, float[] right, int frames, float volume, boolean on) {
        double heard = (double) volume * volume;
        for (int i = 0; i < frames; i++) {
            float l = left[i], r = right[i];
            double power = (l * (double) l + r * (double) r) / 2 * heard;
            sum += power - powers[at];
            powers[at] = power;
            at = (at + 1) % window;
            double mean = Math.max(0, sum / window); // (rounding can leave a hair below 0 after silence)
            double want = on && mean > limitPower ? Math.sqrt(limitPower / mean) : 1;
            if (want <= target) {
                target = want;
                hold = holdFor;
            } else if (want <= target * NEAR) { // (still about as loud: a steady loud sound wavers a little)
                hold = holdFor;
            } else if (hold > 0) {
                hold--;
            } else {
                target = want;
            }
            gain += (target - gain) * (target < gain ? attack : release);
            float outL = held[0][heldAt], outR = held[1][heldAt];
            held[0][heldAt] = l;
            held[1][heldAt] = r;
            heldAt = (heldAt + 1) % delay;
            left[i] = (float) (outL * gain);
            right[i] = (float) (outR * gain);
        }
    }
}
