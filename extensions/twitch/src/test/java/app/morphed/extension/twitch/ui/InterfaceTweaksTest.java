package app.morphed.extension.twitch.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The debug dump of the test ids on Twitch's React Native screens. */
public class InterfaceTweaksTest {
    @Test
    public void dumpLinesShowDepthPlaceSizeAndHidden() {
        assertEquals("chat-area 0,1011 1080x1287", InterfaceTweaks.dumpLine("chat-area", 0, 0, 1011, 1080, 1287, true));
        assertEquals("    gift-button 10,20 30x40 hidden",
                InterfaceTweaks.dumpLine("gift-button", 2, 10, 20, 30, 40, false));
        // (deep trees indented no further than 40 levels)
        assertEquals(80 + "x 0,0 1x1".length(), InterfaceTweaks.dumpLine("x", 99, 0, 0, 1, 1, true).length());
    }
}
