package app.morphed.extension.twitch.musicfilter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EarCondomTest {
    private static final int RATE = 48_000;

    /** A sine of this amplitude, seconds long, through the condom in 480-frame blocks; the RMS dB of its last half. */
    private static double outDb(EarCondom condom, double amplitude, double seconds, float volume, boolean on) {
        int frames = (int) (seconds * RATE);
        float[] l = new float[480], r = new float[480];
        double power = 0;
        int counted = 0;
        for (int start = 0; start < frames; start += 480) {
            for (int i = 0; i < 480; i++) {
                l[i] = r[i] = (float) (amplitude * Math.sin(2 * Math.PI * 440 * (start + i) / RATE));
            }
            condom.process(l, r, 480, volume, on);
            if (start >= frames / 2) {
                for (int i = 0; i < 480; i++) power += l[i] * l[i] * volume * volume;
                counted += 480;
            }
        }
        return 10 * Math.log10(power / counted);
    }

    @Test
    public void aLoudSoundIsTurnedDownToTheLimit() {
        // a full-scale sine is -3 dB RMS; the limit -20 dB
        assertEquals(-20, outDb(new EarCondom(RATE, -20), 1.0, 1, 1f, true), 0.5);
    }

    @Test
    public void aQuietSoundPassesAsItIs() {
        // -29 dB RMS, below the limit
        assertEquals(-29, outDb(new EarCondom(RATE, -20), 0.05, 1, 1f, true), 0.2);
    }

    @Test
    public void thePlayersVolumeIsCountedIn() {
        // full scale at volume 0.1 is heard at -23 dB: under -20, untouched
        EarCondom condom = new EarCondom(RATE, -20);
        assertEquals(-23, outDb(condom, 1.0, 1, 0.1f, true), 0.2);
        assertEquals(1.0, condom.gain, 1e-6);
    }

    @Test
    public void offItOnlyHoldsTheSoundBack() {
        EarCondom condom = new EarCondom(RATE, -20);
        assertEquals(-3, outDb(condom, 1.0, 0.5, 1f, false), 0.1);
        float[] l = new float[480], r = new float[480];
        l[0] = r[0] = 0.5f;
        EarCondom fresh = new EarCondom(RATE, -20);
        fresh.process(l, r, 480, 1f, false);
        assertEquals(0.5f, l[fresh.delay], 1e-6f);
        assertEquals(0f, l[0], 0f);
        assertEquals(240, fresh.delay);
    }

    @Test
    public void afterALoudMomentTheGainComesBackSmoothly() {
        EarCondom condom = new EarCondom(RATE, -20);
        outDb(condom, 1.0, 0.5, 1f, true);
        double down = condom.gain;
        assertTrue(down < 0.2);
        outDb(condom, 0.01, 0.05, 1f, true); // within the hold: still down
        assertEquals(down, condom.gain, 0.02);
        outDb(condom, 0.01, 1.5, 1f, true);
        assertEquals(1.0, condom.gain, 0.01);
    }
}
