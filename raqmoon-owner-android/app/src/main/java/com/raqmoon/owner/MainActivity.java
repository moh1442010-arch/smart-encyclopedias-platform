package com.raqmoon.owner;

import android.app.Activity;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.view.View;
import android.widget.*;
import android.graphics.Typeface;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.util.Base64;

public final class MainActivity extends Activity {
    private static final String PREFS = "owner_secure", KEY_ALIAS = "raqmoon_owner_api_token_v1";
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private EditText server, token, appId, appName, packageId;
    private Spinner platform;
    private LinearLayout results;
    private TextView status;
    private android.content.SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildUi();
        server.setText(prefs.getString("server", "https://raqmoon-core.workers.dev"));
        token.setText(readToken());
    }
    private TextView label(String value) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(15); v.setPadding(0, 10, 0, 5); return v;
    }
    private EditText field(String hint) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setHint(hint); e.setTextSize(15); return e;
    }
    private Button action(String text, Runnable run) {
        Button b = new Button(this); b.setText(text); b.setOnClickListener(v -> run.run()); return b;
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(22, 20, 22, 24);
        scroll.addView(root); setContentView(scroll);
        TextView title = label("رَقمون | RAQMOON CORE"); title.setTextSize(24); title.setTypeface(null, Typeface.BOLD); root.addView(title);
        root.addView(label("لوحة المالك الخاصة — لا توزع هذا التطبيق على العملاء."));
        root.addView(label("عنوان النواة HTTPS")); server = field("https://your-core.workers.dev"); root.addView(server);
        root.addView(label("مفتاح المالك")); token = field("Owner API token"); token.setInputType(129); root.addView(token);
        root.addView(action("حفظ الاتصال بأمان", this::saveConnection));
        root.addView(action("عرض تطبيقاتي", this::loadApps));
        root.addView(label("تسجيل تطبيق جديد"));
        appId = field("معرّف التطبيق مثل bakery-android"); root.addView(appId);
        appName = field("اسم التطبيق"); root.addView(appName);
        platform = new Spinner(this);
        platform.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"android","windows","web","multi"}));
        root.addView(platform);
        packageId = field("Android package ID (للأندرويد فقط)"); root.addView(packageId);
        root.addView(action("إضافة التطبيق", this::createApp));
        status = label("غير متصل"); root.addView(status);
        results = new LinearLayout(this); results.setOrientation(LinearLayout.VERTICAL); root.addView(results);
    }
    private void setStatus(String value) { runOnUiThread(() -> status.setText(value)); }
    private void saveConnection() {
        String base = server.getText().toString().trim(), secret = token.getText().toString().trim();
        if (!base.startsWith("https://") || secret.length() < 40) { setStatus("أدخل عنوان HTTPS ومفتاحاً بطول 40 حرفاً على الأقل."); return; }
        try {
            writeToken(secret);
            prefs.edit().putString("server", base.replaceAll("/+$", "")).apply();
            token.setText(""); setStatus("حُفظ الاتصال. المفتاح مشفر باستخدام Android Keystore.");
        } catch (Exception e) { setStatus("تعذر حفظ المفتاح بأمان: " + e.getClass().getSimpleName()); }
    }
    private SecretKey encryptionKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) return ((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS, null)).getSecretKey();
        KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());
        return gen.generateKey();
    }
    private void writeToken(String value) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, encryptionKey());
        byte[] encrypted = c.doFinal(value.getBytes(StandardCharsets.UTF_8));
        prefs.edit().putString("token_iv", Base64.encodeToString(c.getIV(), Base64.NO_WRAP))
            .putString("token_data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply();
    }
    private String readToken() {
        try {
            String iv = prefs.getString("token_iv", null), data = prefs.getString("token_data", null);
            if (iv == null || data == null) return "";
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, encryptionKey(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new String(c.doFinal(Base64.decode(data, Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }
    private JSONObject request(String path, String method, JSONObject body) throws Exception {
        String base = prefs.getString("server", server.getText().toString().trim().replaceAll("/+$", ""));
        if (base == null || !base.startsWith("https://")) throw new IOException("HTTPS endpoint required");
        HttpURLConnection c = (HttpURLConnection)new URL(base + path).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(12000); c.setReadTimeout(15000);
        c.setRequestProperty("Authorization", "Bearer " + readToken()); c.setRequestProperty("Accept", "application/json");
        if (body != null) {
            c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        }
        int code = c.getResponseCode(); InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        StringBuilder text = new StringBuilder();
        if (in != null) try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) { String line; while ((line=r.readLine())!=null) text.append(line); }
        c.disconnect();
        JSONObject response = text.length()==0 ? new JSONObject() : new JSONObject(text.toString());
        if (code < 200 || code >= 300) throw new IOException(response.optString("error", "HTTP " + code));
        return response;
    }
    private void loadApps() {
        io.execute(() -> { try {
            JSONObject data = request("/v1/owner/apps", "GET", null); JSONArray apps = data.optJSONArray("apps");
            runOnUiThread(() -> {
                results.removeAllViews();
                if (apps == null || apps.length()==0) { results.addView(label("لا توجد تطبيقات مسجلة بعد.")); return; }
                for (int i=0;i<apps.length();i++) { JSONObject a=apps.optJSONObject(i); if(a!=null) results.addView(label(a.optString("display_name")+" — "+a.optString("app_id")+" — "+a.optString("platform"))); }
                setStatus("تم تحميل سجل التطبيقات.");
            });
        } catch(Exception e) { setStatus("فشل الاتصال: "+e.getMessage()); } });
    }
    private void createApp() {
        io.execute(() -> { try {
            JSONObject body = new JSONObject(); body.put("appId", appId.getText().toString().trim());
            body.put("displayName", appName.getText().toString().trim()); String p=String.valueOf(platform.getSelectedItem());
            body.put("platform", p); body.put("packageId", packageId.getText().toString().trim());
            JSONObject result=request("/v1/owner/apps","POST",body);
            setStatus("تم تسجيل التطبيق: "+result.optString("appId")); loadApps();
        } catch(Exception e) { setStatus("تعذر تسجيل التطبيق: "+e.getMessage()); } });
    }
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }
}
