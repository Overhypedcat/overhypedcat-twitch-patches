package app.morphed.extension.twitch.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The views looked for on Twitch's React Native screens, and the debug dump of their test ids. */
public class InterfaceTweaksTest {
    @Test
    public void looksForChatTheButtonsAndTheFollowingTabOnly() {
        assertTrue(InterfaceTweaks.wanted("chat-area"));
        assertTrue(InterfaceTweaks.wanted("gift-button"));
        assertTrue(InterfaceTweaks.wanted("subscribe-button"));
        assertTrue(InterfaceTweaks.wanted("feed-tabs-following"));
        assertFalse(InterfaceTweaks.wanted("feed-tabs-live"));
        assertFalse(InterfaceTweaks.wanted("gift-button-label"));
        assertFalse(InterfaceTweaks.wanted("chat-area-inner"));
    }

    @Test
    public void dumpLinesShowDepthPlaceSizeAndHidden() {
        assertEquals("chat-area 0,1011 1080x1287", InterfaceTweaks.dumpLine("chat-area", 0, 0, 1011, 1080, 1287, true));
        assertEquals("    gift-button 10,20 30x40 hidden",
                InterfaceTweaks.dumpLine("gift-button", 2, 10, 20, 30, 40, false));
        // (deep trees indented no further than 40 levels)
        assertEquals(80 + "x 0,0 1x1".length(), InterfaceTweaks.dumpLine("x", 99, 0, 0, 1, 1, true).length());
    }
}
