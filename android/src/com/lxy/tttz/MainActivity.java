package com.lxy.tttz;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidplatform.net";
    private static final String BASE = "https://" + HOST + "/";

    private WebView web;
    private PermissionRequest pendingCam;
    private TextToSpeech tts;
    private long lastBack = 0L;
    private boolean usedFallback = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);

        // 跳绳时屏幕不能灭，否则摄像头一黑识别就断
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0A0C14);
        web = new WebView(this);
        web.setBackgroundColor(0xFF0A0C14);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);            // localStorage：成绩单就靠它
        s.setMediaPlaybackRequiresUserGesture(false);
        // 只在 https 本地域加载失败时，退回 file:///android_asset 兼容模式，所以要开文件访问
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        if (Build.VERSION.SDK_INT >= 26) {
            s.setSafeBrowsingEnabled(false);
        }

        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
                    tts.setSpeechRate(1.05f);
                }
            }
        });
        web.addJavascriptInterface(new TtsBridge(), "NativeTTS");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                return serve(req.getUrl().toString());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                // 单文件离线应用，不允许跳外链
                return true;
            }
            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame() && !usedFallback) {
                    // 某些机型的 WebView 对自定义域的拦截不生效，主页面会白屏；
                    // 这时退回 file:// 资产，至少手动点按模式还能用
                    usedFallback = true;
                    view.loadUrl("file:///android_asset/index.html");
                    Toast.makeText(MainActivity.this,
                            "已切到兼容模式（摄像头可能不可用，可先用「手动点按」）",
                            Toast.LENGTH_LONG).show();
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            request.grant(request.getResources());
                        } else {
                            pendingCam = request;
                            requestPermissions(new String[]{Manifest.permission.CAMERA}, 7);
                        }
                    }
                });
            }
        });

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 7);
        }

        web.loadUrl(BASE + "index.html");
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] grants) {
        if (code == 7 && pendingCam != null) {
            if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
                pendingCam.grant(pendingCam.getResources());
            } else {
                // 拒绝了也要给页面一个答复，否则 getUserMedia 永远挂着不 reject
                pendingCam.deny();
                Toast.makeText(this, "没有摄像头权限，可以用「手动点按」模式", Toast.LENGTH_LONG).show();
            }
            pendingCam = null;
        }
    }

    /** 把 https://appassets.androidplatform.net/... 映射到 APK 内的 assets */
    private WebResourceResponse serve(String url) {
        if (url == null || !url.startsWith(BASE)) {
            return null;
        }
        String path = url.substring(BASE.length());
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        int h = path.indexOf('#');
        if (h >= 0) path = path.substring(0, h);
        if (path.length() == 0) path = "index.html";
        if (path.contains("..")) {
            return null;
        }
        try {
            InputStream in = getAssets().open(path);
            Map<String, String> headers = new HashMap<String, String>();
            headers.put("Cache-Control", "no-store");
            headers.put("Access-Control-Allow-Origin", "*");
            return new WebResourceResponse(mime(path), "utf-8", 200, "OK", headers, in);
        } catch (IOException e) {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                    new HashMap<String, String>(), new ByteArrayInputStream("not found".getBytes()));
        }
    }

    private String mime(String p) {
        if (p.endsWith(".html")) return "text/html";
        if (p.endsWith(".js")) return "application/javascript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".json")) return "application/json";
        return "application/octet-stream";
    }

    private class TtsBridge {
        @JavascriptInterface
        public void speak(String text) {
            if (tts == null || text == null || text.length() == 0) return;
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tttz");
        }
        @JavascriptInterface
        public void stop() {
            if (tts != null) tts.stop();
        }
    }

    @Override
    public void onBackPressed() {
        // 正在跑就交给网页暂停；否则两次返回才退出，避免手滑把一局丢了
        if (web != null) {
            web.evaluateJavascript(
                "(function(){try{if(window.__tttzBack){return window.__tttzBack();}return 'no';}catch(e){return 'no';}})()",
                null);
        }
        long now = System.currentTimeMillis();
        if (now - lastBack < 2000) {
            super.onBackPressed();
        } else {
            lastBack = now;
            Toast.makeText(this, "再按一次退出", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) {
            web.onPause();
            // 退到后台就停下，别让摄像头空转耗电
            web.evaluateJavascript("(function(){try{if(window.__tttzBack)window.__tttzBack();}catch(e){}})()", null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (web != null) { web.destroy(); }
        super.onDestroy();
    }
}
