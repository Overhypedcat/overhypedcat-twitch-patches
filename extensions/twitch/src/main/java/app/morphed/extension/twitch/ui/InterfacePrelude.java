package app.morphed.extension.twitch.ui;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import app.morphed.extension.twitch.App;
import app.morphed.extension.twitch.patches.DebugLog;
import app.morphed.extension.twitch.settings.PatchSettings;

/**
 * The Interface page's changes to Twitch's React Native screens (Home, the stream and its chat): a short script that
 * runs before Twitch's own and leaves out what's switched off by its test id, before React lays the screen out, so
 * nothing leaves a gap. It is made from the switches each time React Native starts; a change of them restarts React
 * Native's screens (Twitch's own reload) when the Interface page closes.
 */
public final class InterfacePrelude {
    /**
     * Each change the script makes: its setting, then the test ids it leaves out: "=id" that id, "^id" every id that
     * starts with it, "~id" every id that has it.
     */
    static final String[][] RULES = {
            {PatchSettings.HIDE_STORIES, "=feed-shelf-content"},
            // (Gift a Sub and Subscribe over the video: only in full screen's layout with chat beside it)
            {PatchSettings.HIDE_PLAYER_GIFTS, "=column-chat-video-overlay-buttons"},
            // (the top gifters strip; the stack of the hype train, predictions, polls and the pinned message)
            {PatchSettings.HIDE_CHAT_TOP, "=chat-top-banner-carousel", "=chat-top-of-chat"},
            // (on-screen celebrations; power-up message effects)
            {PatchSettings.HIDE_CELEBRATIONS, "~celebration", "^chat-message-effect-"},
    };
    /** What the script is called in React Native's logs and errors. */
    static final String SOURCE_URL = "morphed-interface.js";
    /** How many test ids debug mode logs at most a start (rows' ids carry channel names: no end otherwise). */
    static final int SEEN_MAX = 3000;

    /** React Native's hosts seen starting, for a reload; and the script each last started with. */
    private static final List<WeakReference<Object>> HOSTS = new ArrayList<>();
    private static volatile String loaded;
    /** Whether the Interface patch is in (it calls load): without it, nothing here or in InterfaceTweaks acts. */
    private static volatile boolean patched;
    /** Why the last start couldn't take the script, or null: shown on the Interface page until a start takes it. */
    private static volatile String problem;

    private InterfacePrelude() {
    }

