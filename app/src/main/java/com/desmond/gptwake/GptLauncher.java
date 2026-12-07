package com.desmond.gptwake;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;

public final class GptLauncher {

    private static final String GPT_PACKAGE = "com.openai.chatgpt";

    private static final ComponentName GPT_VOICE_COMPONENT = new ComponentName(
            GPT_PACKAGE, "com.openai.voice.assistant.AssistantActivity");

    // ChatGPT (verified on 1.2026.314) only enters voice mode from chat.com/?mode=voice when
    // the intent carries the same marker as its own launcher "Voice" shortcut; without it the
    // link just opens the home screen. AssistantActivity is no longer exported in that version.
    private static final String GPT_SHORTCUT_EXTRA =
            "com.openai.feature.shortcut.impl.ShortcutInitializer.EXTRA_SHORTCUT";
    private static final String GPT_SHORTCUT_VALUE = "launcher_shortcut";

    public static boolean launchDirect(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            ActivityInfo info = pm.getActivityInfo(
                    GPT_VOICE_COMPONENT, 0);
            if (!info.exported) throw new IllegalStateException("AssistantActivity not exported");
            if (info.permission != null) {
                throw new IllegalStateException("AssistantActivity needs " + info.permission);
            }
            context.startActivity(new Intent()
                    .setComponent(GPT_VOICE_COMPONENT)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            L.i("DIRECT_LAUNCH_OK");
            return true;
        } catch (Throwable t) {
            L.e("DIRECT_LAUNCH_FAIL", t);
            return false;
        }
    }

    public static boolean launchDeeplink(Context context) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://chat.com/?mode=voice"))
                    .setPackage(GPT_PACKAGE)
                    .putExtra(GPT_SHORTCUT_EXTRA, GPT_SHORTCUT_VALUE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            L.i("DEEPLINK_LAUNCH_OK");
            return true;
        } catch (Throwable t) {
            L.e("DEEPLINK_LAUNCH_FAIL", t);
            return false;
        }
    }

    public static boolean launch(Context context) {
        return launchDirect(context) || launchDeeplink(context);
    }
}
