package __PKG__;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.Window;
import android.webkit.*;
import java.util.ArrayList;
import java.io.InputStream;
import java.io.ByteArrayInputStream;
import java.util.HashMap;

public class MainActivity extends Activity {
    static final String START = "__URL__";
    static final String SITE = "https://massimoganz-commits.github.io/massi-ai/";
    WebView web;
    ValueCallback<Uri[]> fileCb;
    PermissionRequest pendingPerm;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(Color.BLACK);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setGeolocationEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return local(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith(SITE) || u.contains("script.google.com") || u.contains("accounts.google.com")) return false;
                if (u.startsWith("http")) { open(u); return true; }
                open(u); return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest req) {
                ArrayList<String> need = new ArrayList<>();
                for (String r : req.getResources()) {
                    if (r.equals(PermissionRequest.RESOURCE_AUDIO_CAPTURE) && !has(Manifest.permission.RECORD_AUDIO)) need.add(Manifest.permission.RECORD_AUDIO);
                    if (r.equals(PermissionRequest.RESOURCE_VIDEO_CAPTURE) && !has(Manifest.permission.CAMERA)) need.add(Manifest.permission.CAMERA);
                }
                if (need.isEmpty()) { req.grant(req.getResources()); return; }
                pendingPerm = req;
                requestPermissions(need.toArray(new String[0]), 2);
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (!has(Manifest.permission.ACCESS_FINE_LOCATION))
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 3);
                cb.invoke(origin, true, true);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                Intent i = p.createIntent();
                if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try { startActivityForResult(Intent.createChooser(i, null), 1); }
                catch (Exception e) { fileCb = null; return false; }
                return true;
            }
        });

        web.setDownloadListener(new DownloadListener() { public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
            if (url.startsWith("http")) {
                try {
                    DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
                    r.setMimeType(mime);
                    r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, cd, mime));
                    ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
                } catch (Exception e) { open(url); }
            }
        }});

        if (b != null) web.restoreState(b); else web.loadUrl(START);
    }

    // Il codice dell'app e' dentro l'APK (cartella assets): lo serviamo da li'.
    WebResourceResponse local(Uri u) {
        String url = u.getScheme() + "://" + u.getHost() + u.getPath();
        if (!url.startsWith(SITE)) return null;
        String path = url.substring(SITE.length());
        if (path.isEmpty() || path.endsWith("/")) path += "index.html";
        if (path.endsWith("sw.js")) {
            WebResourceResponse no = new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
            no.setStatusCodeAndReasonPhrase(404, "Not Found");
            return no;
        }
        try {
            InputStream in = getAssets().open("www/" + path);
            HashMap<String, String> h = new HashMap<>();
            h.put("Access-Control-Allow-Origin", "*");
            h.put("Cache-Control", "no-cache");
            return new WebResourceResponse(mime(path), null, 200, "OK", h, in);
        } catch (Exception e) { return null; }
    }

    static String mime(String p) {
        String e = p.substring(p.lastIndexOf('.') + 1).toLowerCase();
        switch (e) {
            case "html": return "text/html";
            case "js": case "mjs": return "text/javascript";
            case "css": return "text/css";
            case "json": return "application/json";
            case "webmanifest": return "application/manifest+json";
            case "svg": return "image/svg+xml";
            case "wasm": return "application/wasm";
            case "png": return "image/png";
            case "jpg": case "jpeg": return "image/jpeg";
            case "webp": return "image/webp";
            case "mp3": return "audio/mpeg";
            case "wav": return "audio/wav";
            case "mp4": return "video/mp4";
            case "woff2": return "font/woff2";
            case "onnx": case "bin": case "tflite": return "application/octet-stream";
        }
        String m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(e);
        return m != null ? m : "application/octet-stream";
    }

    boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    void open(String u) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 2 && pendingPerm != null) {
            PermissionRequest req = pendingPerm; pendingPerm = null;
            ArrayList<String> ok = new ArrayList<>();
            for (String r : req.getResources()) {
                if (r.equals(PermissionRequest.RESOURCE_AUDIO_CAPTURE) && has(Manifest.permission.RECORD_AUDIO)) ok.add(r);
                else if (r.equals(PermissionRequest.RESOURCE_VIDEO_CAPTURE) && has(Manifest.permission.CAMERA)) ok.add(r);
                else if (!r.equals(PermissionRequest.RESOURCE_AUDIO_CAPTURE) && !r.equals(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) ok.add(r);
            }
            if (ok.isEmpty()) req.deny(); else req.grant(ok.toArray(new String[0]));
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == 1 && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            fileCb = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }

    @Override
    public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    @Override
    protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }
}