    /**
     * React Native begins loading Twitch's script (ReactInstance.loadJSBundle): this one goes first. Never throws:
     * a failure leaves Twitch's screens as they are and says why on the Interface page.
     */
    public static void load(Object reactInstance) {
        patched = true;
        InterfaceTweaks.newStart(); // (React Native's screens start over: Home opens on its first tab again)
        try {
            remember(host(reactInstance));
            String script = script(on(), DebugMode.isOn(App.application()));
            Context context = App.application();
            if (context == null) throw new IllegalStateException("no app context");
            File file = new File(context.getCacheDir(), SOURCE_URL);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(script.getBytes(StandardCharsets.UTF_8));
            }
            // (private in the app: React Native's own Java calls it, this goes past that)
            Method run = reactInstance.getClass().getDeclaredMethod("loadJSBundleFromFile", String.class, String.class);
            run.setAccessible(true);
            run.invoke(reactInstance, file.getAbsolutePath(), SOURCE_URL);
            loaded = script;
            if (problem != null) DebugLog.log("Interface: script loaded again");
            problem = null;
            DebugLog.log("Interface: script loaded (" + on().size() + " changes on)");
        } catch (Throwable t) {
            Throwable cause = t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null
                    ? t.getCause() : t;
            problem = cause.getClass().getSimpleName() + (cause.getMessage() == null ? "" : ": " + cause.getMessage());
            Log.e(App.TAG, "Interface script failed", cause);
            DebugLog.log("Interface: script failed: " + problem);
        }
    }

    public static boolean patched() {
        return patched;
    }

    /** Why the Interface changes on React Native's screens couldn't be made at the last start, or null. */
    public static String problem() {
        return problem;
    }

    /**
     * The Interface page closed: if the switches now make a different script than React Native started with, its
     * screens restart with the new one (Twitch's own reload).
     */
    public static void applyChanges() {
        String wanted = script(on(), DebugMode.isOn(App.application()));
        if (loaded == null || wanted.equals(loaded)) return;
        int reloaded = 0;
        synchronized (HOSTS) {
            for (Iterator<WeakReference<Object>> it = HOSTS.iterator(); it.hasNext(); ) {
                Object host = it.next().get();
                if (host == null) {
                    it.remove();
                    continue;
                }
                try {
                    host.getClass().getMethod("reload", String.class).invoke(host, "Interface changes");
                    reloaded++;
                } catch (Throwable t) {
                    problem = "Twitch's screens couldn't restart: " + t;
                    Log.e(App.TAG, "React Native reload failed", t);
                }
            }
        }
        DebugLog.log("Interface: changes made, " + reloaded + " React Native screens restarted");
    }

    /** The rules of the switches that are on. */
    static List<String[]> on() {
        List<String[]> on = new ArrayList<>();
        for (String[] rule : RULES) {
            if (PatchSettings.get(rule[0])) on.add(rule);
        }
        return on;
    }

    /**
     * The script: it wraps the module system's define (__d, set by Twitch's script), so every module's exports are
     * seen as it's made; React's createElement and the JSX runtime's jsx and jsxs are wrapped to make nothing of an
     * element whose testID is left out. With debug on, each test id is logged the first time it's drawn.
     */
    static String script(List<String[]> rules, boolean debug) {
        StringBuilder exact = new StringBuilder(), starts = new StringBuilder(), has = new StringBuilder();
        for (String[] rule : rules) {
            for (int i = 1; i < rule.length; i++) {
                StringBuilder into = rule[i].charAt(0) == '=' ? exact : rule[i].charAt(0) == '^' ? starts : has;
                if (into.length() > 0) into.append(',');
                into.append(quote(rule[i].substring(1)));
            }
        }
        return "(function(g){'use strict';\n"
                + "var EXACT={};[" + exact + "].forEach(function(id){EXACT[id]=1;});\n"
                + "var STARTS=[" + starts + "],HAS=[" + has + "],DEBUG=" + debug + ",SEEN={},seen=0;\n"
                + "function log(m){try{if(typeof g.nativeLoggingHook==='function')g.nativeLoggingHook('TwitchMorphed '+m,1);}catch(e){}}\n"
                + "function out(p){if(p==null)return false;var id=p.testID;if(typeof id!=='string')return false;\n"
                + " if(DEBUG&&!SEEN[id]&&seen<" + SEEN_MAX + "){SEEN[id]=1;seen++;log('testID '+id);}\n"
                + " if(EXACT[id]===1)return true;var i;for(i=0;i<STARTS.length;i++)if(id.indexOf(STARTS[i])===0)return true;\n"
                + " for(i=0;i<HAS.length;i++)if(id.indexOf(HAS[i])>=0)return true;return false;}\n"
                + "function wrap(e,name){var f=e[name];if(typeof f!=='function'||f.__morphed)return;\n"
                + " var w=function(t,p){return out(p)?null:f.apply(this,arguments);};w.__morphed=true;\n"
                + " try{e[name]=w;}catch(x){log('could not wrap '+name+': '+x);}}\n"
                + "function patch(e){if(e==null||(typeof e!=='object'&&typeof e!=='function'))return;\n"
                + " if(typeof e.jsx==='function'&&typeof e.jsxs==='function'){wrap(e,'jsx');wrap(e,'jsxs');}\n"
                + " if(typeof e.createElement==='function'&&typeof e.cloneElement==='function'&&e.Component)wrap(e,'createElement');}\n"
                + "function factory(f){if(typeof f!=='function')return f;return function(){var r=f.apply(this,arguments);\n"
                + " try{var m=arguments[4];if(m)patch(m.exports);}catch(x){log('module check failed: '+x);}return r;};}\n"
                + "var define;Object.defineProperty(g,'__d',{configurable:true,get:function(){return define;},\n"
                + " set:function(d){define=typeof d!=='function'?d:function(){arguments[0]=factory(arguments[0]);return d.apply(this,arguments);};}});\n"
                + "log('interface script on');\n"
                + "})(typeof globalThis!=='undefined'?globalThis:this);\n";
    }

    /** A JS string literal of s (test ids: plain, but quoted fully all the same). */
    static String quote(String s) {
        StringBuilder out = new StringBuilder("'");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' || c == '\\') out.append('\\').append(c);
            else if (c < 0x20 || c > 0x7e) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('\'').toString();
    }

    /** The host (ReactHostImpl) behind a React Native instance: its context's host field, found by type. */
    private static Object host(Object reactInstance) throws IllegalAccessException {
        Object context = fieldOfType(reactInstance, "BridgelessReactContext");
        return context == null ? null : fieldOfType(context, "ReactHostImpl");
    }

    private static Object fieldOfType(Object owner, String typeName) throws IllegalAccessException {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!field.getType().getSimpleName().equals(typeName)) continue;
                field.setAccessible(true);
                return field.get(owner);
            }
        }
        return null;
    }

    private static void remember(Object host) {
        if (host == null) {
            DebugLog.log("Interface: React Native's host not found; a change of the switches applies at the next start");
            return;
        }
        synchronized (HOSTS) {
            for (Iterator<WeakReference<Object>> it = HOSTS.iterator(); it.hasNext(); ) {
                Object known = it.next().get();
                if (known == null) it.remove();
                else if (known == host) return;
            }
            HOSTS.add(new WeakReference<>(host));
        }
    }
}
