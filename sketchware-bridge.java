// حطه في onCreate (add source directly) قبل سطر webview1.loadUrl
final android.app.Activity act = this;
final java.util.ArrayList<android.webkit.WebView> keep = new java.util.ArrayList<android.webkit.WebView>();
webview1.addJavascriptInterface(new Object() {

    private boolean allowed() {
        if (android.os.Build.VERSION.SDK_INT >= 29 || android.os.Build.VERSION.SDK_INT < 23) return true;
        String p = "android.permission.WRITE_EXTERNAL_STORAGE";
        if (act.checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED) return true;
        act.requestPermissions(new String[]{p}, 7);
        return false;
    }

    private android.net.Uri put(android.net.Uri where, String folder, String name, String mime, byte[] data) throws Exception {
        android.content.ContentValues v = new android.content.ContentValues();
        v.put("_display_name", name);
        v.put("mime_type", mime);
        if (android.os.Build.VERSION.SDK_INT >= 29) v.put("relative_path", folder);
        android.net.Uri u = act.getContentResolver().insert(where, v);
        java.io.OutputStream o = act.getContentResolver().openOutputStream(u);
        o.write(data);
        o.close();
        return u;
    }

    private void open(android.content.Intent i) {
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        act.startActivity(i);
    }

    @android.webkit.JavascriptInterface
    public boolean printImage(final String b64, final String name) {
        act.runOnUiThread(new Runnable() {
            public void run() {
                android.webkit.WebView w = new android.webkit.WebView(act);
                keep.clear();
                keep.add(w);
                w.setWebViewClient(new android.webkit.WebViewClient() {
                    public void onPageFinished(android.webkit.WebView v, String url) {
                        android.print.PrintManager pm = (android.print.PrintManager) act.getSystemService(android.content.Context.PRINT_SERVICE);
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
            if (!allowed()) return false;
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
            if (!allowed()) return false;
            byte[] data = text.getBytes("UTF-8");
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                android.net.Uri d = android.net.Uri.parse("content://media/external/downloads");
                try { act.getContentResolver().delete(d, "_display_name=?", new String[]{name}); } catch (Exception e) { }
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
}, "Android");
