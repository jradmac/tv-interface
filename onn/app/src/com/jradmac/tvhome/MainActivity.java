package com.jradmac.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.widget.FrameLayout;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.util.List;

/**
 * Jared's TV Home: shows the TV interface served by the Chromebox full screen, as the onn's home screen.
 * The Chromebox sends the page address once with:  am start -n com.jradmac.tvhome/.MainActivity --es url "http://..."
 * If the Chromebox can't be reached, a simple built-in screen lists the installed apps so the TV is never stuck.
 */
public class MainActivity extends Activity {
  static final String DEFAULT_URL = "http://192.168.0.207/tv/";
  static final int PAGE_WIDTH = 1920;   // the TV page is laid out for a 1920-wide screen, like the Chromebox kiosk
  WebView web;
  WebView svc;          // second view for web services (Apple Music, Chrome, Claude, School...), driven by the box over CDP
  FrameLayout root;
  static final String DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36";
  SharedPreferences prefs;
  final Handler ui = new Handler(Looper.getMainLooper());
  boolean showingFallback = false;
  int retries = 0;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    prefs = getSharedPreferences("tvhome", MODE_PRIVATE);
    WebView.setWebContentsDebuggingEnabled(true);
    web = new WebView(this);
    web.setBackgroundColor(Color.WHITE);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setUseWideViewPort(true);
    s.setLoadWithOverviewMode(true);
    s.setSupportZoom(false);
    s.setBuiltInZoomControls(false);
    s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
    s.setUserAgentString(s.getUserAgentString() + " TVHome/1 onn");
    // Scale so the page sees a 1920-wide screen whatever the onn's display density is.
    float density = getResources().getDisplayMetrics().density;
    int widthPx = getResources().getDisplayMetrics().widthPixels;
    web.setInitialScale(Math.round(100f * widthPx / PAGE_WIDTH / 1f));
    web.addJavascriptInterface(new Bridge(), "OnnTV");
    web.setWebChromeClient(new WebChromeClient());
    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageFinished(WebView v, String url) {
        if (url.startsWith("http")) { retries = 0; fixViewport(); }
      }
      @Override public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
        if (req.isForMainFrame()) showFallback();
      }
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
        Uri u = req.getUrl();
        String sc = u.getScheme();
        if ("http".equals(sc) || "https".equals(sc)) return false;
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) {}
        return true;
      }
    });
    web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    root = new FrameLayout(this);
    root.addView(web, new FrameLayout.LayoutParams(-1, -1));
    setContentView(root);
    CookieManager.getInstance().setAcceptCookie(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
    takeUrl(getIntent());
    load();
    handleService(getIntent());
  }

  void fixViewport() {
    web.evaluateJavascript("(function(){var m=document.querySelector('meta[name=viewport]');"
      + "if(!m){m=document.createElement('meta');m.name='viewport';document.head.appendChild(m);}"
      + "m.content='width=" + PAGE_WIDTH + ", user-scalable=no';})()", null);
  }

  boolean takeUrl(Intent i) {
    if (i == null) return false;
    String u = i.getStringExtra("url");
    if (u != null && u.startsWith("http")) { prefs.edit().putString("url", u).apply(); return true; }
    return false;
  }

  void load() {
    showingFallback = false;
    web.loadUrl(prefs.getString("url", DEFAULT_URL));
  }

  /** Box asks (via am start --es open URL / --ez close true) to show or hide a web service over the TV page. */
  boolean handleService(Intent i) {
    if (i == null) return false;
    String open = i.getStringExtra("open");
    if (open != null && open.startsWith("http")) { openService(open); return true; }
    if (i.getBooleanExtra("close", false)) { closeService(); return true; }
    return false;
  }

  void openService(String url) {
    if (svc == null) {
      svc = new WebView(this);
      svc.setBackgroundColor(Color.BLACK);
      WebSettings s = svc.getSettings();
      s.setJavaScriptEnabled(true);
      s.setDomStorageEnabled(true);
      s.setDatabaseEnabled(true);
      s.setMediaPlaybackRequiresUserGesture(false);
      s.setUseWideViewPort(true);
      s.setLoadWithOverviewMode(true);
      s.setSupportMultipleWindows(false);
      s.setJavaScriptCanOpenWindowsAutomatically(true);
      s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
      s.setUserAgentString(DESKTOP_UA);
      CookieManager.getInstance().setAcceptThirdPartyCookies(svc, true);
      svc.setWebChromeClient(new WebChromeClient() {
        // Sites like Apple Music ask "Leave this page?" when we close them; always leave, no dialog on the TV.
        @Override public boolean onJsBeforeUnload(WebView v, String url, String msg, android.webkit.JsResult r) { r.confirm(); return true; }
        @Override public void onPermissionRequest(PermissionRequest r) {
          // Lets DRM music/video (Widevine) play; nothing else is granted.
          java.util.ArrayList<String> ok = new java.util.ArrayList<>();
          for (String res : r.getResources()) if (PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID.equals(res)) ok.add(res);
          if (ok.isEmpty()) r.deny(); else r.grant(ok.toArray(new String[0]));
        }
      });
      svc.setWebViewClient(new WebViewClient() {
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
          String sc = req.getUrl().getScheme();
          return !("http".equals(sc) || "https".equals(sc));   // ignore app links (intent:, market:) instead of leaving
        }
      });
      root.addView(svc, new FrameLayout.LayoutParams(-1, -1));
    }
    svc.setVisibility(View.VISIBLE);
    svc.onResume();
    svc.loadUrl(url);
    svc.requestFocus();
  }

  void closeService() {
    if (svc == null) return;
    svc.evaluateJavascript("window.onbeforeunload=null", null);
    svc.loadUrl("about:blank");
    svc.setVisibility(View.GONE);
    web.requestFocus();
  }

  boolean serviceShowing() { return svc != null && svc.getVisibility() == View.VISIBLE; }

  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    if (handleService(i)) return;
    if (serviceShowing() && !i.getBooleanExtra("keep", false)) closeService();   // Home pressed: back to the TV page
    if (takeUrl(i) || showingFallback || i.getBooleanExtra("reload", false)) load();
    else web.evaluateJavascript("window.onnHome && window.onnHome()", null);   // Home pressed while already home
  }

  @Override protected void onResume() {
    super.onResume();
    web.onResume();
    web.evaluateJavascript("window.onnResume && window.onnResume()", null);
  }

  @Override protected void onPause() { super.onPause(); web.evaluateJavascript("window.onnPause && window.onnPause()", null); }

  /** If the Chromebox is down: plain list of the apps on the onn, plus retry. Never leaves the TV stuck. */
  void showFallback() {
    showingFallback = true;
    StringBuilder h = new StringBuilder();
    h.append("<html><head><meta name=viewport content='width=1920'><style>")
     .append("body{margin:0;background:#f4f1ea;font-family:sans-serif;color:#222;padding:70px 90px}")
     .append("h1{font-weight:500;font-size:44px;margin:0 0 8px}p{font-size:24px;color:#666;margin:0 0 40px}")
     .append(".g{display:flex;flex-wrap:wrap;gap:24px}button{font-size:26px;padding:26px 34px;border:0;border-radius:22px;background:#fff;box-shadow:0 6px 20px #0002;min-width:260px}")
     .append("button:focus{outline:5px solid #3a7bd5;transform:scale(1.06)}</style></head><body>")
     .append("<h1>Can't reach the Chromebox</h1><p>Your apps still work. Retrying automatically.</p><div class=g>")
     .append("<button autofocus onclick=\"OnnTV.reload()\">Try again</button>");
    PackageManager pm = getPackageManager();
    Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    List<ResolveInfo> apps = pm.queryIntentActivities(q, 0);
    for (ResolveInfo r : apps) {
      String pkg = r.activityInfo.packageName;
      if (pkg.equals(getPackageName())) continue;
      String label = String.valueOf(r.loadLabel(pm)).replace("<", "").replace("'", "");
      h.append("<button onclick=\"OnnTV.launch('").append(pkg).append("')\">").append(label).append("</button>");
    }
    h.append("</div></body></html>");
    web.loadDataWithBaseURL("about:fallback", h.toString(), "text/html", "utf-8", null);
    retries++;
    ui.postDelayed(() -> { if (showingFallback) load(); }, Math.min(60000, 5000L * retries));
  }

  @Override public void onBackPressed() {
    if (serviceShowing()) {
      if (svc.canGoBack()) svc.goBack();
      else { closeService(); web.evaluateJavascript("window.onnHome && window.onnHome()", null); }
      return;
    }
    // The TV page decides what Back means; it never leaves the home screen.
    web.evaluateJavascript("(function(){try{if(window.onnBack)return window.onnBack();"
      + "window.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape'}));}catch(e){}})()", null);
  }

  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
      if (e.getAction() == KeyEvent.ACTION_UP) onBackPressed();
      return true;
    }
    return super.dispatchKeyEvent(e);
  }

  class Bridge {
    @JavascriptInterface public boolean launch(String pkg) {
      Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
      if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
      if (i == null) return false;
      final Intent go = i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      ui.post(() -> { try { startActivity(go); } catch (Exception ex) {} });
      return true;
    }
    @JavascriptInterface public boolean open(String uri, String pkg) {
      final Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      if (pkg != null && !pkg.isEmpty()) i.setPackage(pkg);
      ui.post(() -> { try { startActivity(i); } catch (Exception ex) { if (pkg != null) launch(pkg); } });
      return true;
    }
    @JavascriptInterface public boolean has(String pkg) {
      try { getPackageManager().getPackageInfo(pkg, 0); return true; } catch (Exception e) { return false; }
    }
    @JavascriptInterface public void reload() { ui.post(MainActivity.this::load); }
    @JavascriptInterface public String version() { return "4"; }
    @JavascriptInterface public void openService(String url) { ui.post(() -> MainActivity.this.openService(url)); }
    @JavascriptInterface public void closeService() { ui.post(MainActivity.this::closeService); }
  }
}
