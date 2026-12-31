package com.my.reem; // لازم يبقى نفس اسم الباكدج بتاع مشروع الدكتورة

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;

public class ReemBridge {
    private static final int REQ_FILE = 7001;
    private static Activity activity;
    private static ValueCallback<Uri[]> callback;
    private static Uri cameraUri;

    public static void setup(Activity a, WebView web) {
        activity = a;
        // لازم setup يتنادى قبل loadUrl
        web.addJavascriptInterface(new Js(), "Android");
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (callback != null) callback.onReceiveValue(null);
                callback = cb;
                cameraUri = null;
                try {
                    Intent i;
                    if (params.isCaptureEnabled()) {
                        if (!allowed()) return cancel();
                        ContentValues values = new ContentValues();
                        values.put("_display_name", "reem_" + System.currentTimeMillis() + ".jpg");
                        values.put("mime_type", "image/jpeg");
                        cameraUri = activity.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                        i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                        i.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    } else {
                        i = new Intent(Intent.ACTION_GET_CONTENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        // صفحة استعادة النسخة محتاجة ملف مش صورة
                        String type = "image/*";
                        for (String a2 : params.getAcceptTypes()) {
                            if (a2 != null && a2.contains("json")) type = "*/*";
                        }
                        i.setType(type);
                    }
                    activity.startActivityForResult(i, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    return cancel();
                }
            }
        });
    }

    public static void onResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_FILE || callback == null) return;
        Uri result = null;
        if (resultCode == Activity.RESULT_OK) {
            result = cameraUri != null ? cameraUri : (data != null ? data.getData() : null);
        } else if (cameraUri != null) {
            activity.getContentResolver().delete(cameraUri, null, null);
        }
        callback.onReceiveValue(result == null ? null : new Uri[]{result});
        callback = null;
        cameraUri = null;
    }

    private static boolean cancel() {
        if (callback != null) callback.onReceiveValue(null);
        callback = null;
        return true;
    }

    // الإذن بيتطلب أول مرة تفتح الكاميرا: التخزين لأندرويد 9 وأقدم،
    // وإذن الكاميرا بس لو المشروع معلن عنه
    private static boolean allowed() {
        if (Build.VERSION.SDK_INT < 23) return true;
        if (Build.VERSION.SDK_INT < 29 && activity.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7002);
            return false;
        }
        if (declaresCamera() && activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.CAMERA}, 7003);
            return false;
        }
        return true;
    }

    private static boolean declaresCamera() {
        try {
            String[] all = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
            if (all != null) {
                for (String p : all) {
                    if (Manifest.permission.CAMERA.equals(p)) return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    // الدوال اللي التطبيق بينادي عليها: window.Android
    public static class Js {
        private final java.util.ArrayList<WebView> keep = new java.util.ArrayList<WebView>();

        private boolean storageAllowed() {
            if (android.os.Build.VERSION.SDK_INT >= 29 || android.os.Build.VERSION.SDK_INT < 23) return true;
            String p = "android.permission.WRITE_EXTERNAL_STORAGE";
            if (activity.checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED) return true;
            activity.requestPermissions(new String[]{p}, 7);
            return false;
        }

        private android.net.Uri put(android.net.Uri where, String folder, String name, String mime, byte[] data) throws Exception {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put("_display_name", name);
            v.put("mime_type", mime);
            if (android.os.Build.VERSION.SDK_INT >= 29) v.put("relative_path", folder);
            android.net.Uri u = activity.getContentResolver().insert(where, v);
            java.io.OutputStream o = activity.getContentResolver().openOutputStream(u);
            o.write(data);
            o.close();
            return u;
        }

        private void open(android.content.Intent i) {
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        }

        @android.webkit.JavascriptInterface
        public boolean printImage(final String b64, final String name) {
            activity.runOnUiThread(new Runnable() {
                public void run() {
                    android.webkit.WebView w = new android.webkit.WebView(activity);
                    keep.clear();
                    keep.add(w);
                    w.setWebViewClient(new android.webkit.WebViewClient() {
                        public void onPageFinished(android.webkit.WebView v, String url) {
                            android.print.PrintManager pm = (android.print.PrintManager) activity.getSystemService(android.content.Context.PRINT_SERVICE);
                            pm.print(name, v.createPrintDocumentAdapter(name), new android.print.PrintAttributes.Builder()
                                .setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A5).build());
                        }
                    });
                    String html = "<html><head><style>@page{margin:0}body{margin:0}img{display:block;width:100%;max-height:100vh;object-fit:contain}</style></head><body><img src='data:image/jpeg;base64," + b64 + "'></body></html>";
                    w.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                }
            });
            return true;
        }

        @android.webkit.JavascriptInterface
        public boolean shareImage(String b64, String phone, String name) {
            try {
                if (!storageAllowed()) return false;
                android.net.Uri u = put(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/ReemClinic",
                    name, "image/jpeg", android.util.Base64.decode(b64, 0));
                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
                i.setType("image/jpeg");
                i.putExtra(android.content.Intent.EXTRA_STREAM, u);
                i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (phone.length() > 0) {
                    String[] apps = {"com.whatsapp", "com.whatsapp.w4b"};
                    for (int n = 0; n < apps.length; n++) {
                        try {
                            i.setPackage(apps[n]);
                            i.putExtra("jid", phone + "@s.whatsapp.net");
                            open(i);
                            return true;
                        } catch (android.content.ActivityNotFoundException e) { }
                    }
                    i.setPackage(null);
                    i.removeExtra("jid");
                }
                open(android.content.Intent.createChooser(i, "إرسال الروشتة"));
                return true;
            } catch (Exception e) { return false; }
        }

        @android.webkit.JavascriptInterface
        public boolean saveBackup(String name, String text) {
            try {
                if (!storageAllowed()) return false;
                byte[] data = text.getBytes("UTF-8");
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    android.net.Uri d = android.net.Uri.parse("content://media/external/downloads");
                    try { activity.getContentResolver().delete(d, "_display_name=?", new String[]{name}); } catch (Exception e) { }
                    put(d, "Download/ReemClinic", name, "application/json", data);
                } else {
                    java.io.File dir = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "ReemClinic");
                    dir.mkdirs();
                    java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(dir, name));
                    o.write(data);
                    o.close();
                }
                return true;
            } catch (Exception e) { return false; }
        }

        @android.webkit.JavascriptInterface
        public boolean canPickFiles() {
            return true;
        }

        @android.webkit.JavascriptInterface
        public boolean dial(String n) {
            try {
                open(new android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + n)));
                return true;
            } catch (Exception e) { return false; }
        }

        @android.webkit.JavascriptInterface
        public boolean whatsapp(String phone) {
            try {
                open(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/" + phone)));
                return true;
            } catch (Exception e) { return false; }
        }
    }
}
