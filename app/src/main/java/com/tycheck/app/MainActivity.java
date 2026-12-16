package com.tycheck.app;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private Store store;
    private WebView web;
    private TextView banner;
    private LinearLayout prompt;
    private TextView promptText;
    private Button promptButton;

    private String loadedUrl = null;
    private boolean autoProfileAsked = false;
    private boolean autoScanAsked = false;
    private String scriptTemplate;

    private ValueCallback<Uri[]> fileCallback;

    private final ActivityResultLauncher<ScanOptions> scanLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                String text = result.getContents();
                if (text == null) return; // 취소
                if (!Store.isValidCheckUrl(text)) {
                    Toast.makeText(this, "현장 안전체크 QR이 아닙니다. 다시 찍어 주세요.", Toast.LENGTH_LONG).show();
                    return;
                }
                store.saveUrl(text.trim());
                loadedUrl = null;
                refresh();
            });

    private final ActivityResultLauncher<Intent> fileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(
                            WebChromeClient.FileChooserParams.parseResult(r.getResultCode(), r.getData()));
                    fileCallback = null;
                }
            });

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        scriptTemplate = readAsset("autofill.js");
        buildUi();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (web.getVisibility() == View.VISIBLE && web.canGoBack()) {
                    web.goBack();
                } else {
                    finish();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    /** 상태에 따라: 정보등록 → QR찍기 → 체크페이지 */
    private void refresh() {
        if (!store.hasProfile()) {
            showPrompt("처음 한 번, 내 정보를 등록해 주세요.", "내 정보 등록", this::openProfile);
            if (!autoProfileAsked) { autoProfileAsked = true; openProfile(); }
            return;
        }
        String url = store.currentUrl();
        if (url == null) {
            showPrompt("이번 주 현장 QR을\n한 번만 찍어 주세요.\n(금요일마다 새 QR)", "QR 찍기", this::startScan);
            if (!autoScanAsked) { autoScanAsked = true; startScan(); }
            return;
        }
        prompt.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        if (!url.equals(loadedUrl)) {
            loadedUrl = url;
            setBanner("불러오는 중…", false);
            web.loadUrl(url);
        }
    }

    private void openProfile() {
        startActivity(new Intent(this, ProfileActivity.class));
    }

    private void startScan() {
        ScanOptions o = new ScanOptions();
        o.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        o.setPrompt("현장 안전체크 QR을 네모 안에 맞춰 주세요");
        o.setBeepEnabled(true);
        o.setOrientationLocked(false);
        scanLauncher.launch(o);
    }

    // ---------------- UI ----------------

    @SuppressLint("SetJavaScriptEnabled")
    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        banner = new TextView(this);
        banner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        banner.setTypeface(Typeface.DEFAULT_BOLD);
        banner.setTextColor(Color.WHITE);
        banner.setPadding(dp(14), dp(10), dp(14), dp(10));
        banner.setBackgroundColor(Color.parseColor("#555555"));
        banner.setVisibility(View.GONE);
        root.addView(banner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        web.addJavascriptInterface(new Bridge(), "TYApp");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                injectAutofill();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                try {
                    fileLauncher.launch(p.createIntent());
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });
        web.setVisibility(View.GONE);
        body.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        prompt = new LinearLayout(this);
        prompt.setOrientation(LinearLayout.VERTICAL);
        prompt.setGravity(Gravity.CENTER);
        prompt.setPadding(dp(32), dp(32), dp(32), dp(32));
        promptText = new TextView(this);
        promptText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        promptText.setGravity(Gravity.CENTER);
        promptText.setLineSpacing(0, 1.2f);
        prompt.addView(promptText);
        promptButton = new Button(this);
        promptButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        lp.topMargin = dp(28);
        prompt.addView(promptButton, lp);
        body.addView(prompt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
    }

    private void showPrompt(String msg, String button, Runnable action) {
        web.setVisibility(View.GONE);
        banner.setVisibility(View.GONE);
        prompt.setVisibility(View.VISIBLE);
        promptText.setText(msg);
        promptButton.setText(button);
        promptButton.setOnClickListener(v -> action.run());
    }

    private void setBanner(String msg, boolean done) {
        banner.setVisibility(View.VISIBLE);
        banner.setText(msg);
        banner.setBackgroundColor(Color.parseColor(done ? "#1E7B34" : "#555555"));
    }

    // ---------------- 자동 입력 ----------------

    private void injectAutofill() {
        if (scriptTemplate == null) return;
        String js = scriptTemplate.replace("__PROFILE__", store.profileJson().toString());
        web.evaluateJavascript(js, null);
    }

    /** 페이지 안의 스크립트가 앱에 상태를 알려주는 통로 (표시용 문자열만 받음) */
    private class Bridge {
        @JavascriptInterface
        public void status(String msg, boolean done) {
            runOnUiThread(() -> setBanner(msg, done));
        }

        @JavascriptInterface
        public void expired() {
            runOnUiThread(() -> {
                store.clearUrl();
                loadedUrl = null;
                autoScanAsked = false;
                Toast.makeText(MainActivity.this, "QR 유효기간이 지났습니다. 새 QR을 찍어 주세요.", Toast.LENGTH_LONG).show();
                refresh();
            });
        }
    }

    // ---------------- 메뉴 ----------------

    @Override
    public boolean onCreateOptionsMenu(Menu m) {
        m.add(0, 1, 0, "QR 다시 찍기");
        m.add(0, 2, 0, "내 정보 수정");
        m.add(0, 3, 0, "처음부터 다시");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case 1: startScan(); return true;
            case 2: openProfile(); return true;
            case 3:
                loadedUrl = null;
                refresh();
                return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ---------------- util ----------------

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
