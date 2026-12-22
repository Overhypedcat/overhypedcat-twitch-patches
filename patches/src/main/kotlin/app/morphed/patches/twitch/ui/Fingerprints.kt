package app.morphed.patches.twitch.ui

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * React Native begins loading Twitch's script (the Home and stream screens): the Interface script goes first. React
 * Native's own class, kept by name.
 */
object ReactInstanceLoadJSBundleFingerprint : Fingerprint(
    definingClass = "Lcom/facebook/react/runtime/ReactInstance;",
    name = "loadJSBundle",
    returnType = "V",
    parameters = listOf("Lcom/facebook/react/bridge/JSBundleLoader;"),
)

/** Twitch's React Native module that turns the screen (the player's rotate button calls its toggle). Kept by name. */
object ScreenOrientationModuleFingerprint : Fingerprint(
    definingClass = "Lcom/twitchrn/screenorientation/TwitchScreenOrientationModule;",
    name = "<init>",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
)
