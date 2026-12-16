package app.morphed.extension.twitch.patches;

import static app.morphed.extension.twitch.patches.PreviewHandover.Step.LEAVE;
import static app.morphed.extension.twitch.patches.PreviewHandover.Step.NONE;
import static app.morphed.extension.twitch.patches.PreviewHandover.Step.TAKE;
import static app.morphed.extension.twitch.patches.PreviewHandover.step;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** When a preview's player is taken as the stream watched. */
public class PreviewHandoverTest {
    @Test
    public void aMutedPreviewIsLeftAlone() {
        assertEquals(NONE, step(false, true, true, false));
        assertEquals("loaded, not played", NONE, step(false, false, false, false));
    }

    @Test
    public void playingWithSoundItIsTakenOnce() {
        assertEquals("the stream before may still be active", TAKE, step(false, false, true, true));
        assertEquals(NONE, step(true, false, true, true));
        assertEquals("paused", NONE, step(true, false, false, false));
        assertEquals("another stream was watched since", TAKE, step(true, false, true, false));
    }

    @Test
    public void mutedAgainItIsAPreviewAgain() {
        assertEquals(LEAVE, step(true, true, true, true));
        assertEquals(NONE, step(false, true, true, true));
    }
}
