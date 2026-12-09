# TAHA AI — Jarvis Pro Android project (v2.0)

This is an Android Studio source project, not an APK. It upgrades the supplied TAHA starter with:

- Gemini API support (`gemini-2.5-flash` default) and OpenAI-compatible chat-completions provider.
- Separate provider/model/key settings on every phone. API keys are stored using AndroidX EncryptedSharedPreferences backed by Android Keystore.
- API connection test in Settings.
- User-started continuous background speech recognition, AI replies and spoken answers while the app is minimized, with a visible foreground-service notification and Stop action.
- A draggable, animated floating TAHA orb overlay.
- In-app camera capture and image questions for vision-capable Gemini/OpenAI-compatible models.
- Urdu, Hindi, English and device-default recognition/TTS language settings.
- Only YouTube, Google and Maps shortcuts; no flashlight/battery suggestion panel.

## Build APK

1. Extract this ZIP.
2. Open the `TAHA_AI_JARVIS_PRO_UPDATED` folder in Android Studio (recent version recommended).
3. Let Gradle sync. Android Studio may download Gradle/SDK dependencies.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).
5. Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## First setup on each phone

1. Install and open TAHA AI.
2. Open Settings. Choose Gemini or OpenAI-compatible provider.
3. Enter that phone owner's own API key and model. Gemini default model is `gemini-2.5-flash`; default OpenAI model is `gpt-4o-mini`.
4. Save and use Test API. Gemini keys can be created at https://aistudio.google.com/apikey . API provider usage may incur charges.
5. Tap **START BACKGROUND ASSISTANT**. Grant microphone and notification permission. Grant **Display over other apps** when Android opens that settings screen. Return to TAHA and tap Start again if needed.
6. Android displays an ongoing notification while the microphone service is active. Use its **STOP LISTENING** action or the app's Stop button to end listening.

## Important Android limitations

- This is continuous listening after the user explicitly starts it; it is not an always-on hidden hotword detector. No microphone capture runs before the user starts the service. Android's microphone privacy indicator and ongoing notification remain visible.
- Android 12+ restricts starting microphone foreground services from the background. Start TAHA while its activity is visible. Some manufacturers' battery managers may still stop services; allow background activity for TAHA in device settings if needed.
- Speech recognition quality and Urdu/Roman Urdu support depend on the phone's installed recognition service and language packs. This project restarts recognition after each utterance, but third-party speech services may still interrupt or throttle long-running sessions.
- The floating orb requires the user's **Display over other apps** permission. It opens TAHA when tapped; it is not an accessibility service and does not secretly control other apps.
- Camera analysis is an in-app capture, not continuous background camera streaming. Android does not allow an ordinary background assistant to silently use the camera.
- Image questions require a vision-capable model. The uploaded red MP4 wallpaper is included as a reference asset but is not installed as the phone's system live wallpaper in this APK.
- The Gemini/OpenAI API key is stored encrypted locally per device. For a public commercial release, use a secure backend, user authentication, quotas and abuse controls; no client-side app can make a user-provided key impossible to extract from a compromised device.
- No APK build was performed in this environment. Build and test on Android Studio with JDK 17 and Android SDK 35 before installing on a real phone.
