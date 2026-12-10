package app.morphed.extension.twitch.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.morphed.extension.twitch.settings.PatchSettings;

/** The Interface script follows the switches, and leaves out only the test ids of those that are on. */
public class InterfacePreludeTest {
    @Test
    public void everyRuleIsASwitchOfTheInterfacePageAndATestIdOfAKind() {
        for (String[] rule : InterfacePrelude.RULES) {
            assertTrue(rule[0], PatchSettings.INTERFACE.contains(rule[0]));
            assertTrue("a rule leaves something out", rule.length > 1);
            for (int i = 1; i < rule.length; i++) {
                assertTrue(rule[i], rule[i].length() > 1 && "=^~".indexOf(rule[i].charAt(0)) >= 0);
            }
        }
    }

    @Test
    public void allOffLeavesNothingOut() {
        PatchSettings.setForTest(true, false);
        assertTrue(InterfacePrelude.on().isEmpty());
        String script = InterfacePrelude.script(InterfacePrelude.on(), false);
        assertTrue(script.contains("forEach") && script.contains("[].forEach"));
        assertTrue(script.contains("STARTS=[],HAS=[]"));
        assertTrue(script.contains("DEBUG=false"));
    }

    @Test
    public void theSwitchesOnAreTheRulesInTheScript() {
        PatchSettings.setForTest(true, false);
        try {
            PatchSettings.set(PatchSettings.HIDE_STORIES, true);
            PatchSettings.set(PatchSettings.HIDE_CELEBRATIONS, true);
            PatchSettings.set(PatchSettings.HIDE_PLAYER_GIFTS, true);
            List<String> on = new ArrayList<>();
            for (String[] rule : InterfacePrelude.on()) on.add(rule[0]);
            assertEquals(List.of(PatchSettings.HIDE_STORIES, PatchSettings.HIDE_PLAYER_GIFTS, PatchSettings.HIDE_CELEBRATIONS), on);

            String script = InterfacePrelude.script(InterfacePrelude.on(), true);
            assertTrue(script.contains("['feed-shelf-content','column-chat-video-overlay-buttons'].forEach"));
            assertTrue(script.contains("STARTS=['chat-message-effect-']"));
            assertTrue(script.contains("HAS=['celebration']"));
            assertTrue(script.contains("DEBUG=true"));
            assertFalse("chat's banners stay", script.contains("chat-top-of-chat"));
        } finally {
            PatchSettings.setForTest(true, false);
        }
    }

    @Test
    public void theScriptChangesOnlyWithTheSwitches() {
        PatchSettings.setForTest(true, false);
        String off = InterfacePrelude.script(InterfacePrelude.on(), false);
        assertEquals(off, InterfacePrelude.script(Collections.emptyList(), false));
        try {
            PatchSettings.set(PatchSettings.HIDE_CHAT_TOP, true);
            assertFalse(off.equals(InterfacePrelude.script(InterfacePrelude.on(), false)));
        } finally {
            PatchSettings.setForTest(true, false);
        }
    }

    @Test
    public void quotesAreJsStringLiterals() {
        assertEquals("'chat-top-of-chat'", InterfacePrelude.quote("chat-top-of-chat"));
        assertEquals("'a\\'b\\\\c'", InterfacePrelude.quote("a'b\\c"));
        assertEquals("'x\\u000ay\\u00e9'", InterfacePrelude.quote("x\nyé"));
    }
}
