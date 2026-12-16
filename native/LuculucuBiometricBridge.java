package com.valan.luculucupos;

import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import org.json.JSONObject;

public class LuculucuBiometricBridge {
    private final FragmentActivity activity;
    private final WebView webView;
    private boolean running = false;

    public LuculucuBiometricBridge(FragmentActivity activity, WebView webView) {
        this.activity = activity;
        this.webView = webView;
    }

    @JavascriptInterface
    public boolean isAvailable() {
        try {
            int result = BiometricManager.from(activity)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG
                    | BiometricManager.Authenticators.BIOMETRIC_WEAK);
            return result == BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Exception e) {
            return false;
        }
    }

    @JavascriptInterface
    public void authenticate() {
        if (running) return;
        running = true;
        activity.runOnUiThread(() -> {
            try {
                BiometricPrompt prompt = new BiometricPrompt(activity,
                    ContextCompat.getMainExecutor(activity),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                            running = false;
                            sendResult(true, "");
                        }

                        @Override
                        public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                            running = false;
                            sendResult(false, "Sidik jari dibatalkan. Pakai PIN.");
                        }

                        @Override
                        public void onAuthenticationFailed() {
                            // Tetap menunggu percobaan berikutnya dari sistem.
                        }
                    });

                BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Buka Luculucu POS")
                    .setSubtitle("Tempelkan sidik jari untuk masuk")
                    .setNegativeButtonText("Pakai PIN")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG
                        | BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .build();
                prompt.authenticate(info);
            } catch (Exception e) {
                running = false;
                sendResult(false, "Sidik jari tidak tersedia. Pakai PIN.");
            }
        });
    }

    private void sendResult(boolean ok, String message) {
        String quoted;
        try {
            quoted = JSONObject.quote(message == null ? "" : message);
        } catch (Exception e) {
            quoted = "\"\"";
        }
        final String js = "window.onBiometricResult && window.onBiometricResult(" + ok + "," + quoted + ")";
        webView.post(() -> webView.evaluateJavascript(js, null));
    }
}
