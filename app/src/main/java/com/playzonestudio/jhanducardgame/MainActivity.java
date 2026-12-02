package com.playzonestudio.jhanducardgame;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

import com.unity3d.ads.IUnityAdsInitializationListener;
import com.unity3d.ads.IUnityAdsLoadListener;
import com.unity3d.ads.IUnityAdsShowListener;
import com.unity3d.ads.UnityAds;
import com.unity3d.ads.UnityAdsShowOptions;

public class MainActivity extends AppCompatActivity {

    private static final String UNITY_GAME_ID = "800463384";
    private static final String PLACEMENT_ID = "BP_Rewarded_Android";
    private static final boolean TEST_MODE = false;
    private static final int MAX_RETRIES = 5;
    private static final long RETRY_DELAY_MS = 8000;

    private WebView webView;
    private final Handler retryHandler = new Handler(Looper.getMainLooper());
    private boolean isAdLoaded = false;
    private boolean isAdLoading = false;
    private boolean isAppActive = true;
    private int retryCount = 0;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        hideSystemUI();

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new WebAppInterface(), "Android");
        setContentView(webView);

        webView.loadUrl("file:///android_asset/index.html");
        initUnityAds();
    }

    private void initUnityAds() {
        if (UnityAds.isInitialized()) {
            loadRewardedAd();
            return;
        }
        UnityAds.initialize(getApplicationContext(), UNITY_GAME_ID, TEST_MODE, new IUnityAdsInitializationListener() {
            @Override
            public void onInitializationComplete() {
                retryCount = 0;
                loadRewardedAd();
            }

            @Override
            public void onInitializationFailed(UnityAds.UnityAdsInitializationError error, String message) {
                isAdLoaded = false;
                if (isAppActive && retryCount < MAX_RETRIES) {
                    retryCount++;
                    retryHandler.postDelayed(() -> initUnityAds(), RETRY_DELAY_MS);
                }
            }
        });
    }

    private void loadRewardedAd() {
        if (isAdLoaded || isAdLoading) return;
        if (!UnityAds.isInitialized()) {
            initUnityAds();
            return;
        }

        isAdLoading = true;
        UnityAds.load(PLACEMENT_ID, new IUnityAdsLoadListener() {
            @Override
            public void onUnityAdsAdLoaded(String placementId) {
                isAdLoading = false;
                isAdLoaded = true;
                retryCount = 0;
            }

            @Override
            public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                isAdLoading = false;
                isAdLoaded = false;
                if (isAppActive && retryCount < MAX_RETRIES) {
                    retryCount++;
                    retryHandler.postDelayed(() -> loadRewardedAd(), RETRY_DELAY_MS);
                }
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        isAppActive = false;
        retryHandler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        isAppActive = true;
        if (!isAdLoaded && !isAdLoading) {
            retryCount = 0;
            loadRewardedAd();
        }
    }

    private void hideSystemUI() {
        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUI();
    }

    public class WebAppInterface {
        @JavascriptInterface
        public void showRewardedAd() {
            runOnUiThread(() -> {
                if (isAdLoaded) {
                    isAdLoaded = false;
                    retryCount = 0;
                    UnityAds.show(MainActivity.this, PLACEMENT_ID, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
                        @Override
                        public void onUnityAdsShowFailure(String placementId, UnityAds.UnityAdsShowError error, String message) {
                            webView.evaluateJavascript("window.onUnityRewardedFailed && window.onUnityRewardedFailed('Ad load nahi hua, thodi der baad try karein.');", null);
                            loadRewardedAd();
                        }

                        @Override
                        public void onUnityAdsShowStart(String placementId) {}

                        @Override
                        public void onUnityAdsShowClick(String placementId) {}

                        @Override
                        public void onUnityAdsShowComplete(String placementId, UnityAds.UnityAdsShowCompletionState state) {
                            if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                webView.evaluateJavascript("window.onUnityRewardedComplete && window.onUnityRewardedComplete();", null);
                            } else {
                                webView.evaluateJavascript("window.onUnityRewardedFailed && window.onUnityRewardedFailed('Ad poora nahi dekha gaya.');", null);
                            }
                            loadRewardedAd();
                        }
                    });
                } else {
                    webView.evaluateJavascript("window.onUnityRewardedFailed && window.onUnityRewardedFailed('Ad abhi load ho raha hai, 5 second baad try karein.');", null);
                    retryCount = 0;
                    isAdLoading = false;
                    loadRewardedAd();
                }
            });
        }
    }
}
