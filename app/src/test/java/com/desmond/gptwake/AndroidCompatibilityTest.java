package com.desmond.gptwake;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 32)
public class AndroidCompatibilityTest {
    @Test
    public void notificationStopWorksOnMinimumAndroidVersion() {
        var lifecycle = Robolectric.buildService(WakeService.class).create();
        try {
            WakeService service = lifecycle.get();
            assertEquals(Service.START_NOT_STICKY, service.onStartCommand(
                    new Intent(service, WakeService.class).setAction(WakeService.ACTION_STOP), 0, 1));
        } finally {
            lifecycle.destroy();
        }
    }

    @Test
    public void exportedAssistantLaunchesOnMinimumAndroidVersion() {
        Context context = RuntimeEnvironment.getApplication();
        ComponentName component = new ComponentName(
                "com.openai.chatgpt", "com.openai.voice.assistant.AssistantActivity");
        ActivityInfo info = new ActivityInfo();
        info.packageName = component.getPackageName();
        info.name = component.getClassName();
        info.exported = true;
        shadowOf(context.getPackageManager()).addOrUpdateActivity(info);

        assertTrue(GptLauncher.launchDirect(context));
        assertEquals(component, shadowOf(RuntimeEnvironment.getApplication())
                .getNextStartedActivity().getComponent());
    }

    @Test
    public void unexportedAssistantIsNotLaunched() {
        Context context = RuntimeEnvironment.getApplication();
        ActivityInfo info = new ActivityInfo();
        info.packageName = "com.openai.chatgpt";
        info.name = "com.openai.voice.assistant.AssistantActivity";
        info.exported = false;
        shadowOf(context.getPackageManager()).addOrUpdateActivity(info);

        assertFalse(GptLauncher.launchDirect(context));
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity());
    }

    @Test
    public void deeplinkCarriesTheVoiceShortcutExtra() {
        Context context = RuntimeEnvironment.getApplication();

        assertTrue(GptLauncher.launchDeeplink(context));

        Intent started = shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, started.getAction());
        assertEquals("https://chat.com/?mode=voice", started.getDataString());
        assertEquals("com.openai.chatgpt", started.getPackage());
        // Current ChatGPT opens voice mode from this link only with its launcher shortcut's marker.
        assertEquals("launcher_shortcut", started.getStringExtra(
                "com.openai.feature.shortcut.impl.ShortcutInitializer.EXTRA_SHORTCUT"));
    }
}
