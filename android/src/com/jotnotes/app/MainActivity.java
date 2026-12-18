package com.jotnotes.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Jot for Android: the live web app, full screen, with no browser bars.
 * It loads the site on GitHub Pages, so every update there reaches the app; the site's
 * service worker keeps it working offline after the first open. Notes stay on the device.
 * Built the same way as Who's Budgeting Pro's Android app.
 */
public class MainActivity extends Activity {
    static final String HOME = "https://mohammedprofessional38-dotcom.github.io/jot/";
    static final String HOST = "mohammedprofessional38-dotcom.github.io";
    static final String PATH = "/jot/";
    static final String OFFLINE = "file:///android_asset/offline.html";
    static final int PICK_FILE = 1, SAVE_FILE = 2;

    WebView web;
    ValueCallback<Uri[]> fileCallback;
    String pendingText;      // a transfer file waiting to be saved
    String incoming;         // a transfer file opened with Jot, waiting for the page to load
    boolean loaded;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        // phones stay upright; tablets (600dp and wider) turn freely, and wide screens get the two-pane layout
        boolean tablet = getResources().getConfiguration().smallestScreenWidthDp >= 600;
        setRequestedOrientation(tablet ? ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                                       : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        web = new WebView(this);
        web.setBackgroundColor(0xFF161513);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // notes, tasks and projects live in localStorage
        s.setDatabaseEnabled(true);            // photos live in IndexedDB
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setSupportZoom(false);
        s.setTextZoom(100);                    // the app sizes its own text; a huge system font would break the layout
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setUserAgentString(s.getUserAgentString() + " JotApp/1.0");

        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String path = u.getPath() == null ? "" : u.getPath();
                if (HOST.equals(u.getHost()) && path.startsWith(PATH)) return false;   // Jot itself
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); }                // anything else opens in the browser
                catch (ActivityNotFoundException ignored) {}
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                loaded = url != null && url.startsWith(HOME);
                deliverIncoming();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                // first open with no internet (and nothing saved yet): a friendly page instead of an error
                if (request.isForMainFrame()) view.loadUrl(OFFLINE);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                boolean images = false;
                for (String t : params.getAcceptTypes()) if (t != null && t.startsWith("image")) images = true;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                // photos for notes and mood boards; transfer files can be any type, since .json often has none on Android
                i.setType(images ? "image/*" : "*/*");
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try { startActivityForResult(Intent.createChooser(i, images ? "Add photos" : "Choose a transfer file"), PICK_FILE); }
                catch (ActivityNotFoundException e) { fileCallback = null; return false; }
                return true;
            }
        });

        readIncoming(getIntent());
        if (saved != null) web.restoreState(saved);
        else web.loadUrl(HOME);
    }

    /** A transfer file opened with Jot from Files, Drive, email or a chat app. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        readIncoming(intent);
        deliverIncoming();
    }

    void readIncoming(Intent intent) {
        if (intent == null) return;
        Uri uri = null;
        if (Intent.ACTION_VIEW.equals(intent.getAction())) uri = intent.getData();
        else if (Intent.ACTION_SEND.equals(intent.getAction())) uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if (uri == null) return;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            incoming = new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open that file.", Toast.LENGTH_LONG).show();
        }
    }

    void deliverIncoming() {
        if (incoming == null || !loaded) return;
        String js = "window.jotOpenTransfer && window.jotOpenTransfer(" + JSONObject.quote(incoming) + ")";
        incoming = null;
        web.evaluateJavascript(js, null);
    }

    /** Called from the web app. */
    class Bridge {
        /** "Make transfer file": Android's own save screen, so you choose where it goes. */
        @JavascriptInterface
        public void saveFile(final String name, final String text) {
            runOnUiThread(new Runnable() { @Override public void run() {
                pendingText = text;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_TITLE, name);
                try { startActivityForResult(i, SAVE_FILE); }
                catch (ActivityNotFoundException e) { Toast.makeText(MainActivity.this, "No app to save files with.", Toast.LENGTH_LONG).show(); }
            }});
        }

        /** The status and navigation bars follow the theme: Jot and Jot Noir dark, Jot Ivory light. */
        @JavascriptInterface
        public void setBars(final String color, final boolean light) {
            runOnUiThread(new Runnable() { @Override public void run() {
                int c;
                try { c = Color.parseColor(color); } catch (Exception e) { return; }
                Window w = getWindow();
                w.setStatusBarColor(c);
                w.setNavigationBarColor(c);
                web.setBackgroundColor(c);
                View d = w.getDecorView();
                int f = d.getSystemUiVisibility();
                int lightBars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) lightBars |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                d.setSystemUiVisibility(light ? (f | lightBars) : (f & ~lightBars));
            }});
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_FILE && fileCallback != null) {
            Uri[] picked = null;
            if (result == RESULT_OK && data != null) {
                ClipData clip = data.getClipData();
                if (clip != null && clip.getItemCount() > 0) {
                    picked = new Uri[clip.getItemCount()];
                    for (int k = 0; k < picked.length; k++) picked[k] = clip.getItemAt(k).getUri();
                } else if (data.getData() != null) picked = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(picked);
            fileCallback = null;
        } else if (request == SAVE_FILE) {
            Uri uri = (result == RESULT_OK && data != null) ? data.getData() : null;
            if (uri != null && pendingText != null) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(pendingText.getBytes(StandardCharsets.UTF_8));
                    Toast.makeText(this, "Transfer file saved.", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Couldn't save the file.", Toast.LENGTH_LONG).show();
                }
            }
            pendingText = null;
        }
    }

    /** Back closes what's open first (a sheet, a photo, the + menu), then steps back through Jot, then leaves. */
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(window.androidBack && window.androidBack()) ? '1' : '0'", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) {
                if (!"\"1\"".equals(v)) {
                    if (web.canGoBack()) web.goBack();
                    else finish();
                }
            }
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onPause() { web.onPause(); CookieManager.getInstance().flush(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
