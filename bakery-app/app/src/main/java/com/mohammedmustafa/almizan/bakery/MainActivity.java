package com.mohammedmustafa.almizan.bakery;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.print.PrintManager;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.graphics.pdf.PdfDocument;
import android.graphics.Paint;
import java.io.FileOutputStream;
import java.io.IOException;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import net.zetetic.database.sqlcipher.SQLiteOpenHelper;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.WebView;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Calendar;
import java.util.ArrayList;
import java.security.SecureRandom;
import java.security.MessageDigest;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import android.util.Base64;

public class MainActivity extends LocalizedActivity {
    // API-23-compatible checked arithmetic; avoid Math.*Exact methods introduced in API 24.
    private static long exactAdd(long a,long b){
        if((b>0&&a>Long.MAX_VALUE-b)||(b<0&&a<Long.MIN_VALUE-b))throw new ArithmeticException("long overflow");
        return a+b;
    }
    private static long exactSubtract(long a,long b){
        if((b<0&&a>Long.MAX_VALUE+b)||(b>0&&a<Long.MIN_VALUE+b))throw new ArithmeticException("long overflow");
        return a-b;
    }
    private static long exactMultiply(long a,long b){
        if(a==0||b==0)return 0;
        if((a==Long.MIN_VALUE&&b==-1)||(b==Long.MIN_VALUE&&a==-1))throw new ArithmeticException("long overflow");
        long result=a*b;
        if(result/b!=a)throw new ArithmeticException("long overflow");
        return result;
    }
    private static final int NAVY = Color.rgb(11,31,58), GOLD = Color.rgb(212,175,55), BG = Color.rgb(246,248,251);
    private static final String SUPPORT = "249121851285", BANKAK = "1882224";
    // Public verification key only. The matching private key remains server-side in the Cloudflare Worker secret.
    private static final String LICENSE_PUBLIC_KEY_B64 = "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAnWLF2Y4nmN7MWU1q9tzTVJCCacOf7iaGiRYrA21Ej7Xp7vV2/BgMu7N3OmcB0UJyIn1A22z34fKf3YEEDTjBz4pHHEtXeB+bjH+jn7VOcwQS9mZhTUR1+/2gYJxIKUEz9233Ab1eupGcCzuziQck362qiRBdjlHEViW0koE87TmPKRkkqzKtkOm0MzIfYr7tM/DmqncZ9RKUnctvoJd05kDxg0PXdNZ539Ip7tT6y11nmakYg5lJv9XOqNWnQbPRUDjOO9jWIPFnUvaPVofYrBOENPTu8S7414Twb7/0zmhFgNuizHbZQEOYD3ZNK0GfNDYH8Tk1ZEe9H7WHE3+B0UYkCBEfJCdXkHxRIJLb1KSyxpLw7iiGxAJdCQ95SNkcYfl6KTsZFPtt4pssXRH9XvJsvQEmP7OmqtPSJy0ZFSL/KgS5T3EIeuG2DyJom5WJ8lya4zy3noU9hL8gSjpzOdzR87KqiOYSy890nwtvHIi73qxvNpPGxPghG3JIEEBFAgMBAAE=";
    // Retain the previous public key so any previously issued licenses remain valid.
    private static final String LEGACY_LICENSE_PUBLIC_KEY_B64 = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAvsK66CYxt4X7R9GcVaJ0FjrheMAkFpzbirdz7/X/lj8UAuqUabNOPN3R5dGuZro90i+raIyngTz+VxRxLcNPRQru4VzWIDLsoBEwi/CrsOaMJFgVLom7jYXFjQ5P25TO5hRxzPN8ZOOG1MTo8j6ipgPOKY5be6Gmsj8R03SbulYnVO8STWC4bSkqwvV9YlEIpZwnyAJVbWHbE4JSKiCC/TMOcfrBgGG0W7qCJeEjnUKPfHAtH85ayZjBQwMIQx+z1CoTFWrqKXywSWN65G7yZbHwsnREovRprxjyVHqmTtLd45VyNQU2zXBKchzkwnpiG1zeD8kfdDeACeaAmxbsiwIDAQAB";
    private static final int REQUEST_EXPORT_BACKUP = 4250, REQUEST_IMPORT_BACKUP = 4251, REQUEST_PAYMENT_RECEIPT = 4252, REQUEST_COMPANY_LOGO = 4253;
    private static final String BAKERY_PROFILE_BACKUP_TYPE = "almizan_bakery_profile_backup";
    private String pendingActivationMessage = "";
    private String pendingBackupExportSystem = "bakery";
    private Store store;
    private boolean pinAuthenticated = false;
    private String pendingLoginUsername = "owner";
    private boolean paywallLocked = false;
    private final android.os.Handler entitlementHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable entitlementWatchdog = new Runnable() {
        @Override public void run() {
            if (pinAuthenticated && !LicenseAccessGate.isAccessAllowed(MainActivity.this)) {
                pinAuthenticated = false;
                paywallLocked = true;
                showPaywall();
            }
            entitlementHandler.postDelayed(this, 30000L);
        }
    };
    private LinearLayout root, content;
    private String day;
    private String activeScreenTitle = "";
    private TextView dateLabel, statusLabel, flourMetric, workMetric, productionMetric, marginMetric;

    private static class Field {
        final String key, label, hint; final boolean numeric;
        Field(String k, String l, String h, boolean n) { key=k; label=l; hint=h; numeric=n; }
    }
    private static Field f(String k, String l) { return new Field(k,l,"",true); }
    private static Field t(String k, String l, String hint) { return new Field(k,l,hint,false); }

    @Override protected void onResume() {
        super.onResume();
        entitlementHandler.removeCallbacks(entitlementWatchdog);
        entitlementHandler.post(entitlementWatchdog);
    }

    @Override protected void onPause() {
        entitlementHandler.removeCallbacks(entitlementWatchdog);
        super.onPause();
    }

    // Re-check entitlement at the start of every user interaction, not only on a timer.
    @Override public void onUserInteraction() {
        super.onUserInteraction();
        if (pinAuthenticated && !LicenseAccessGate.isAccessAllowed(this)) {
            pinAuthenticated = false;
            paywallLocked = true;
            showPaywall();
        }
    }

    @Override public void onBackPressed() {
        if (pinAuthenticated && activeScreenTitle != null
                && !activeScreenTitle.startsWith("🥖 رقمون حسابات المخابز")
                && LicenseAccessGate.isAccessAllowed(this)) {
            buildHome();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onDestroy() {
        entitlementHandler.removeCallbacks(entitlementWatchdog);
        if (store != null) { store.close(); store = null; }
        super.onDestroy();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        EnterpriseSession.end();
        day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        // Check entitlement before opening the operational database.
        if (!LicenseAccessGate.isAccessAllowed(this)) {
            paywallLocked = true;
            showPaywall();
            return;
        }
        try {
            store = new Store();
            showPinGate();
        } catch (RuntimeException ex) {
            android.util.Log.e("AlMizanBakery", "Activity startup failed", ex);
            showStartupFailure(ex);
        }
    }

    private void showPinGate() {
        android.content.SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        if (prefs.getString("pin_hash", null) == null || prefs.getString("pin_salt", null) == null) {
            showPinSetup();
        } else {
            try { EnterpriseUserService.ensureOwner(this,store.getWritableDatabase()); showPinLogin(); }
            catch(RuntimeException ex) { showStartupFailure(ex); }
        }
    }

    private void continueAfterPinAccepted(String username) {
        pendingLoginUsername = (username==null||username.trim().isEmpty())?"owner":username.trim();
        pinAuthenticated = true;
        try {
            if (!LicenseAccessGate.isAccessAllowed(this)) {
                if (store != null) { store.close(); store = null; }
                paywallLocked = true;
                showPaywall();
                return;
            }
            EnterpriseSchema.ensure(store.getWritableDatabase());
            EnterpriseUserService.ensureOwner(this,store.getWritableDatabase());
            EnterpriseSession.start(username,"MAIN");
            buildHome();
        } catch (RuntimeException ex) {
            android.util.Log.e("AlMizanBakery", "Failed to open home after login", ex);
            showStartupFailure(ex);
        }
    }

    private void showStartupFailure(RuntimeException ex) {
        final String report = "تعذر فتح الصفحة الرئيسية بعد تسجيل الدخول.\n" +
            ex.getClass().getName() + ": " + String.valueOf(ex.getMessage()) +
            "\n\n" + android.util.Log.getStackTraceString(ex);
        base("⚠️ تعذر فتح التطبيق");
        content.addView(text("تم تسجيل الخطأ بدل إغلاق التطبيق فجأة. لم تُحذف بيانات الدفاتر. أرسل التقرير للدعم لتحديد السبب بدقة.", 16));
        Button send = button("إرسال تقرير الخطأ عبر واتساب");
        send.setOnClickListener(v -> openWhatsApp("تقرير تعطل رقمون حسابات المخابز " + BuildConfig.VERSION_NAME + "\n" + report));
        content.addView(send);
        Button retry = button("إعادة محاولة فتح الصفحة الرئيسية");
        retry.setOnClickListener(v -> continueAfterPinAccepted(pendingLoginUsername));
        content.addView(retry);
    }

    private void showPinSetup() {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(24, 12, 24, 4);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView instructions = text("ابدأ إعداد منشأتك. أدخل اسم المخبز أو المصنع كما سيظهر في الشاشات والفواتير والتقارير، ثم اختر عملة الدفاتر الأساسية وأنشئ كلمة المرور.", 15);
        box.addView(instructions);
        EditText businessName=new EditText(this);businessName.setSingleLine(true);businessName.setHint("اسم المخبز أو المصنع");businessName.setTextSize(17);box.addView(businessName);
        box.addView(text("عملة المشروع الأساسية",15));
        ArrayList<String> currencyCodes=new ArrayList<>(),currencyLabels=new ArrayList<>();
        Cursor currencyCursor=store.getReadableDatabase().rawQuery("SELECT code,name_ar FROM currencies WHERE active=1 ORDER BY CASE code WHEN 'SDG' THEN 0 ELSE 1 END,name_ar",null);
        try {while(currencyCursor.moveToNext()){currencyCodes.add(currencyCursor.getString(0));currencyLabels.add(currencyCursor.getString(1)+" ("+currencyCursor.getString(0)+")");}} finally {currencyCursor.close();}
        Spinner projectCurrency=new Spinner(this);
        ArrayAdapter<String> currencyAdapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,currencyLabels);
        currencyAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);projectCurrency.setAdapter(currencyAdapter);
        int sdgIndex=currencyCodes.indexOf("SDG");if(sdgIndex>=0)projectCurrency.setSelection(sdgIndex);
        box.addView(projectCurrency);
        EditText pin = new EditText(this);
        pin.setHint("كلمة المرور الجديدة — 6 أرقام على الأقل");
        pin.setSingleLine(true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        box.addView(pin);
        EditText confirm = new EditText(this);
        confirm.setHint("تأكيد كلمة المرور");
        confirm.setSingleLine(true);
        confirm.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        box.addView(confirm);
        AlertDialog dialog = new LocalizedAlertDialogBuilder(this).setTitle("🏭 إعداد المنشأة وكلمة المرور")
            .setView(box).setCancelable(false)
            .setPositiveButton("حفظ كلمة المرور", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String p1 = normalizePin(pin.getText().toString());
            String p2 = normalizePin(confirm.getText().toString());
            String enteredBusinessName=businessName.getText().toString().trim();
            if(enteredBusinessName.length()<2){businessName.setError("أدخل اسم المخبز أو المصنع");return;}
            if (p1.length() < 6 || !p1.matches("[0-9]+")) {
                pin.setError("أدخل 6 أرقام على الأقل");
                return;
            }
            if (!p1.equals(p2)) {
                confirm.setError("كلمتا المرور غير متطابقتين");
                return;
            }
            try {
                byte[] salt = new byte[16];
                new SecureRandom().nextBytes(salt);
                byte[] hash = derivePinHash(p1, salt);
                if(currencyCodes.isEmpty())throw new IllegalStateException("قائمة العملات غير مهيأة");
                String selectedCurrency=currencyCodes.get(projectCurrency.getSelectedItemPosition());
                ContentValues projectSettings=new ContentValues();projectSettings.put("base_currency",selectedCurrency);
                projectSettings.put("business_name",enteredBusinessName);
                store.getWritableDatabase().update("company_settings",projectSettings,"id=1",null);
                getSharedPreferences("bakery_profile",MODE_PRIVATE).edit().putString("business_name",enteredBusinessName).apply();
                getPreferences(MODE_PRIVATE).edit()
                    .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
                    .apply();
                dialog.dismiss();
                toast("تم إنشاء كلمة المرور. احفظها في مكان آمن.");
                continueAfterPinAccepted("owner");
            } catch (Exception ex) {
                pin.setError("تعذر حفظ كلمة المرور. أعد المحاولة.");
            }
        }));
        dialog.show();
        dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private void showPinLogin() {
        EditText username=new EditText(this);
        username.setHint("اسم المستخدم — owner للمالك");
        username.setSingleLine(true);
        username.setText("owner");
        EditText pin = new EditText(this);
        pin.setHint("أدخل الرقم السري الخاص بحسابك");
        pin.setSingleLine(true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(24, 8, 24, 4);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(text("المنشأة: "+businessName(),17));
        box.addView(text("أدخل اسم المستخدم والرقم السري المخصص لك. لكل موظف حساب مستقل.", 15));
        box.addView(username);
        box.addView(pin);
        AlertDialog dialog = new LocalizedAlertDialogBuilder(this).setTitle("🔐 تسجيل دخول الموظفين")
            .setView(box).setCancelable(false)
            .setPositiveButton("دخول", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String user=username.getText().toString().trim();
            String entered = normalizePin(pin.getText().toString());
            if(user.isEmpty()){username.setError(UiText.translate(this,"أدخل اسم المستخدم"));return;}
            if (entered.length() < 6 || !entered.matches("[0-9]+")) {
                pin.setError(UiText.translate(this,"أدخل رقمًا سريًا من 6 أرقام على الأقل"));return;
            }
            try {
                if(!EnterpriseUserService.authenticate(store.getReadableDatabase(),user,entered)) {
                    pin.setText("");pin.setError(UiText.translate(this,"اسم المستخدم أو الرقم السري غير صحيح، أو الحساب معطل"));return;
                }
                ContentValues login=new ContentValues();login.put("last_login",System.currentTimeMillis());
                store.getWritableDatabase().update("users",login,"username=?",new String[]{user});
                dialog.dismiss();continueAfterPinAccepted(user);
            } catch(Exception ex) {pin.setError(UiText.translate(this,"تعذر التحقق. أعد المحاولة."));}
        }));
        dialog.show();
        dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private String normalizePin(String input) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c >= '٠' && c <= '٩') out.append((char)('0' + c - '٠'));
            else if (c >= '۰' && c <= '۹') out.append((char)('0' + c - '۰'));
            else out.append(c);
        }
        return out.toString();
    }

    private byte[] derivePinHash(String pin, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 120000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    // Legacy UUID is retained so licenses issued to existing installations remain valid after upgrade.
    private String legacyDeviceId() {
        return getPreferences(0).getString("license_device_id", null);
    }

    // Android ID is stable across normal app reinstalls for the same Android user/device/signing key.
    // Prefix it to keep its namespace distinct from legacy UUID identifiers.
    private String deviceId() {
        String androidId = android.provider.Settings.Secure.getString(
            getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
        if (androidId != null && androidId.matches("(?i)[0-9a-f]{16}")) {
            return "a" + androidId.toLowerCase(Locale.US);
        }

        // Fallback for devices where ANDROID_ID is unavailable or malformed.
        android.content.SharedPreferences prefs = getPreferences(0);
        String id = prefs.getString("license_device_id", null);
        if (id == null || id.trim().isEmpty()) {
            id = java.util.UUID.randomUUID().toString();
            prefs.edit().putString("license_device_id", id).apply();
        }
        return id;
    }

    private boolean hasActiveLicense() {
        String token = getPreferences(0).getString("license_token", null);
        return token != null && verifyLicenseToken(token);
    }

    private boolean verifyLicenseToken(String token) {
        return LicenseAccessGate.isTokenValid(this, token);
    }

    private void redeemShortActivationCode(String enteredCode, EditText codeField, Button activateButton, AlertDialog dialog) {
        String normalized = enteredCode == null ? "" : enteredCode.toUpperCase(Locale.US).replaceAll("[^A-Z0-9]", "");
        if (!normalized.matches("[A-HJ-NP-Z2-9]{12}")) {
            codeField.setError("أدخل الرمز المختصر بالشكل XXXX-XXXX-XXXX.");
            return;
        }
        activateButton.setEnabled(false);
        activateButton.setText("جارٍ التحقق…");
        new Thread(() -> {
            String failure = null;
            String signedToken = null;
            java.net.HttpURLConnection connection = null;
            try {
                java.net.URL url = new java.net.URL("https://al-mizan-bakery-licensing.mohammedmustafa.workers.dev/api/activate");
                connection = (java.net.HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(15000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                JSONObject request = new JSONObject();
                request.put("code", normalized);
                request.put("deviceId", deviceId());
                request.put("appVersion", BuildConfig.VERSION_NAME);
                byte[] body = request.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = connection.getOutputStream()) { out.write(body); }
                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder responseText = new StringBuilder();
                if (stream != null) {
                    try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line; while ((line = reader.readLine()) != null) responseText.append(line);
                    }
                }
                JSONObject response = new JSONObject(responseText.toString());
                if (status < 200 || status >= 300) {
                    String error = response.optString("error", "ACTIVATION_FAILED");
                    if ("ACTIVATION_DEVICE_MISMATCH".equals(error)) failure = "هذا الرمز صادر لجهاز آخر. تواصل مع الدعم لتصحيح ربط الجهاز.";
                    else if ("ACTIVATION_RATE_LIMITED".equals(error)) failure = "تجاوزت عدد المحاولات. انتظر 15 دقيقة ثم حاول مجددًا.";
                    else failure = "الرمز غير صحيح أو استُخدم من قبل. راجع الرمز أو تواصل مع الدعم.";
                } else {
                    signedToken = response.optString("activationToken", "");
                    if (signedToken.isEmpty() || !verifyLicenseToken(signedToken)) failure = "تم استلام الترخيص لكن تعذر التحقق من توقيعه أو بياناته. لم يتم تفعيل التطبيق.";
                    else {
                        boolean saved = getPreferences(0).edit().putString("license_token", signedToken).commit();
                        if (!saved || !LicenseAccessGate.isAccessAllowed(MainActivity.this)) {
                            getPreferences(0).edit().remove("license_token").commit();
                            failure = "تعذر حفظ الترخيص والتحقق منه على هذا الجهاز. بياناتك لم تُحذف.";
                        }
                    }
                }
            } catch (Exception ex) {
                android.util.Log.w("AlMizanBakery", "Short activation failed", ex);
                failure = "تعذر الاتصال بخدمة التفعيل. تحقق من الإنترنت وحاول مرة أخرى.";
            } finally { if (connection != null) connection.disconnect(); }
            final String resultError = failure;
            runOnUiThread(() -> {
                activateButton.setEnabled(true);
                activateButton.setText("تحقق وتفعيل");
                if (resultError != null) { codeField.setError(resultError); toast(resultError); return; }
                if (store == null) store = new Store();
                pinAuthenticated = false;
                paywallLocked = false;
                dialog.dismiss();
                toast("تم تفعيل اشتراكك بنجاح. سجّل الدخول للمتابعة.");
                showPinGate();
            });
        }, "raqmoon-license-activation").start();
    }

    private void showActivationDialog() {
        LinearLayout activationBox = new LinearLayout(this);
        activationBox.setOrientation(LinearLayout.VERTICAL);
        activationBox.setPadding(20, 8, 20, 8);

        TextView instructions = text(
            "أدخل رمز التفعيل المختصر الذي وصلك من الدعم. لا تحتاج إلى نسخ أي أكواد طويلة؛ سيتحقق التطبيق من الرمز والجهاز تلقائيًا.", 14);
        activationBox.addView(instructions);

        EditText code = new EditText(this);
        code.setHint("XXXX-XXXX-XXXX");
        code.setSingleLine(true);
        code.setTextDirection(View.TEXT_DIRECTION_LTR);
        code.setLetterSpacing(0.12f);
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        activationBox.addView(code);

        Button paste = button("لصق الرمز من الحافظة");
        paste.setOnClickListener(v -> {
            try {
                android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (clipboard == null || !clipboard.hasPrimaryClip() ||
                    clipboard.getPrimaryClip().getItemCount() == 0) {
                    toast("انسخ رمز التفعيل أولًا، ثم اضغط زر اللصق.");
                    return;
                }
                CharSequence copied = clipboard.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (copied == null || copied.toString().trim().isEmpty()) {
                    toast("الحافظة لا تحتوي على رمز نصي.");
                    return;
                }
                code.setText(copied.toString().trim());
                code.setSelection(code.length());
            } catch (Exception ex) {
                toast("تعذر اللصق من الحافظة. اضغط مطولًا داخل الحقل واختر لصق.");
            }
        });
        activationBox.addView(paste);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.addView(activationBox);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(24, 16, 24, 8);
        TextView title = text("🔑 تفعيل الاشتراك", 22);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        header.addView(title);

        Button activate = button("تحقق وتفعيل");
        activate.setAllCaps(false);
        LinearLayout.LayoutParams activateParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        activateParams.topMargin = 10;
        header.addView(activate, activateParams);

        AlertDialog dialog = new LocalizedAlertDialogBuilder(this)
            .setCustomTitle(header)
            .setView(scroll)
            .setNegativeButton("إلغاء", null)
            .create();

        activate.setOnClickListener(v -> {
            String token = code.getText().toString().trim();
            boolean opens = token.startsWith("(");
            boolean closes = token.endsWith(")");
            if (opens != closes) {
                code.setError("تأكد من وجود القوسين معًا حول الرمز أو احذفهما معًا.");
                return;
            }
            if (opens && closes && token.length() >= 2) {
                token = token.substring(1, token.length() - 1).trim();
            }
            token = token.replaceAll("\\s+", "");
            if (!token.contains(".")) {
                redeemShortActivationCode(token, code, activate, dialog);
                return;
            }
            if (!verifyLicenseToken(token)) {
                code.setError("الرمز غير صحيح أو لا يخص هذا الجهاز أو انتهت صلاحيته.");
                return;
            }
            if (!getPreferences(0).edit().putString("license_token", token).commit() ||
                !LicenseAccessGate.isAccessAllowed(MainActivity.this)) {
                getPreferences(0).edit().remove("license_token").commit();
                code.setError("تعذر التحقق من الترخيص. بياناتك محفوظة؛ تواصل مع الدعم.");
                return;
            }
            if (store == null) store = new Store();
            pinAuthenticated = false;
            paywallLocked = false;
            dialog.dismiss();
            toast("تم تفعيل الاشتراك بنجاح. سجّل الدخول للمتابعة.");
            showPinGate();
        });

        dialog.setOnShowListener(ignored -> {
            android.view.Window window = dialog.getWindow();
            if (window != null) {
                window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.94f);
                window.setLayout(width, android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            }
        });
        dialog.show();
    }

    private boolean trialExpired() {
        android.content.SharedPreferences prefs = getPreferences(0);
        long now = System.currentTimeMillis();
        long start = prefs.getLong("trial_start", 0L);
        long lastSeen = prefs.getLong("trial_last_seen", 0L);
        if (start <= 0L) {
            prefs.edit().putLong("trial_start", now).putLong("trial_last_seen", now).apply();
            return false;
        }
        // Prevent a backwards device-clock change from silently extending the offline trial.
        if (lastSeen > 0L && now < lastSeen - 300000L) {
            prefs.edit().putBoolean("trial_clock_rollback_detected", true).apply();
        }
        if (prefs.getBoolean("trial_clock_rollback_detected", false)) return true;
        prefs.edit().putLong("trial_last_seen", Math.max(lastSeen, now)).apply();
        return now - start >= 7L * 24L * 60L * 60L * 1000L;
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp * getResources().getDisplayMetrics().density);
        return d;
    }

    private void addHomeNavigation(LinearLayout parent) {
        activeScreenTitle = "legacy";
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button home = button("⌂ العودة إلى الرئيسية");
        home.setOnClickListener(v -> buildHome());
        Button print = button("🖨️ إرسال إلى الطابعة");
        print.setOnClickListener(v -> printView(parent, "الشاشة الحالية"));
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(0, -2, 1f);
        actionLp.setMargins(3, 0, 3, 10);
        actions.addView(home, actionLp);
        actions.addView(print, new LinearLayout.LayoutParams(0, -2, 1f));
        parent.addView(actions, 0, new LinearLayout.LayoutParams(-1, -2));
    }

    private void base(String title) {
        activeScreenTitle = title;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(16,14,16,14);
        head.setBackground(rounded(NAVY, 0));
        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.ic_bakery);
        logo.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        logo.setPadding(2,2,2,2);
        logo.setBackground(rounded(NAVY,12));
        head.addView(logo, new LinearLayout.LayoutParams(60,60));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextSize(19);
        name.setTextColor(Color.WHITE);
        name.setTypeface(null,1);
        TextView subtitle = new TextView(this);
        subtitle.setText(businessName()+"  •  إدارة المخبز والمخزون والتشغيل");
        subtitle.setTextSize(12);
        subtitle.setTextColor(Color.rgb(236,226,190));
        titles.addView(name);
        titles.addView(subtitle);
        head.addView(titles,new LinearLayout.LayoutParams(0,-2,1f));
        addLanguageButton(head);
        head.setElevation(5f);
        root.addView(head);
        LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);actions.setPadding(8,4,8,4);
        LinearLayout.LayoutParams actionButtonLp=new LinearLayout.LayoutParams(0,-2,1f);
        actionButtonLp.setMargins(3,2,3,2);
        Button home = button("⌂ الرئيسية");
        home.setTextColor(Color.WHITE);home.setBackground(rounded(Color.rgb(35,68,96),10));
        home.setOnClickListener(v -> buildHome());
        actions.addView(home,new LinearLayout.LayoutParams(actionButtonLp));
        Button print=button("🖨️ إرسال إلى الطابعة");
        print.setOnClickListener(v->printVisibleScreen(title));
        actions.addView(print,new LinearLayout.LayoutParams(actionButtonLp));
        root.addView(actions);

        LinearLayout quickHelp=new LinearLayout(this);quickHelp.setOrientation(LinearLayout.HORIZONTAL);quickHelp.setPadding(8,2,8,2);
        Button guideQuick=button("📘 الدليل");
        guideQuick.setOnClickListener(v->showGuide());
        quickHelp.addView(guideQuick,new LinearLayout.LayoutParams(actionButtonLp));
        Button supportQuick=button("🟢 دعم واتساب");
        supportQuick.setOnClickListener(v->openWhatsApp("السلام عليكم، أحتاج دعمًا فنيًا لتطبيق رقمون حسابات المخابز "+BuildConfig.VERSION_NAME+"."));
        quickHelp.addView(supportQuick,new LinearLayout.LayoutParams(actionButtonLp));
        root.addView(quickHelp);

        LinearLayout quickBusiness=new LinearLayout(this);quickBusiness.setOrientation(LinearLayout.HORIZONTAL);quickBusiness.setPadding(8,2,8,4);
        Button plansQuick=button("🔐 الأسعار والاشتراك");
        plansQuick.setOnClickListener(v->showPaywall());
        quickBusiness.addView(plansQuick,new LinearLayout.LayoutParams(actionButtonLp));
        Button calendarQuick=button("📅 الرزنامة");
        calendarQuick.setOnClickListener(v->chooseDateForCurrentScreen());
        quickBusiness.addView(calendarQuick,new LinearLayout.LayoutParams(actionButtonLp));
        root.addView(quickBusiness);
        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setPadding(14,14,14,20);
        scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        setContentView(root);
    }


    private void chooseDateForCurrentScreen() {
        Calendar calendar=Calendar.getInstance();
        try {
            java.util.Date selected=new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(day);
            if(selected!=null)calendar.setTime(selected);
        } catch(Exception ignored) {}
        new DatePickerDialog(this,(view,year,month,dayOfMonth)->{
            day=String.format(Locale.US,"%04d-%02d-%02d",year,month+1,dayOfMonth);
            if(dateLabel!=null)dateLabel.setText("📅 التاريخ: "+day);
            if(statusLabel!=null)updateStatus();
            toast("تم اختيار تاريخ العمل: "+day);
        },calendar.get(Calendar.YEAR),calendar.get(Calendar.MONTH),calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private String businessName(){
        try{Cursor c=store.getReadableDatabase().rawQuery("SELECT business_name FROM company_settings WHERE id=1",null);try{if(c.moveToFirst()){String n=c.getString(0);if(n!=null&&!n.trim().isEmpty())return n.trim();}}finally{c.close();}}catch(Exception ignored){}
        String n=getSharedPreferences("bakery_profile",MODE_PRIVATE).getString("business_name","");
        return n==null||n.trim().isEmpty()?"المخبز":n.trim();
    }
    private void editBusinessName(){
        EditText field=new EditText(this);field.setSingleLine(true);field.setHint("اسم المخبز أو المصنع");field.setText(businessName());
        new LocalizedAlertDialogBuilder(this).setTitle("بيانات المنشأة").setMessage("سيظهر الاسم في رأس الشاشات والمطبوعات.").setView(field)
            .setNegativeButton("إلغاء",null).setPositiveButton("حفظ",(d,w)->{String n=field.getText().toString().trim();if(n.length()<2){toast("أدخل اسماً صحيحاً");return;}getSharedPreferences("bakery_profile",MODE_PRIVATE).edit().putString("business_name",n).apply();ContentValues cv=new ContentValues();cv.put("business_name",n);store.getWritableDatabase().update("company_settings",cv,"id=1",null);buildHome();}).show();
    }
    private void showPrinterSettings(){
        new LocalizedAlertDialogBuilder(this).setTitle("🖨️ إعداد الطابعة")
            .setMessage("يمكنك استخدام خدمة طباعة Android أو الطباعة الحرارية المباشرة لطابعات ESC/POS المتوافقة عبر Bluetooth أو USB أو الشبكة المحلية. اختر 58 أو 80 مم. الأجهزة ذات البروتوكولات المغلقة تحتاج إلى خدمة الشركة المصنعة.")
            .setNegativeButton("إغلاق",null)
            .setPositiveButton("طباعة Android", (d,w)->printText("اختبار الطابعة",businessName()+"\nاختبار اتصال الطباعة\n"+day))
            .setNeutralButton("طباعة حرارية مباشرة",(d,w)->{pendingPrintJobName="اختبار الطابعة";pendingPrintBody=businessName()+"\nاختبار اتصال الطباعة\n"+day;showThermalPrinterMenu();})
            .show();
    }

    private void showThermalPrinterMenu(){
        new LocalizedAlertDialogBuilder(this).setTitle("الطباعة الحرارية ESC/POS")
            .setItems(new String[]{"Bluetooth — طابعة مقترنة","USB — طابعة موصولة","Wi-Fi / LAN — عنوان IP","اختيار عرض الورق"},(d,which)->{
                if(which==0)chooseThermalWidth(()->chooseBluetoothPrinter());
                else if(which==1)chooseThermalWidth(()->chooseUsbPrinter());
                else if(which==2)chooseThermalWidth(()->enterNetworkPrinter());
                else choosePaperWidth();
            }).show();
    }

    private int thermalWidth(){return getSharedPreferences("printer_profile",MODE_PRIVATE).getInt("paper_width",80);}
    private void chooseThermalWidth(Runnable next){new LocalizedAlertDialogBuilder(this).setTitle("عرض الورق")
        .setSingleChoiceItems(new String[]{"58 مم","80 مم"},thermalWidth()==58?0:1,(d,w)->{
            getSharedPreferences("printer_profile",MODE_PRIVATE).edit().putInt("paper_width",w==0?58:80).apply();d.dismiss();next.run();
        }).setNegativeButton("إلغاء",null).show();}
    private void choosePaperWidth(){chooseThermalWidth(()->toast("تم حفظ عرض الورق."));}

    private void chooseBluetoothPrinter(){
        if(android.os.Build.VERSION.SDK_INT>=31&&checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},7201);return;
        }
        try{
            java.util.List<android.bluetooth.BluetoothDevice> devices=ThermalPrinterService.pairedBluetooth(this);
            if(devices.isEmpty()){toast("لا توجد طابعات Bluetooth مقترنة. اقترن بالطابعة من إعدادات الهاتف أولاً.");return;}
            String[] names=new String[devices.size()];
            for(int i=0;i<devices.size();i++){android.bluetooth.BluetoothDevice device=devices.get(i);String name=device.getName();names[i]=(name==null?"Bluetooth printer":name)+" — "+device.getAddress();}
            new LocalizedAlertDialogBuilder(this).setTitle("اختر الطابعة المقترنة").setItems(names,(d,which)->sendThermalBluetooth(devices.get(which).getAddress())).setNegativeButton("إلغاء",null).show();
        }catch(Exception ex){toast("تعذر قراءة أجهزة Bluetooth: "+ex.getMessage());}
    }
    private void sendThermalBluetooth(String address){
        ThermalPrinterService.printBluetooth(this,address,businessName()+"\n"+pendingPrintJobName+"\n\n"+pendingPrintBody,thermalWidth(),
            (ok,message)->runOnUiThread(()->toast(message)));
    }
    private void chooseUsbPrinter(){
        java.util.List<android.hardware.usb.UsbDevice> devices=ThermalPrinterService.usbDevices(this);
        if(devices.isEmpty()){toast("لم يتم العثور على طابعة USB ذات منفذ Bulk OUT. تحقق من كابل OTG والطاقة.");return;}
        String[] names=new String[devices.size()];
        for(int i=0;i<devices.size();i++){android.hardware.usb.UsbDevice device=devices.get(i);names[i]="USB "+device.getVendorId()+":"+device.getProductId();}
        new LocalizedAlertDialogBuilder(this).setTitle("اختر طابعة USB").setItems(names,(d,which)->{
            String report=businessName()+"\n"+pendingPrintJobName+"\n\n"+pendingPrintBody;
            ThermalPrinterService.printUsb(this,devices.get(which),report,thermalWidth(),(ok,message)->runOnUiThread(()->toast(message)));
        }).setNegativeButton("إلغاء",null).show();
    }
    private void enterNetworkPrinter(){
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(20,8,20,4);
        EditText host=new EditText(this);host.setSingleLine(true);host.setHint("عنوان IP للطابعة مثل 192.168.1.50");
        EditText port=new EditText(this);port.setSingleLine(true);port.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);port.setText("9100");port.setHint("المنفذ");
        form.addView(host);form.addView(port);
        new LocalizedAlertDialogBuilder(this).setTitle("طابعة الشبكة").setView(form).setNegativeButton("إلغاء",null).setPositiveButton("طباعة اختبارية",(d,w)->{
            String address=host.getText().toString().trim();int pnum;
            try{pnum=Integer.parseInt(port.getText().toString().trim());if(address.isEmpty()||pnum<1||pnum>65535)throw new IllegalArgumentException();}
            catch(Exception ex){toast("أدخل عنوان IP ومنفذًا صحيحًا.");return;}
            ThermalPrinterService.printTcp(address,pnum,businessName()+"\n"+pendingPrintJobName+"\n\n"+pendingPrintBody,thermalWidth(),
                (ok,message)->runOnUiThread(()->toast(message)));
        }).show();
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==7201){
            if(grantResults.length>0&&grantResults[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)chooseBluetoothPrinter();
            else toast("لم يتم منح إذن Bluetooth للطباعة.");
        }
    }

    private void printDailyWork(){
        JSONObject data=store.get(day,"cuts");
        StringBuilder report=new StringBuilder();
        report.append("التاريخ: ").append(day).append("\n");
        report.append("اسم المنشأة: ").append(businessName()).append("\n");
        report.append("شغل اليوم\n");
        if(data!=null){java.util.Iterator<String> keys=data.keys();while(keys.hasNext()){String k=keys.next();report.append(k).append(": ").append(data.optString(k,"")).append("\n");}}
        else report.append("لا توجد بيانات مسجلة لشغل اليوم.\n");
        printText("شغل اليوم - "+businessName(),report.toString());
    }
    private String pendingPrintJobName="طباعة";
    private String pendingPrintBody="";
    private void printText(String jobName,String text){
        pendingPrintJobName=jobName;pendingPrintBody=text==null?"":text;
        new LocalizedAlertDialogBuilder(this).setTitle("إرسال إلى الطابعة")
            .setItems(new String[]{"خدمة الطباعة في Android","طابعة حرارية ESC/POS مباشرة"},(d,which)->{
                if(which==0){try{PrinterService.print(this,businessName(),pendingPrintJobName,pendingPrintBody);}catch(Exception ex){toast("تعذر فتح الطباعة: "+ex.getMessage());}}
                else showThermalPrinterMenu();
            }).setNegativeButton("إلغاء",null).show();
    }
    private void printVisibleScreen(String screenTitle){
        printView(content, screenTitle);
    }
    private void printView(View view, String screenTitle){
        StringBuilder out=new StringBuilder("المنشأة: ").append(businessName()).append("\nالشاشة: ").append(screenTitle).append("\nالتاريخ: ").append(day).append("\n\n");
        if(view!=null)appendPrintable(view,out);
        if(out.length()<80){toast("لا توجد بيانات ظاهرة للطباعة.");return;}
        printText(screenTitle+" - "+businessName(),out.toString());
    }
    private void appendPrintable(View view,StringBuilder out){
        if(view instanceof EditText){String value=((EditText)view).getText().toString().trim();if(!value.isEmpty())out.append(value).append("\n");return;}
        if(view instanceof TextView){String value=((TextView)view).getText().toString().trim();if(!value.isEmpty())out.append(value).append("\n");}
        if(view instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)view;for(int i=0;i<group.getChildCount();i++)appendPrintable(group.getChildAt(i),out);}
    }

    private void buildHome() {
        if (!LicenseAccessGate.isAccessAllowed(this)) {
            pinAuthenticated = false;
            paywallLocked = true;
            showPaywall();
            return;
        }
        base("🥖 رقمون حسابات المخابز " + BuildConfig.VERSION_NAME + "");
        TextView intro = text("منظومة يومية متكاملة للمخبز — من رصيد الدقيق إلى الإنتاج والتحصيل وهامش الربح.",16);
        content.addView(intro);
        if (!hasActiveLicense()) {
            long daysLeft = trialDaysRemaining();
            TextView trialNotice = text(
                daysLeft > 0
                    ? "التجربة المجانية مفعّلة — متبقٍ " + daysLeft + " يوم. بعد إكمال 7 أيام ستظهر شاشة الاشتراك، وتبقى بياناتك محفوظة دون حذف."
                    : "انتهت التجربة المجانية. يلزم تفعيل باقة للوصول إلى الدفاتر. بياناتك المحلية لا تُحذف.",
                15);
            trialNotice.setTextColor(NAVY);
            trialNotice.setPadding(12, 12, 12, 12);
            trialNotice.setBackground(rounded(0xFFFFF3CD, 10));
            content.addView(trialNotice);
            Button plans = button("عرض الباقات والاشتراك");
            plans.setOnClickListener(v -> showPaywall());
            content.addView(plans);
        }
        addBakeryHero();
        Button profile=button("🏷️ بيانات المنشأة: "+businessName());profile.setOnClickListener(v->editBusinessName());content.addView(profile);
        content.addView(text("المستخدم الحالي: "+EnterpriseSession.requireUsername(),14));
        Button switchUser=button("🔄 تسجيل الخروج وتبديل الموظف");
        switchUser.setOnClickListener(v->new LocalizedAlertDialogBuilder(MainActivity.this)
            .setMessage("سيتم قفل الدفاتر الحالية والعودة إلى تسجيل الدخول. هل تريد المتابعة؟")
            .setNegativeButton("إلغاء",null).setPositiveButton("تبديل المستخدم",(d,w)->{
                EnterpriseSession.end();pinAuthenticated=false;showPinLogin();
            }).show());
        content.addView(switchUser);
        if(PermissionService.hasPermission(store.getReadableDatabase(),EnterpriseSession.requireUsername(),"MAIN","USERS_MANAGE")) {
            Button employees=button("👥 إدارة حسابات الموظفين والأدوار");
            employees.setOnClickListener(v->startActivity(new Intent(MainActivity.this,EmployeeAccountsActivity.class)));
            content.addView(employees);
        }
        Button printer=button("🖨️ إعداد الطابعة والطباعة");printer.setOnClickListener(v->showPrinterSettings());content.addView(printer);
        Button printDaily=button("🖨️ طباعة شغل اليوم");printDaily.setOnClickListener(v->printDailyWork());content.addView(printDaily);
        LinearLayout dateRow = new LinearLayout(this); dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateLabel = text("📅 التاريخ: " + day,16); dateRow.addView(dateLabel,new LinearLayout.LayoutParams(0,-2,1f));
        Button choose = button("اختيار التاريخ"); choose.setOnClickListener(v -> chooseDate()); dateRow.addView(choose); content.addView(dateRow);
        statusLabel = text("",14); content.addView(statusLabel);
        addDashboardSummary();
        addCard("👥 العملاء والموردون والحسابات البنكية","سجل مركزي للبحث والاختيار، وبيانات IBAN والعملات.",()->startActivity(new Intent(MainActivity.this, PartyDirectoryActivity.class)));
        addCard("🏭 مصنع الخبائز والحلويات والباسطة","نظام مستقل للمخزون والوصفات والإنتاج والتوزيع والمبيعات والتكاليف والحسابات.",()->startActivity(new Intent(MainActivity.this, FactoryActivity.class)));
        addCard("📦 1. المخزن","أرصدة الدقيق والخميرة والأكياس والزيت والملح والوقود والمعدات. يظهر رصيد اليوم السابق تلقائيًا.",()->openModule("stock"));
        addCard("🥖 2. شغل اليوم والإنتاج","عدد جوالات الدقيق المستخدمة، عدد الأرغفة لكل جوال، وقيمة الإنتاج بالجنيه. يُخصم الدقيق تلقائيًا من المخزن.",()->openModule("cuts"));
        addCard("👷 3. يومية العمال","اسم العامل، الوظيفة، عدد الشغل، عمالة الجوال، وجملة العمل",()->openModule("workers"));
        addCard("💵 4. الكاش وبيع الشباك","النقد، الديون، التحويل البنكي ورقم العملية",()->openModule("window"));
        addCard("🚚 5. التوزيع","اسم العميل، الكمية، الكاش، الديون، التحويل وفرق السعر",()->openModule("distribution"));
        addCard("🧾 6. منصرفات المحل","وجبات العمال، الصيانة، المشتريات والمنصرفات الأخرى",()->openModule("expenses"));
        addCard("♻️ 7. التالف","عدد العيش التالف وسبب التلف",()->openModule("spoilage"));
        addCard("🧮 8. المحاسب والحساب","جمع القطعيات ومراجعة الكاش والديون والتحويلات واليوميات والمنصرفات والتالف",this::showAccounts);
        addCard("📚 10. دفتر الأستاذ العام","ميزان المراجعة وقائمة الدخل وإدارة الفترات المالية والقيود المرحلة.",this::openBakeryLedger);
        addCard("🏭 9. حساب التشغيل والتكلفة","تكلفة الوقود والدقيق والخميرة والزيت والملح والأكياس، وتقدير هامش الربح",this::showCosting);
        Button backup = button("🗂️ نسخ احتياطي واستعادة البيانات"); backup.setOnClickListener(v->backupRestoreMenu()); content.addView(backup);
        Button guide = button("📘 الدليل الإرشادي الشامل"); guide.setOnClickListener(v->showGuide()); content.addView(guide);
        Button faq = button("❓ الأسئلة الشائعة وحلول المشكلات"); faq.setOnClickListener(v->showFaq()); content.addView(faq);
        Button update = button("⬆️ التحقق من التحديثات وتنزيل أحدث إصدار");
        update.setOnClickListener(v -> showUpdateDialog());
        content.addView(update);
        Button pricing = button("🔐 الاشتراك والأسعار والتفعيل"); pricing.setOnClickListener(v->showPaywall()); content.addView(pricing);
        Button support = button("🟢 الدعم الفني والتفعيل عبر واتساب"); support.setOnClickListener(v->openWhatsApp("السلام عليكم، أحتاج دعمًا فنيًا لتطبيق رقمون حسابات المخابز " + BuildConfig.VERSION_NAME + ".")); content.addView(support);
        updateStatus();
    }

    private void addBakeryHero() {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(18,16,18,16);
        android.graphics.drawable.GradientDrawable background =
            new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{NAVY, Color.rgb(25,58,88)});
        background.setCornerRadius(18 * getResources().getDisplayMetrics().density);
        background.setStroke(Math.max(1,(int)(1.5f*getResources().getDisplayMetrics().density)), GOLD);
        hero.setBackground(background);
        hero.setElevation(4f);

        android.widget.ImageView emblem = new android.widget.ImageView(this);
        emblem.setImageResource(R.drawable.ic_bakery);
        emblem.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams emblemLp = new LinearLayout.LayoutParams(76,76);
        emblemLp.gravity = Gravity.CENTER_HORIZONTAL;
        emblemLp.bottomMargin = 8;
        hero.addView(emblem, emblemLp);

        TextView brand = text("🌾  سنابل القمح والخبز  •  رغيف اليوم بميزان دقيق",19);
        brand.setTextColor(Color.WHITE);
        brand.setTypeface(null,1);
        hero.addView(brand);
        TextView sub = text("المخزن  ←  القطعيات  ←  العمال  ←  التحصيل  ←  التسوية",13);
        sub.setTextColor(Color.rgb(239,229,195));
        hero.addView(sub);

        TextView trial = text(hasActiveLicense()
            ? "✓ الترخيص مفعّل على هذا الجهاز"
            : "🎁 التجربة المجانية: " + trialDaysRemaining() + " يوم متبقٍ — البيانات محفوظة محليًا",12);
        trial.setTextColor(Color.WHITE);
        hero.addView(trial);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button stock = button("📦 المخزن");
        stock.setOnClickListener(v -> openModule("stock"));
        Button work = button("🥖 شغل اليوم");
        work.setOnClickListener(v -> openModule("cuts"));
        LinearLayout.LayoutParams actionLp = new LinearLayout.LayoutParams(0,-2,1f);
        actionLp.setMargins(3,6,3,0);
        actions.addView(stock, actionLp);
        actions.addView(work, actionLp);
        hero.addView(actions);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(0,6,0,12);
        content.addView(hero,lp);
    }

    private void addDashboardSummary() {
        content.addView(text("📊 ملخص المخبز لهذا اليوم",18));
        LinearLayout first = new LinearLayout(this);
        first.setOrientation(LinearLayout.HORIZONTAL);
        addMetricTile(first, "flour", "📦 رصيد الدقيق", fmt(stockFlourValue()) + " جوال", "المتبقي بعد خصم شغل اليوم");
        addMetricTile(first, "work", "🥖 شغل اليوم", fmt(val("cuts","work_units")) + " جوال", "خصم آلي من الرصيد");
        content.addView(first);
        LinearLayout second = new LinearLayout(this);
        second.setOrientation(LinearLayout.HORIZONTAL);
        long production = 0L, margin = 0L;
        try {
            production = productionValue();
            margin = BakeryMath.salesLessOperatingCost(salesRevenue(), costingTotal());
        } catch (Exception ignored) { /* keep the dashboard available if a daily record needs correction */ }
        addMetricTile(second, "production", "💵 قيمة الإنتاج", fmt(production) + " ج", "بحسب سعر القطعيات");
        addMetricTile(second, "margin", "📈 هامش الربح", fmt(margin) + " ج", "التحصيل ناقص تكلفة تشغيل اليوم");
        content.addView(second);
    }

    private void addMetricTile(LinearLayout row, String key, String heading, String value, String caption) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(10,10,10,10);
        tile.setBackground(rounded(Color.WHITE,16));
        tile.setElevation(2f);
        TextView h = text(heading,13);
        h.setTextColor(NAVY);
        h.setTypeface(null,1);
        TextView v = text(value,18);
        v.setTextColor(NAVY);
        v.setTypeface(null,1);
        TextView note = text(caption,11);
        note.setTextColor(Color.rgb(91,101,116));
        tile.addView(h);
        tile.addView(v);
        tile.addView(note);
        if ("flour".equals(key)) flourMetric = v;
        else if ("work".equals(key)) workMetric = v;
        else if ("production".equals(key)) productionMetric = v;
        else if ("margin".equals(key)) marginMetric = v;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-2,1f);
        lp.setMargins(4,4,4,8);
        row.addView(tile,lp);
    }

    private void addCard(String title, String description, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(16,14,16,14);
        card.setBackground(rounded(Color.WHITE,18));
        card.setElevation(3f);
        TextView h = text(title,18);
        h.setTextColor(NAVY);
        h.setTypeface(null,1);
        card.addView(h);
        TextView desc = text(description,14);
        desc.setTextColor(Color.rgb(78,89,105));
        card.addView(desc);
        Button open = button("فتح القسم  ←");
        open.setOnClickListener(v->action.run());
        card.addView(open);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.setMargins(0,7,0,7);
        content.addView(card,lp);
    }

    private TextView text(String value, int size) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(Color.rgb(31,41,55));
        v.setPadding(7,8,7,8); return v;
    }
    private Button button(String value) {
        Button b = new Button(this);
        b.setText(value);
        b.setAllCaps(false);
        b.setTextColor(NAVY);
        b.setTextSize(15);
        b.setTypeface(null,1);
        b.setMinHeight(48);
        b.setBackground(rounded(GOLD,14));
        b.setElevation(2f);
        return b;
    }

    private Button actionButton(String value,Runnable action) {
        Button b=button(value);
        b.setOnClickListener(v->action.run());
        return b;
    }

    private void chooseDate() {
        Calendar c = Calendar.getInstance();
        try { c.setTime(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(day)); } catch(Exception ignored) {}
        new DatePickerDialog(this,(view,y,m,d)->{
            day=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d);
            if(dateLabel!=null) dateLabel.setText("📅 التاريخ: "+day);
            updateStatus();
        },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private Field[] schema(String module) {
        switch(module) {
            case "stock": return new Field[]{
                t("items_rows","جدول المخزون — الصنف | الكمية والوحدة | سعر الوحدة بالجنيه",
                    "دقيق | 50 جوال | 60000\nملح | 25 كيلو | 2000\nخميرة | 45 باكو | 6000\nزيت | 108 رطل | 5000\nأكياس | 50 لفة | 2000\nجاز | 0 جالون | 0\nغاز | 0 أسطوانة | 0\nحطب | 0 قنطار | 0\nأضف كل صنف في سطر مستقل: الصنف | الكمية والوحدة | سعر الوحدة"),
                t("equipment","المعدات (اختياري)","اسم المعدة وحالتها"),
                t("notes","ملاحظات المخزن","")
            };
            case "cuts": return new Field[]{
                f("work_units","عدد جوالات الدقيق المستخدمة في شغل اليوم"),
                t("production_rows","القطعيات — رقم الجوال | عدد الأرغفة المنتجة","1 | 700\n2 | 800\n3 | 650\nكل جوال في سطر مستقل"),
                f("loaves_per_1000","عدد الأرغفة التي تساوي 1,000 جنيه")
            };
            case "workers": return new Field[]{
                t("rows","تفاصيل العمال — سطر لكل عامل","الاسم | الوظيفة | عدد الشغل | أجرة الوحدة\nمثال: أحمد | خباز | 10 | 500"),
                t("notes","ملاحظات يومية العمال","")
            };
            case "window": return new Field[]{
                f("cash","الكاش المقبوض من الشباك (جنيه)"),f("debt","ديون الشباك (جنيه)"),
                f("bank","تحويلات الشباك عبر بنكك/البنك (جنيه)"),t("bank_ref","رقم العملية/مرجع التحويل",""),
                t("notes","ملاحظات بيع الشباك","")
            };
            case "distribution": return new Field[]{
                t("rows","التوزيع — العميل | عدد الأرغفة | نقداً | ديون | بنكك | فرق السعر","أحمد | 100 | 19000 | 0 | 3000 | 0\nبقالة النيل | 200 | 44000 | 0 | 0 | 0\nكل عميل في سطر مستقل. سجّل مبلغ كل عملية في وسيلة التحصيل الفعلية فقط، ولا تكرر المبلغ."),
                t("notes","ملاحظات التوزيع","")
            };
            case "expenses": return new Field[]{
                f("meals","وجبات العمال (جنيه)"),f("maintenance","الصيانة (جنيه)"),f("purchases","مشتريات تشغيلية مباشرة لا تخص المخزون (جنيه)"),
                t("rows","منصرفات أخرى — سطر لكل منصرف","البيان | المبلغ\nمثال: ماء | 2500"),
                t("notes","ملاحظات المنصرفات","")
            };
            case "spoilage": return new Field[]{f("loaves","عدد العيش التالف"),t("reason","سبب التلف / الملاحظات","")};
            case "costing": return new Field[]{
                f("unit_flour","دقيق — تكلفة الدقيق لكل وحدة شغل (جنيه)"),f("unit_yeast","خميرة — تكلفة الخميرة لكل وحدة شغل (جنيه)"),
                f("unit_oil","زيت — تكلفة الزيت لكل وحدة شغل (جنيه)"),f("unit_bags","أكياس — تكلفة الأكياس لكل وحدة شغل (جنيه)"),
                f("unit_salt","ملح — تكلفة الملح لكل وحدة شغل (جنيه)"),f("unit_wood","حطب — تكلفة الحطب لكل وحدة شغل (جنيه)"),
                f("unit_gas","غاز — تكلفة الغاز لكل وحدة شغل (جنيه)"),f("unit_diesel","جاز — تكلفة الجاز لكل وحدة شغل (جنيه)"),
                f("unit_other1","تكلفة أخرى 1 لكل وحدة شغل (جنيه)"),f("unit_other2","تكلفة أخرى 2 لكل وحدة شغل (جنيه)"),
                f("unit_other3","تكلفة أخرى 3 لكل وحدة شغل (جنيه)")
            };
            default: return new Field[0];
        }
    }

    private String titleFor(String module) {
        switch(module) {
            case "stock": return "المخزن"; case "cuts": return "القطعيات"; case "workers": return "يومية العمال";
            case "window": return "الكاش وبيع الشباك"; case "distribution": return "التوزيع";
            case "expenses": return "منصرفات المحل"; case "spoilage": return "التالف"; case "costing": return "حساب التشغيل والتكلفة"; default: return module;
        }
    }

    private EditText inventoryCell(String value, String hint, boolean numeric) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setPadding(6,8,6,8);
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        GradientDrawable border = rounded(Color.WHITE,4);
        border.setStroke(Math.max(1,(int)(1f*getResources().getDisplayMetrics().density)),Color.rgb(150,165,181));
        e.setBackground(border);
        return e;
    }

    private void addInventoryRow(LinearLayout table, java.util.List<EditText[]> rows, String item, String quantity, String consumption, String price) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        EditText name = inventoryCell(item,"الصنف",false);
        EditText qty = inventoryCell(quantity,"الرصيد + الوحدة",false);
        EditText used = inventoryCell(consumption,"استهلاك/جوال",true);
        EditText unitPrice = inventoryCell(price,"سعر الوحدة",true);
        EditText[] cells={name,qty,used,unitPrice};
        for(EditText e:cells) {
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);
            lp.setMargins(2,2,2,2);
            row.addView(e,lp);
        }
        table.addView(row,new LinearLayout.LayoutParams(-1,-2));
        rows.add(cells);
    }

    private String normalizeRows(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        // Recover rows saved by older builds with literal backslash-n separators.
        return raw.replace("\n", "\n").replace("\r\n", "\n").replace("\r", "\n");
    }

    private String[] stockParts(String line) {
        String[] p=line.split("\\|",-1);
        if(p.length>=4) return new String[]{p[0].trim(),p[1].trim(),p[2].trim(),p[3].trim()};
        if(p.length==3) {
            String name=p[0].trim();
            String rate=(name.contains("دقيق") || name.equalsIgnoreCase("flour"))?"1":"0";
            return new String[]{name,p[1].trim(),rate,p[2].trim()};
        }
        return new String[]{line.trim(),"0 وحدة","0","0"};
    }

    private void openStockTable() {
        JSONObject saved=store.get(day,"stock");
        JSONObject current=store.get(day,"stock");
        if(current.length()==0) {
            JSONObject previous=store.getLatest(day,"stock");
            if(previous.length()>0) saved=previous;
        }
        try {
            String raw=saved.optString("items_rows","").trim();
            if(raw.isEmpty()) raw=legacyStockRows(saved);
            long flourQty=stockFlourQuantity(saved);
            raw=setStockFlourQuantity(raw,flourQty);
            if(current.length()>0) {
                JSONObject applied=store.readMaterialUsage(day);
                if(applied.length()==0 && store.usageForDate(day)>0) applied.put("دقيق",store.usageForDate(day));
                raw=store.adjustMaterialRows(raw,applied,true);
            }
            saved.put("items_rows",raw);
        } catch(Exception ex) { toast("تعذر تجهيز المخزون للتحرير؛ لم تُمسح أي بيانات."); return; }

        ScrollView scroll=new ScrollView(this);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(8,8,8,12); scroll.addView(box);
        addHomeNavigation(box);
        box.addView(text("أدخل رصيد كل مادة، وكمية استهلاكها مع جوال دقيق واحد، وسعر وحدة الاستهلاك. يُخصم الاستهلاك تلقائيًا عند حفظ شغل اليوم.",14));
        LinearLayout table=new LinearLayout(this); table.setOrientation(LinearLayout.VERTICAL); table.setPadding(2,2,2,2); table.setBackground(rounded(Color.rgb(222,229,237),4));
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.HORIZONTAL); header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] headings={"الصنف","الرصيد والوحدة","استهلاك/جوال","سعر الوحدة"};
        for(String heading:headings) {
            TextView h=text(heading,12); h.setTextColor(Color.WHITE); h.setTypeface(null,1); h.setGravity(Gravity.CENTER); h.setBackground(rounded(NAVY,3));
            LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,-2,1f); hp.setMargins(2,2,2,2); header.addView(h,hp);
        }
        table.addView(header);
        java.util.List<EditText[]> rows=new java.util.ArrayList<>();
        for(String line:normalizeRows(saved.optString("items_rows","")).split("\\r?\n")) {
            if(line.trim().isEmpty()) continue;
            String[] p=stockParts(line);
            addInventoryRow(table,rows,p[0],p[1],p[2],p[3]);
        }
        if(rows.isEmpty()) {
            String[][] defaults={{"دقيق","0 جوال","1","0"},{"ملح","0 كيلو","0","0"},{"خميرة","0 باكو","0","0"},{"زيت","0 رطل","0","0"},{"أكياس","0 لفة","0","0"},{"جاز","0 جالون","0","0"},{"غاز","0 أسطوانة","0","0"},{"حطب","0 قنطار","0","0"}};
            for(String[] item:defaults) addInventoryRow(table,rows,item[0],item[1],item[2],item[3]);
        }
        box.addView(table);
        Button add=button("＋ إضافة مادة للمخزون"); add.setOnClickListener(v->addInventoryRow(table,rows,"","","","")); box.addView(add);
        box.addView(text("المعدات (اختياري)",14)); EditText equipment=inventoryCell(saved.optString("equipment",""),"اسم المعدة وحالتها",false); box.addView(equipment);
        box.addView(text("ملاحظات المخزن",14)); EditText notes=inventoryCell(saved.optString("notes",""),"ملاحظات",false); box.addView(notes);
        final JSONObject savedStockForCost;
        try { savedStockForCost=new JSONObject(saved.toString()); }
        catch(Exception ex) { toast("تعذر تثبيت تكلفة المخزون الحالية للتحرير."); return; }
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("📦 المخزن والتكلفة حسب الاستهلاك — "+day).setView(scroll).setNegativeButton("إلغاء",null).setPositiveButton("حفظ جدول المخزون",null).create();
        dialog.setOnShowListener(ignored->{
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                StringBuilder textRows=new StringBuilder();
                for(EditText[] cells:rows) {
                    String name=cells[0].getText().toString().trim(), qty=cells[1].getText().toString().trim(),
                        consumption=cells[2].getText().toString().trim(), price=cells[3].getText().toString().trim();
                    if(name.isEmpty()&&qty.isEmpty()&&consumption.isEmpty()&&price.isEmpty()) continue;
                    if(textRows.length()>0) textRows.append("\n");
                    textRows.append(name).append(" | ").append(qty).append(" | ").append(consumption).append(" | ").append(price);
                }
                JSONObject record=new JSONObject(); record.put("items_rows",textRows.toString());
                int currencyScale=BakeryStockCost.minorUnits(store.getReadableDatabase(),BakeryStockCost.baseCurrency(store.getReadableDatabase()));
                record.put("unit_cost_minor",BakeryStockCost.reconcileEditedPrices(savedStockForCost,textRows.toString(),currencyScale));
                record.put("equipment",equipment.getText().toString().trim()); record.put("notes",notes.getText().toString().trim());
                validateStockRows(record.optString("items_rows",""));
                record.put("flour",String.valueOf(stockFlourQuantity(record)));
                store.saveStockWithInventory(day,record); updateStatus(); dialog.dismiss();
                toast("حُفظ جدول المواد ومعدلات الاستهلاك. سيُخصم الاستخدام عند حفظ شغل اليوم.");
            } catch(Exception ex) { toast("لم يُحفظ المخزون: "+ex.getMessage()); }
        });
        });
        dialog.show();
    }

    private EditText ruledCell(String value, String hint, boolean numeric) {
        EditText e = inventoryCell(value, hint, numeric);
        e.setTextSize(13);
        e.setGravity(Gravity.CENTER);
        e.setMinHeight((int)(48 * getResources().getDisplayMetrics().density));
        GradientDrawable border = rounded(Color.WHITE, 0);
        border.setStroke(Math.max(1,(int)(1f*getResources().getDisplayMetrics().density)),Color.rgb(100,116,139));
        e.setBackground(border);
        return e;
    }

    private TextView ruledHeading(String value) {
        TextView h = text(value, 12);
        h.setTextColor(Color.WHITE); h.setTypeface(null,1); h.setGravity(Gravity.CENTER);
        h.setPadding(3,10,3,10); h.setBackground(rounded(NAVY,0));
        return h;
    }

    private void openWorkersTable() {
        JSONObject saved=store.get(day,"workers");
        ScrollView scroll=new ScrollView(this);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(8,8,8,12); scroll.addView(box);
        addHomeNavigation(box);
        box.addView(text("جدول يومية العمال — كل عامل في صف مستقل. الأجرة هي سعر الجوال الواحد للشغل، ويُحسب الإجمالي تلقائيًا من عدد الشغل × الأجرة.",14));
        LinearLayout table=new LinearLayout(this); table.setOrientation(LinearLayout.VERTICAL); table.setPadding(2,2,2,2); table.setBackground(rounded(Color.rgb(100,116,139),0));
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.HORIZONTAL); header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] titles={"الاسم","الوظيفة","عدد الشغل","سعر الجوال الواحد للشغل"};
        for(String title:titles) { TextView h=ruledHeading(title); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f); lp.setMargins(1,1,1,1); header.addView(h,lp); }
        table.addView(header);
        java.util.List<EditText[]> rows=new java.util.ArrayList<>();
        String raw=normalizeRows(saved.optString("rows",""));
        for(String line:raw.split("\\r?\n")) {
            if(line.trim().isEmpty()) continue;
            String[] p=line.split("\\|",-1);
            addWorkerTableRow(table,rows,p.length>0?p[0].trim():"",p.length>1?p[1].trim():"",p.length>2?p[2].trim():"",p.length>3?p[3].trim():"");
        }
        if(rows.isEmpty()) addWorkerTableRow(table,rows,"","","","");
        box.addView(table);
        Button add=button("＋ إضافة عامل"); add.setOnClickListener(v->addWorkerTableRow(table,rows,"","","","")); box.addView(add);
        box.addView(text("ملاحظات يومية العمال",14));
        EditText notes=ruledCell(saved.optString("notes",""),"ملاحظات اختيارية",false); notes.setGravity(Gravity.TOP|Gravity.RIGHT); notes.setMinLines(2); box.addView(notes);
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("يومية العمال — "+day).setView(scroll)
            .setNegativeButton("إلغاء",null).setPositiveButton("حفظ الجدول",null).create();
        dialog.setOnShowListener(ignored->{
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                StringBuilder out=new StringBuilder();
                for(EditText[] row:rows) {
                    String name=row[0].getText().toString().trim(), job=row[1].getText().toString().trim();
                    String count=row[2].getText().toString().trim(), rate=row[3].getText().toString().trim();
                    if(name.isEmpty()&&job.isEmpty()&&count.isEmpty()&&rate.isEmpty()) continue;
                    if(name.isEmpty()||job.isEmpty()) throw new IllegalArgumentException("أدخل اسم العامل والوظيفة في كل صف مستخدم.");
                    long n=parseLong(count), w=parseLong(rate);
                    if(n<0||w<0) throw new IllegalArgumentException("عدد الشغل والأجرة لا يقبلان القيم السالبة.");
                    if(out.length()>0) out.append("\n");
                    out.append(name.replace("|","/")).append(" | ").append(job.replace("|","/")).append(" | ").append(n).append(" | ").append(w);
                }
                JSONObject record=new JSONObject(); record.put("rows",out.toString()); record.put("notes",notes.getText().toString().trim());
                store.put(day,"workers",record); updateStatus(); toast("تم حفظ جدول العمال المسطّر.");
                dialog.dismiss();
            } catch(Exception ex) { toast("لم يُحفظ جدول العمال: "+ex.getMessage()); }
        });
        });
        dialog.show();
    }

    private void addWorkerTableRow(LinearLayout table, java.util.List<EditText[]> rows, String name, String job, String count, String rate) {
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        EditText[] cells={ruledCell(name,"الاسم",false),ruledCell(job,"الوظيفة",false),ruledCell(count,"عدد الشغل",true),ruledCell(rate,"سعر الجوال",true)};
        for(EditText cell:cells) { LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f); lp.setMargins(1,1,1,1); row.addView(cell,lp); }
        table.addView(row,new LinearLayout.LayoutParams(-1,-2)); rows.add(cells);
    }

    private void openWindowTable() {
        JSONObject saved=store.get(day,"window"); ScrollView sc=new ScrollView(this);
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(8,8,8,12);sc.addView(box);
        addHomeNavigation(box);
        box.addView(text("النقد والديون، ثم أضف كل تحويل بنكك في صف مستقل بالمبلغ ورقم العملية.",14));
        EditText cash=ruledCell(saved.optString("cash",""),"إجمالي النقد",true),debt=ruledCell(saved.optString("debt",""),"إجمالي الديون",true);
        box.addView(text("النقد",14));box.addView(cash);box.addView(text("الديون",14));box.addView(debt);
        box.addView(text("تحويلات بنكك",15));LinearLayout table=new LinearLayout(this);table.setOrientation(1);
        java.util.List<EditText[]> rows=new java.util.ArrayList<>();
        String raw=normalizeRows(saved.optString("bank_transfers",""));
        for(String line:raw.split("\\r?\n"))if(!line.trim().isEmpty()){String[] p=line.split("\\|",-1);addBankTransferRow(table,rows,p[0].trim(),p.length>1?p[1].trim():"");}
        if(rows.isEmpty()){long old=saved.optLong("bank",0);if(old>0||!saved.optString("bank_ref","").isEmpty())addBankTransferRow(table,rows,String.valueOf(old),saved.optString("bank_ref",""));else addBankTransferRow(table,rows,"","");}
        box.addView(table);Button add=button("＋ إضافة تحويل بنكك");box.addView(add);
        TextView total=text("إجمالي بنكك: 0",15);box.addView(total);
        Runnable calc=()->{try{long n=0;for(EditText[] x:rows)if(!x[0].getText().toString().trim().isEmpty())n=exactAdd(n,parseLong(x[0].getText().toString()));total.setText("إجمالي بنكك: "+fmt(n));}catch(Exception e){total.setText("راجع مبالغ بنكك");}};
        android.text.TextWatcher watcher=new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){calc.run();}public void afterTextChanged(android.text.Editable e){}};
        for(EditText[] x:rows)x[0].addTextChangedListener(watcher);
        add.setOnClickListener(v->{addBankTransferRow(table,rows,"","");rows.get(rows.size()-1)[0].addTextChangedListener(watcher);calc.run();});calc.run();
        EditText notes=ruledCell(saved.optString("notes",""),"ملاحظات",false);box.addView(notes);
        AlertDialog dlg=new LocalizedAlertDialogBuilder(this).setTitle("بيع الشباك — "+day).setView(sc).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",null).create();
        dlg.setOnShowListener(x->dlg.getButton(-1).setOnClickListener(v->{try{
            long c=parseLong(cash.getText().toString()),d=parseLong(debt.getText().toString()),b=0;if(c<0||d<0)throw new IllegalArgumentException("المبالغ لا تقبل السالب");
            StringBuilder tx=new StringBuilder();for(EditText[] row:rows){String a=row[0].getText().toString().trim(),ref=row[1].getText().toString().trim();if(a.isEmpty()&&ref.isEmpty())continue;long n=parseLong(a);if(n<=0||ref.isEmpty())throw new IllegalArgumentException("كل تحويل يحتاج مبلغًا موجبًا ورقم عملية");b=exactAdd(b,n);if(tx.length()>0)tx.append("\n");tx.append(n).append(" | ").append(ref.replace("|","/"));}
            JSONObject rec=new JSONObject();rec.put("cash",String.valueOf(c));rec.put("debt",String.valueOf(d));rec.put("bank",String.valueOf(b));rec.put("bank_transfers",tx.toString());rec.put("bank_ref","");rec.put("notes",notes.getText().toString());store.put(day,"window",rec);updateStatus();dlg.dismiss();toast("تم حفظ تحويلات الشباك.");
        }catch(Exception e){toast("تعذر الحفظ: "+e.getMessage());}}));dlg.show();
    }
    private void addBankTransferRow(LinearLayout table,java.util.List<EditText[]> rows,String amount,String reference){
        LinearLayout row=new LinearLayout(this);row.setOrientation(0);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        EditText a=ruledCell(amount,"المبلغ",true),r=ruledCell(reference,"رقم العملية",false);
        for(EditText e:new EditText[]{a,r}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMargins(1,1,1,1);row.addView(e,lp);}table.addView(row);rows.add(new EditText[]{a,r});
    }

    private void openDistributionTable() {
        JSONObject saved=store.get(day,"distribution");ScrollView sc=new ScrollView(this);
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(8,8,8,12);sc.addView(box);
        addHomeNavigation(box);
        box.addView(text("كل عميل في صف مستقل. أدخل النقدي وبنكك ورقم العملية والديون وفرق السعر. العملاء الثابتون محفوظون للاستخدام المتكرر.",14));
        Button manage=button("إدارة العملاء الأساسيين");manage.setOnClickListener(v->startActivity(new Intent(MainActivity.this,PartyDirectoryActivity.class)));box.addView(manage);
        LinearLayout table=new LinearLayout(this);table.setOrientation(1);java.util.List<EditText[]> rows=new java.util.ArrayList<>();
        LinearLayout head=new LinearLayout(this);head.setOrientation(0);head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for(String title:new String[]{"العميل","العيش","نقدي","بنكك","رقم العملية","ديون","فرق السعر"}){TextView h=ruledHeading(title);head.addView(h,new LinearLayout.LayoutParams(0,-2,1f));}table.addView(head);
        String raw=normalizeRows(saved.optString("rows",""));for(String line:raw.split("\\r?\n")){if(line.trim().isEmpty())continue;String[] p=line.split("\\|",-1);
            if(p.length>=7){addDistributionTableRow(table,rows,p[0].trim(),p[1].trim(),p[2].trim(),p[3].trim(),p[4].trim(),p[5].trim(),p[6].trim());if(p.length>=8)try{rows.get(rows.size()-1)[0].setTag(Long.parseLong(p[7].trim()));}catch(Exception ignored){}}
            else if(p.length>=6)addDistributionTableRow(table,rows,p[0].trim(),p[1].trim(),p[2].trim(),p[4].trim(),"",p[3].trim(),p[5].trim());
            else if(p.length>=5)addDistributionTableRow(table,rows,p[0].trim(),p[1].trim(),p[2].trim(),"","",p[3].trim(),p[4].trim());
            else addDistributionTableRow(table,rows,p[0].trim(),"","","","","","");
        }
        if(rows.isEmpty())addDistributionTableRow(table,rows,"","","","","","","");box.addView(table);
        Button add=button("＋ إضافة عميل");add.setOnClickListener(v->addDistributionTableRow(table,rows,"","","","","","",""));box.addView(add);
        EditText notes=ruledCell(saved.optString("notes",""),"ملاحظات التوزيع",false);box.addView(notes);
        AlertDialog dlg=new LocalizedAlertDialogBuilder(this).setTitle("التوزيع — "+day).setView(sc).setNegativeButton("إلغاء",null).setPositiveButton("حفظ",null).create();
        dlg.setOnShowListener(x->dlg.getButton(-1).setOnClickListener(v->{try{
            StringBuilder out=new StringBuilder(),names=new StringBuilder();for(EditText[] row:rows){
                String customer=row[0].getText().toString().trim(),q=row[1].getText().toString().trim(),c=row[2].getText().toString().trim(),b=row[3].getText().toString().trim(),ref=row[4].getText().toString().trim(),d=row[5].getText().toString().trim(),f=row[6].getText().toString().trim();
                if(customer.isEmpty()&&q.isEmpty()&&c.isEmpty()&&b.isEmpty()&&ref.isEmpty()&&d.isEmpty()&&f.isEmpty())continue;if(customer.isEmpty())throw new IllegalArgumentException("اختر عميلاً مسجلاً من مؤشر البحث");long customerId=row[0].getTag() instanceof Number?((Number)row[0].getTag()).longValue():0;if(customerId<=0)throw new IllegalArgumentException("لا يمكن ترحيل حركة دون ربطها بعميل مسجل. افتح سجل العملاء ثم اختر العميل.");
                long nq=parseLong(q),nc=parseLong(c),nb=parseLong(b),nd=parseLong(d),nf=parseLong(f);if(nq<0||nc<0||nb<0||nd<0||nf<0)throw new IllegalArgumentException("لا تقبل القيم السالبة");if(nb>0&&ref.isEmpty())throw new IllegalArgumentException("رقم عملية بنكك مطلوب");if(nb==0&&!ref.isEmpty())throw new IllegalArgumentException("أدخل مبلغ بنكك مع رقم العملية");
                if(out.length()>0)out.append("\n");out.append(customer.replace("|","/")).append(" | ").append(nq).append(" | ").append(nc).append(" | ").append(nb).append(" | ").append(ref.replace("|","/")).append(" | ").append(nd).append(" | ").append(nf).append(" | ").append(customerId);if(names.length()>0)names.append("\n");names.append(customer);
            }
            JSONObject rec=new JSONObject();rec.put("rows",out.toString());rec.put("notes",notes.getText().toString());store.put(day,"distribution",rec);updateStatus();dlg.dismiss();toast("تم حفظ بيانات التوزيع.");
        }catch(Exception e){toast("تعذر حفظ التوزيع: "+e.getMessage());}}));dlg.show();
    }
    private void addDistributionTableRow(LinearLayout table,java.util.List<EditText[]> rows,String customer,String qty,String cash,String bank,String ref,String debt,String diff){
        LinearLayout row=new LinearLayout(this);row.setOrientation(0);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);EditText name=ruledCell(customer,"العميل",false);name.setFocusable(false);long knownCustomerId=PartyDirectory.findCustomerIdByName(store.getReadableDatabase(),customer);name.setTag(knownCustomerId);name.setOnClickListener(v->chooseRegularCustomer(name));
        EditText[] cells={name,ruledCell(qty,"العيش",true),ruledCell(cash,"نقدي",true),ruledCell(bank,"بنكك",true),ruledCell(ref,"رقم العملية",false),ruledCell(debt,"ديون",true),ruledCell(diff,"فرق السعر",true)};
        for(EditText e:cells){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMargins(1,1,1,1);row.addView(e,lp);}Button pick=button("بحث");pick.setTextSize(10);pick.setOnClickListener(v->chooseRegularCustomer(name));row.addView(pick,new LinearLayout.LayoutParams(72,-2));table.addView(row);rows.add(cells);
    }
    private JSONObject regularCustomers(){return store.getLatest(day,"customers");}
    private void chooseRegularCustomer(EditText target){
        PartyDirectory.showCustomerPicker(this,(id,name)->{target.setText(name);target.setTag(id);});
    }
    private void mergeRegularCustomers(String names){
        try{java.util.LinkedHashMap<String,String> all=new java.util.LinkedHashMap<>();for(String line:normalizeRows(regularCustomers().optString("rows","")).split("\\r?\n")){String[] p=line.split("\\|",-1);if(p.length>0&&!p[0].trim().isEmpty())all.put(p[0].trim(),p.length>1?p[1].trim():"عميل");}
            for(String n:names.split("\\r?\n"))if(!n.trim().isEmpty()&&!all.containsKey(n.trim()))all.put(n.trim(),"عميل");StringBuilder out=new StringBuilder();for(java.util.Map.Entry<String,String> e:all.entrySet()){if(out.length()>0)out.append("\n");out.append(e.getKey()).append(" | ").append(e.getValue());}JSONObject rec=new JSONObject();rec.put("rows",out.toString());store.put(day,"customers",rec);
        }catch(Exception e){android.util.Log.w("AlMizanBakery","Customer save failed",e);}
    }
    private void manageRegularCustomers(){startActivity(new Intent(MainActivity.this,PartyDirectoryActivity.class));}

    private void openCutsTable() {
        JSONObject saved=store.get(day,"cuts");
        ScrollView scroll=new ScrollView(this);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(8,8,8,12); scroll.addView(box);
        addHomeNavigation(box);
        box.addView(text("شغل اليوم — أدخل عدد جوالات الشغل، وعدد الأرغفة التي تساوي 1,000 جنيه. سجّل كل قطعية في صف مستقل؛ الإجمالي وقيمة الإنتاج يُحسبان تلقائيًا ويُحفظان مع التاريخ.",14));
        box.addView(text("عدد شغل اليوم (جوال دقيق)",15));
        EditText work=ruledCell(saved.optString("work_units",""),"عدد الجوالات",true);
        box.addView(work);
        box.addView(text("كم رغيفًا يساوي 1,000 جنيه؟ (يحدده المحاسب حسب سعر الفرن؛ مثل 3 أو 4 أو 5)",15));
        EditText perThousand=ruledCell(saved.optString("loaves_per_1000",""),"مثال: 3 أو 4 أو 5 أرغفة",true);
        box.addView(perThousand);
        LinearLayout table=new LinearLayout(this); table.setOrientation(LinearLayout.VERTICAL); table.setPadding(2,2,2,2); table.setBackground(rounded(Color.rgb(100,116,139),0));
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.HORIZONTAL); header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for(String title:new String[]{"ترقيم القطعيات","عدد الرغيف الناتج"}) { TextView h=ruledHeading(title); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f); lp.setMargins(1,1,1,1); header.addView(h,lp); }
        table.addView(header);
        java.util.List<EditText> loafCells=new java.util.ArrayList<>();
        String raw=normalizeRows(saved.optString("production_rows",""));
        int next=1;
        for(String line:raw.split("\\r?\n")) {
            if(line.trim().isEmpty()) continue;
            String[] p=line.split("\\|",-1);
            String loaf=p.length>1?p[1].trim():"";
            addCutRow(table,loafCells,next++,loaf);
        }
        if(loafCells.isEmpty()) addCutRow(table,loafCells,1,"");
        box.addView(table);
        TextView total=text("إجمالي الرغيف المنتج: 0 رغيف",16); total.setTypeface(null,1); box.addView(total);
        TextView amount=text("قيمة الإنتاج: أدخل سعر القطعيات",16); amount.setTypeface(null,1); box.addView(amount);
        Runnable recalc=()->{
            try {
                long sum=0L;
                for(EditText cell:loafCells) { String v=cell.getText().toString().trim(); if(!v.isEmpty()) sum=exactAdd(sum,parseLong(v)); }
                total.setText("إجمالي الرغيف المنتج من جميع القطعيات: "+fmt(sum)+" رغيف");
                String price=perThousand.getText().toString().trim();
                if(price.isEmpty()||parseLong(price)<=0) amount.setText("قيمة الإنتاج: أدخل عدد الأرغفة المقابل لـ 1,000 جنيه");
                else amount.setText("قيمة الإنتاج: "+fmt(BakeryMath.valueForLoaves(sum,parseLong(price)))+" جنيه");
            } catch(Exception ex) {
                total.setText("إجمالي الرغيف المنتج: راجع الأرقام");
                amount.setText("قيمة الإنتاج: راجع الأرقام المدخلة");
            }
        };
        android.text.TextWatcher watcher=new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){recalc.run();}
            public void afterTextChanged(android.text.Editable e){}
        };
        perThousand.addTextChangedListener(watcher);
        for(EditText cell:loafCells) cell.addTextChangedListener(watcher);
        Button add=button("＋ إضافة قطعية");
        add.setOnClickListener(v->{
            addCutRow(table,loafCells,loafCells.size()+1,"");
            loafCells.get(loafCells.size()-1).addTextChangedListener(watcher);
            recalc.run();
        });
        box.addView(add);
        recalc.run();
        EditText notes=ruledCell(saved.optString("notes",""),"ملاحظات شغل اليوم (اختياري)",false);
        box.addView(text("ملاحظات شغل اليوم",14)); box.addView(notes);
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("🥖 شغل اليوم والقطعيات — "+day).setView(scroll)
            .setNegativeButton("إلغاء",null).setNeutralButton("🖨️ طباعة البيانات",null).setPositiveButton("حفظ شغل اليوم",null).create();
        dialog.setOnShowListener(ignored->{
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                try {
                    long units=parseLong(work.getText().toString());
                    long price=parseLong(perThousand.getText().toString());
                    if(units<0) throw new IllegalArgumentException("عدد شغل اليوم لا يقبل قيمة سالبة.");
                    if(price<=0) throw new IllegalArgumentException("أدخل عدد الأرغفة التي تساوي 1,000 جنيه.");
                    StringBuilder rows=new StringBuilder(); long sum=0L; int used=0;
                    for(EditText cell:loafCells) {
                        String value=cell.getText().toString().trim();
                        if(value.isEmpty()) continue;
                        long count=parseLong(value);
                        if(count<0) throw new IllegalArgumentException("عدد الأرغفة لا يقبل قيمة سالبة.");
                        if(rows.length()>0) rows.append("\n");
                        rows.append(++used).append(" | ").append(count);
                        sum=exactAdd(sum,count);
                    }
                    if(used==0) throw new IllegalArgumentException("أدخل عدد الأرغفة في قطعية واحدة على الأقل.");
                    JSONObject record=new JSONObject();
                    record.put("work_units",String.valueOf(units));
                    record.put("production_rows",rows.toString());
                    record.put("loaves_per_1000",String.valueOf(price));
                    record.put("total_loaves",String.valueOf(sum));
                    record.put("production_value",String.valueOf(BakeryMath.valueForLoaves(sum,price)));
                    record.put("notes",notes.getText().toString().trim());
                    try {
                        store.saveCutsWithInventory(day,record,units);
                        updateStatus(); dialog.dismiss();
                        toast("تم حفظ شغل اليوم والقطعيات وتحديث المخزون والتكلفة. إجمالي الإنتاج "+fmt(sum)+" رغيف، وقيمته "+fmt(BakeryMath.valueForLoaves(sum,price))+" جنيه.");
                    } catch(Exception inventoryError) {
                        record.put("inventory_pending", true);
                        record.put("inventory_pending_reason", String.valueOf(inventoryError.getMessage()));
                        store.saveCutsDraft(day,record);
                        updateStatus(); dialog.dismiss();
                        toast("حُفظت بيانات الإنتاج والسعر كمسودة، لكن لم يُرحّل المخزون أو التكلفة: "+inventoryError.getMessage()+"؛ راجع رصيد الصنف ووحدته ثم أعد الحفظ.");
                    }
                } catch(Exception ex) { toast("تعذر حفظ بيانات شغل اليوم: "+ex.getMessage()); }
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
                StringBuilder report=new StringBuilder("التاريخ: ").append(day).append("\nاسم المنشأة: ").append(businessName()).append("\n");
                report.append("عدد جوالات الدقيق: ").append(work.getText()).append("\nعدد الأرغفة لكل 1,000 جنيه: ").append(perThousand.getText()).append("\n");
                for(int i=0;i<loafCells.size();i++) report.append("القطعية ").append(i+1).append(": ").append(loafCells.get(i).getText()).append(" رغيف\n");
                report.append("ملاحظات: ").append(notes.getText());
                printText("شغل اليوم - "+day,report.toString());
            });
        });
        dialog.show();
    }

    private void addCutRow(LinearLayout table, java.util.List<EditText> cells, int number, String loaves) {
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView index=ruledHeading(String.valueOf(number));
        EditText count=ruledCell(loaves,"عدد الأرغفة",true);
        LinearLayout.LayoutParams lp1=new LinearLayout.LayoutParams(0,-2,1f); lp1.setMargins(1,1,1,1);
        LinearLayout.LayoutParams lp2=new LinearLayout.LayoutParams(0,-2,1f); lp2.setMargins(1,1,1,1);
        row.addView(index,lp1); row.addView(count,lp2); table.addView(row,new LinearLayout.LayoutParams(-1,-2)); cells.add(count);
    }

    private void openModule(String module) {
        if (module.equals("cuts")) { openCutsTable(); return; }
        if (module.equals("distribution")) { openDistributionTable(); return; }
        if (module.equals("workers")) { openWorkersTable(); return; }
        if (module.equals("window")) { openWindowTable(); return; }
        if (module.equals("stock")) { openStockTable(); return; }
        Field[] fields = schema(module);
        JSONObject saved = store.get(day,module);
        if (module.equals("stock")) {
            JSONObject currentStock = store.get(day,"stock");
            if (currentStock.length() == 0) {
                JSONObject previous = store.getLatest(day,"stock");
                if (previous.length() > 0) saved = previous;
            }
            try {
                if (saved.optString("items_rows","").trim().isEmpty())
                    saved.put("items_rows", legacyStockRows(saved));
                long flourQty = stockFlourQuantity(saved);
                long appliedUsage = currentStock.length() > 0 ? store.usageForDate(day) : 0L;
                if (appliedUsage > 0) flourQty = exactAdd(flourQty, appliedUsage);
                saved.put("flour", String.valueOf(flourQty));
                saved.put("items_rows", setStockFlourQuantity(saved.optString("items_rows",""), flourQty));
            } catch (Exception ex) {
                toast("تعذر تجهيز سجل المخزن للتحرير. لا تحفظ التغييرات حتى مراجعة البيانات.");
            }
        }
        if (module.equals("costing") && val("cuts","work_units") > 0) {
            try { saved.put("flour_bags", String.valueOf(val("cuts","work_units"))); } catch(Exception ignored) {}
        }
        ScrollView sc = new ScrollView(this); LinearLayout box = new LinearLayout(this);
        box.setPadding(14,8,14,12); box.setOrientation(LinearLayout.VERTICAL); sc.addView(box);
        addHomeNavigation(box);
        final java.util.Map<String,EditText> inputs = new java.util.LinkedHashMap<>();
        for(Field field:fields) {
            box.addView(text(field.label,15));
            EditText e = new EditText(this); e.setTextSize(16); e.setHint(field.hint); e.setPadding(12,10,12,10);
            GradientDrawable inputBorder = rounded(Color.WHITE,8);
            inputBorder.setStroke(Math.max(1,(int)(1f*getResources().getDisplayMetrics().density)),Color.rgb(177,188,201));
            e.setBackground(inputBorder);
            LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(-1,-2);
            inputLp.setMargins(0,2,0,10);
            e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            if(field.numeric) { e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED); e.setSingleLine(true); }
            else { e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE); e.setMinLines(field.key.equals("items_rows")?8:field.key.equals("production_rows")?5:field.key.equals("rows")?4:1); e.setGravity(Gravity.TOP|Gravity.START); }
            if (module.equals("costing") && field.key.equals("flour_bags")) { e.setEnabled(false); e.setAlpha(0.75f); }
            e.setText(saved.optString(field.key,"")); inputs.put(field.key,e); box.addView(e,inputLp);
        }
        new LocalizedAlertDialogBuilder(this).setTitle(titleFor(module)+" — "+day).setView(sc)
            .setNegativeButton("إلغاء",null).setNeutralButton("مسح خانات هذا القسم",(d,w)->{
                new LocalizedAlertDialogBuilder(this).setMessage("هل تريد مسح بيانات هذا القسم لهذا التاريخ؟").setNegativeButton("لا",null)
                    .setPositiveButton("نعم، امسح القسم",(dd,ww)->{
                        if ((module.equals("stock") || module.equals("cuts")) && store.hasFutureStockAfter(day)) {
                            toast("لا يمكن تعديل أو مسح مخزون/شغل يوم سابق بعد تسجيل أرصدة لأيام لاحقة؛ راجع الأيام اللاحقة يدويًا قبل التصحيح.");
                            return;
                        }
                        if (module.equals("stock") && store.usageForDate(day) > 0) {
                            toast("لا يمكن مسح المخزن بعد خصم شغل اليوم. امسح شغل اليوم أولًا لإرجاع الرصيد بأمان.");
                            return;
                        }
                        try {
                            if (module.equals("cuts")) store.deleteCutsWithInventory(day);
                            else store.delete(day,module);
                            updateStatus();
                            toast("تم مسح القسم المحدد لهذا التاريخ فقط");
                        } catch (Exception ex) {
                            toast("لم يتم المسح؛ تعذر إرجاع المخزون بأمان. بياناتك محفوظة، أرسل التقرير للدعم.");
                            android.util.Log.e("AlMizanBakery", "Safe section deletion failed", ex);
                        }
                    }).show();
            }).setPositiveButton("حفظ بيانات القسم",(d,w)->{
                try {
                    JSONObject record=new JSONObject();
                    for(Field field:fields) {
                        String val=inputs.get(field.key).getText().toString().trim();
                        if(field.numeric && !val.isEmpty()) {
                            long n=parseLong(val);
                            if(n<0) throw new IllegalArgumentException("لا تُقبل الكميات أو المبالغ السالبة في هذا الحقل: "+field.label);
                        }
                        record.put(field.key,val);
                    }
                    if (module.equals("stock")) {
                        validateStockRows(record.optString("items_rows",""));
                        record.put("flour", String.valueOf(stockFlourQuantity(record)));
                        store.saveStockWithInventory(day, record);
                        updateStatus();
                        toast("حُفظ جدول المخزون. راجع الكميات وأسعار الوحدات.");
                    } else if (module.equals("cuts")) {
                        long newWork = parseLong(record.optString("work_units","0"));
                        store.saveCutsWithInventory(day, record, newWork);
                        updateStatus();
                        toast("حُفظ شغل اليوم. تم تحديث رصيد الدقيق والتكلفة تلقائيًا.");
                    } else {
                        store.put(day,module,record); updateStatus(); toast("حُفظ "+titleFor(module)+" بتاريخ "+day);
                    }
                } catch(Exception ex) { toast("لم تُحفظ البيانات: "+ex.getMessage()); }
            }).show();
    }

    private long parseLong(String value) {
        if (value == null) return 0L;
        StringBuilder normalized=new StringBuilder();
        for(int i=0;i<value.length();i++) {
            char ch=value.charAt(i);
            int digit=Character.digit(ch,10);
            if(digit>=0) normalized.append((char)('0'+digit));
            else if(ch==',' || ch=='٬' || ch=='\u00A0' || ch=='\u202F' || Character.isWhitespace(ch)) {
                // Accept common thousands separators and spaces used by Arabic keyboards.
            } else if(ch=='٫') {
                // Arabic decimal separator: preserve decimal semantics; integer fields reject non-zero fractions below.
                normalized.append('.');
            } else {
                normalized.append(ch);
            }
        }
        String s=normalized.toString().trim();
        if(s.isEmpty()) return 0L;
        try {
            return new BigDecimal(s).setScale(0,RoundingMode.UNNECESSARY).longValueExact();
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("القيمة «"+value+"» ليست رقمًا صحيحًا. استخدم الأرقام دون رموز أو فواصل عشرية.",ex);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("القيمة «"+value+"» تحتوي كسرًا عشريًا أو تتجاوز الحد الرقمي المسموح.",ex);
        }
    }
    private JSONObject record(String module) { return store.get(day,module); }
    private long val(String module,String key) {
        try { return Math.max(0,parseLong(record(module).optString(key,"0"))); } catch(Exception e) { return 0; }
    }
    private static class Totals { long cash,debt,bank,diff,qty,amount; int badRows; }
    private Totals rowTotals(String module,String key,int columns) {
        Totals out=new Totals(); String raw=normalizeRows(record(module).optString(key,""));
        if(raw.trim().isEmpty()) return out;
        String[] lines=raw.split("\\r?\n");
        for(String line:lines) {
            if(line.trim().isEmpty()) continue;
            String[] p=line.split("\\|",-1);
            if(p.length<columns) { out.badRows++; continue; }
            try {
                if(module.equals("workers")) {
                    long count=parseLong(p[2]), rate=parseLong(p[3]);
                    if(count<0||rate<0) throw new IllegalArgumentException();
                    out.amount=exactAdd(out.amount,exactMultiply(count,rate));
                } else if(module.equals("distribution")) {
                    long qty=parseLong(p[1]);
                    if(qty<0) throw new IllegalArgumentException();
                    if(p.length>=7) {
                        long cash=parseLong(p[2]),bank=parseLong(p[3]),debt=parseLong(p[5]),diff=parseLong(p[6]);
                        if(cash<0||bank<0||debt<0||diff<0||(bank>0&&p[4].trim().isEmpty()))throw new IllegalArgumentException();
                        out.cash=exactAdd(out.cash,cash);out.bank=exactAdd(out.bank,bank);out.debt=exactAdd(out.debt,debt);out.diff=exactAdd(out.diff,diff);
                    } else if(p.length>=6) {
                        long cash=parseLong(p[2]),debt=parseLong(p[3]),bank=parseLong(p[4]),diff=parseLong(p[5]);
                        if(cash<0||debt<0||bank<0||diff<0)throw new IllegalArgumentException();
                        out.cash=exactAdd(out.cash,cash);out.debt=exactAdd(out.debt,debt);out.bank=exactAdd(out.bank,bank);out.diff=exactAdd(out.diff,diff);
                    } else if(p.length>=5) {
                        long cash=parseLong(p[2]),debt=parseLong(p[3]),diff=parseLong(p[4]);
                        if(cash<0||debt<0||diff<0)throw new IllegalArgumentException();
                        out.cash=exactAdd(out.cash,cash);out.debt=exactAdd(out.debt,debt);out.diff=exactAdd(out.diff,diff);
                    } else {
                        long price=parseLong(p[2]), diff=parseLong(p[3]);
                        if(price<0||diff<0) throw new IllegalArgumentException();
                        out.debt=exactAdd(out.debt,price); out.diff=exactAdd(out.diff,diff);
                    }
                    out.qty=exactAdd(out.qty,qty);
                } else {
                    long amount=parseLong(p[1]); if(amount<0) throw new IllegalArgumentException();
                    out.amount=exactAdd(out.amount,amount);
                }
            } catch(Exception ex) { out.badRows++; }
        }
        return out;
    }
    private String legacyStockRows(JSONObject stock) {
        StringBuilder rows = new StringBuilder();
        String[][] items = {{"دقيق","flour","جوال","1"},{"ملح","salt","كيلو","0"},{"خميرة","yeast","باكو","0"},{"زيت","oil","رطل","0"},{"أكياس","bags","لفة","0"},{"جاز","diesel","جالون","0"},{"غاز","gas","أسطوانة","0"},{"حطب","wood","قنطار","0"}};
        for (String[] item : items) {
            String qty = stock.optString(item[1],"0").trim();
            if (qty.isEmpty()) qty = "0";
            if (rows.length()>0) rows.append("\n");
            rows.append(item[0]).append(" | ").append(qty).append(" ").append(item[2]).append(" | ").append(item[3]).append(" | 0");
        }
        return rows.toString();
    }
    private void validateStockRows(String raw) {
        if (raw.trim().isEmpty()) throw new IllegalArgumentException("أدخل أصناف المخزن أولًا.");
        boolean flourFound=false;
        for (String line : normalizeRows(raw).split("\\r?\n")) {
            if (line.trim().isEmpty()) continue;
            String[] p=line.split("\\|",-1);
            if (p.length<4 || p[0].trim().isEmpty() || p[1].trim().isEmpty() || p[2].trim().isEmpty() || p[3].trim().isEmpty())
                throw new IllegalArgumentException("كل سطر: الصنف | الرصيد والوحدة | الاستهلاك مع جوال واحد | سعر وحدة الاستهلاك");
            String[] q=p[1].trim().split("\\s+");
            int priceScale=BakeryStockCost.minorUnits(store.getReadableDatabase(),BakeryStockCost.baseCurrency(store.getReadableDatabase()));
            long qty=parseLong(q[0]), used=parseLong(p[2].trim()), priceMinor=LocalizedNumberParser.parseScaled(p[3].trim(),priceScale);
            if(qty<0 || used<0 || priceMinor<0) throw new IllegalArgumentException("الرصيد والاستهلاك والسعر لا تقبل القيم السالبة");
            if((p[0].trim().contains("دقيق") || p[0].trim().equalsIgnoreCase("flour")) && used!=1)
                throw new IllegalArgumentException("استهلاك الدقيق الافتراضي جوال واحد لكل جوال شغل.");
            if(p[0].trim().contains("دقيق") || p[0].trim().equalsIgnoreCase("flour")) flourFound=true;
        }
        if(!flourFound) throw new IllegalArgumentException("أضف صنف الدقيق إلى المخزن لأن شغل اليوم يخصم من رصيده");
    }
    private long stockFlourQuantity(JSONObject stock) {
        String rows=stock.optString("items_rows","").trim();
        if(!rows.isEmpty()) {
            for(String line:normalizeRows(rows).split("\\r?\n")) {
                String[] p=line.split("\\|",-1);
                if(p.length>=2 && (p[0].trim().contains("دقيق") || p[0].trim().equalsIgnoreCase("flour"))) {
                    String[] q=p[1].trim().split("\\s+");
                    return parseLong(q[0]);
                }
            }
        }
        return Math.max(0L,parseLong(stock.optString("flour","0")));
    }
    private String setStockFlourQuantity(String raw,long quantity) {
        return BakeryStockRows.setFlourQuantity(raw,quantity);
    }

    private long stockFlourValue() {
        JSONObject stock = store.get(day, "stock");
        if (stock.length() == 0) stock = store.getLatest(day, "stock");
        try { return Math.max(0L, parseLong(stock.optString("flour", "0"))); }
        catch (Exception ignored) { return 0L; }
    }

    private long productionLoaves() {
        String rows=record("cuts").optString("production_rows","").trim();
        if(!rows.isEmpty()) {
            long total=0L;
            for(String line:normalizeRows(rows).split("\\r?\n")) {
                if(line.trim().isEmpty()) continue;
                String[] p=line.split("\\|",-1);
                if(p.length<2) throw new IllegalArgumentException("اكتب رقم الجوال | عدد الأرغفة");
                long number=parseLong(p[0].trim()), loaves=parseLong(p[1].trim());
                if(number<1 || loaves<0) throw new IllegalArgumentException("راجع رقم الجوال وعدد الأرغفة");
                total=exactAdd(total,loaves);
            }
            return total;
        }
        // Current bakery workflow records actual loaf counts by dynamic cut rows.
        // Prefer the saved total for records that have no row payload (legacy/imported data);
        // never infer production from a fixed cut count or a flour-bag multiplier.
        long savedTotal = val("cuts", "total_loaves");
        if (savedTotal > 0L) return savedTotal;
        return 0L;
    }
    private long valueForLoaves(long loaves) {
        long perThousand=val("cuts","loaves_per_1000");
        if(perThousand<=0) return 0;
        return BakeryMath.valueForLoaves(loaves,perThousand);
    }
    private long wages() { return rowTotals("workers","rows",4).amount; }
    private long otherExpenses() { return rowTotals("expenses","rows",2).amount; }
    private long expenseTotal() { return exactAdd(exactAdd(val("expenses","meals"),val("expenses","maintenance")),exactAdd(val("expenses","purchases"),otherExpenses())); }
    private long spoilageValue() { return valueForLoaves(val("spoilage","loaves")); }
    private Totals distribution() { return rowTotals("distribution","rows",4); }
    private long productionValue() { return valueForLoaves(productionLoaves()); }

    // Profit uses actual recorded sales collections/receivables, not theoretical production value.
    // Stock purchase prices are stored separately from consumption costs to avoid mixing units.
    private long salesRevenue() {
        return exactAdd(exactAdd(cashTotal(), debtTotal()), bankTotal());
    }

    // Spoilage is valued at estimated production cost per loaf, never at selling price.
    private long spoilageCost() {
        long produced = productionLoaves();
        if (produced <= 0) return 0L;
        long spoiled = val("spoilage", "loaves");
        if (spoiled < 0 || spoiled > produced)
            throw new IllegalArgumentException("عدد التالف لا يجوز أن يتجاوز الإنتاج");
        return java.math.BigDecimal.valueOf(costingTotal())
            .multiply(java.math.BigDecimal.valueOf(spoiled))
            .divide(java.math.BigDecimal.valueOf(produced), 0, java.math.RoundingMode.HALF_UP)
            .longValueExact();
    }

    private long stockUnitPriceTotal() {
        JSONObject stock=store.get(day,"stock");
        if(stock.length()==0) stock=store.getLatest(day,"stock");
        String rows=stock.optString("items_rows","").trim();
        if(rows.isEmpty()) return 0L;
        long total=0L;
        for(String line:normalizeRows(rows).split("\\r?\n")) {
            if(line.trim().isEmpty()) continue;
            String[] p=line.split("\\|",-1);
            if(p.length<3) throw new IllegalArgumentException("راجع جدول المخزن: الصنف | الكمية والوحدة | سعر الوحدة");
            long price=parseLong(p[2].trim());
            if(price<0) throw new IllegalArgumentException("سعر الوحدة لا يمكن أن يكون سالبًا");
            total=exactAdd(total,price);
        }
        return total;
    }

    private long costingTotal() {
        long workUnits=val("cuts","work_units");
        JSONObject stock=store.get(day,"stock");
        if(stock.length()==0) stock=store.getLatest(day,"stock");
        String raw=stock.optString("items_rows","");
        if(raw.trim().isEmpty()) raw=legacyStockRows(stock);
        SQLiteDatabase stockDb=store.getReadableDatabase();
        int scale=BakeryStockCost.minorUnits(stockDb,BakeryStockCost.baseCurrency(stockDb));
        long totalMinor=0L;
        for(String line:normalizeRows(raw).split("\\r?\\n")) {
            if(line.trim().isEmpty()) continue;
            String[] p=line.split("\\|",-1);
            if(p.length==3) p=new String[]{p[0],p[1],(p[0].trim().contains("دقيق")?"1":"0"),p[2]};
            if(p.length<4) continue;
            long consumption=parseLong(p[2].trim());
            long unitCostMinor=BakeryStockCost.unitCostMinor(stockDb,stock,p[0].trim(),p[3].trim());
            totalMinor=exactAdd(totalMinor,exactMultiply(exactMultiply(consumption,unitCostMinor),workUnits));
        }
        return java.math.BigDecimal.valueOf(totalMinor)
            .divide(new java.math.BigDecimal(java.math.BigInteger.TEN.pow(scale)),0,java.math.RoundingMode.HALF_UP)
            .longValueExact();
    }

    private long totalOperatingCost() {
        return BakeryMath.totalOperatingCost(costingTotal(),wages(),expenseTotal());
    }

    private void showCosting() {
        try {
            Totals dist=distribution();
            long windowCash=val("window","cash"), windowDebt=val("window","debt");
            long windowBank=exactSubtract(bankTotal(),dist.bank);
            long total=salesRevenue(), materialsCost=costingTotal(), labourCost=wages(), shopExpenses=expenseTotal();
            long cost=BakeryMath.totalOperatingCost(materialsCost,labourCost,shopExpenses);
            long margin=BakeryMath.salesLessOperatingCost(total,cost);
            String message="تقرير هامش الربح الحقيقي — "+day+
                "\n\nتحصيل الشباك"+
                "\nالنقدي: "+fmt(windowCash)+" جنيه"+
                "\nبنكك: "+fmt(windowBank)+" جنيه"+
                "\nالديون: "+fmt(windowDebt)+" جنيه"+
                "\n\nتحصيل التوزيع"+
                "\nالنقدي: "+fmt(dist.cash)+" جنيه"+
                "\nبنكك: "+fmt(dist.bank)+" جنيه"+
                "\nالديون: "+fmt(dist.debt)+" جنيه"+
                "\n\nإجمالي البيع والتحصيل: "+fmt(total)+" جنيه"+
                "\n(-) المواد المستهلكة: "+fmt(materialsCost)+" جنيه"+
                "\n(-) أجور العمال: "+fmt(labourCost)+" جنيه"+
                "\n(-) منصرفات التشغيل: "+fmt(shopExpenses)+" جنيه"+
                "\n(-) إجمالي تكلفة التشغيل: "+fmt(cost)+" جنيه"+
                "\n\nهامش الربح الحقيقي: "+fmt(margin)+" جنيه"+
                "\n\nتشمل تكلفة التشغيل المواد المستهلكة وأجور العمال والمنصرفات المسجلة. لا تُكرر أي مادة في المنصرفات.";
            new LocalizedAlertDialogBuilder(this).setTitle("حساب التشغيل وهامش الربح — "+day).setMessage(message)
                .setNegativeButton("إغلاق",null)
                .setNeutralButton("تعديل بيانات التكلفة",(d,w)->openModule("costing"))
                .setPositiveButton("مشاركة التقرير",(d,w)->shareReport(message)).show();
        } catch(Exception ex) { toast("تعذر حساب هامش الربح. راجع التحصيل وكميات وأسعار مواد التشغيل وأجور العمال والمنصرفات."); }
    }

    private long cashTotal() { Totals d=distribution(); return exactAdd(val("window","cash"),d.cash); }
    private long debtTotal() { Totals d=distribution(); return exactAdd(val("window","debt"),d.debt); }
    private long bankTotal() {
        Totals d=distribution();JSONObject window=record("window");long windowBank=window.optLong("bank",0L);
        String raw=normalizeRows(window.optString("bank_transfers",""));
        if(!raw.trim().isEmpty()){windowBank=0L;for(String line:raw.split("\\r?\n")){if(line.trim().isEmpty())continue;String[] p=line.split("\\|",-1);if(p.length<2||p[1].trim().isEmpty())throw new IllegalArgumentException("رقم عملية بنكك غير مكتمل");long n=parseLong(p[0].trim());if(n<0)throw new IllegalArgumentException("مبلغ بنكك سالب");windowBank=exactAdd(windowBank,n);}}
        return exactAdd(windowBank,d.bank);
    }
    private long distributionDiff() { return distribution().diff; }
    private long accountedTotal() {
        return BakeryMath.accountedTotal(cashTotal(),debtTotal(),bankTotal(),distributionDiff(),wages(),expenseTotal(),spoilageValue());
    }
    private String fmt(long n) { return String.format(Locale.US,"%,d",n); }

    private void openBakeryLedger() {
        base("دفتر الأستاذ العام");
        content.addView(text("دفتر المخبز مستقل عن دفتر المصنع. كل تقرير هنا يُقرأ من القيود المرحلة فقط.",15));
        try {
            BakerySalesLedger.Totals daily=BakerySalesLedger.summarize(store.get(day,"window"),store.get(day,"distribution"));
            content.addView(text("مطابقة مبيعات اليوم — "+day+
                "\\nالشباك + التوزيع = إجمالي المبيعات"+
                "\\nالنقدية: "+fmt(daily.cash)+" ج"+
                "\\nبنكك: "+fmt(daily.bank)+" ج"+
                "\\nالديون: "+fmt(daily.receivable)+" ج"+
                "\\nإجمالي المبيعات: "+fmt(daily.revenue)+" ج",15));
        } catch(Exception ex) {
            content.addView(text("تعذر مطابقة مبيعات اليوم. راجع بيانات الشباك والتوزيع: "+ex.getMessage(),14));
        }
        content.addView(actionButton("إدارة الفترات المالية",this::showBakeryPeriods));
        content.addView(actionButton("ميزان المراجعة حتى تاريخ اليوم المختار",this::showBakeryTrialBalance));
        content.addView(actionButton("قائمة الدخل للفترة",this::showBakeryIncomeStatement));
    }

    private void showBakeryPeriods() {
        base("الفترات المالية");
        StringBuilder report=new StringBuilder();
        Cursor c=store.getReadableDatabase().rawQuery("SELECT period_code,start_date,end_date,status FROM financial_periods ORDER BY start_date DESC",null);
        try {
            while(c.moveToNext())report.append(c.getString(0)).append(" | ").append(c.getString(1)).append(" → ").append(c.getString(2)).append(" | ").append(c.getString(3)).append("\n");
        } finally {c.close();}
        content.addView(text(report.length()==0?"لا توجد فترات مالية مسجلة.":"الفترات المسجلة\n"+report,14));
        content.addView(actionButton("فتح فترة مالية",this::openBakeryPeriodDialog));
        content.addView(actionButton("إقفال فترة مالية",this::closeBakeryPeriodDialog));
    }

    private void openBakeryPeriodDialog() {
        int year=Calendar.getInstance().get(Calendar.YEAR);
        EditText code=new EditText(this);code.setSingleLine(true);code.setHint("رمز الفترة — FY-"+year);code.setText("FY-"+year);
        EditText start=new EditText(this);start.setSingleLine(true);start.setHint("تاريخ البداية YYYY-MM-DD");start.setText(String.format(Locale.US,"%04d-01-01",year));
        EditText end=new EditText(this);end.setSingleLine(true);end.setHint("تاريخ النهاية YYYY-MM-DD");end.setText(String.format(Locale.US,"%04d-12-31",year));
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(20,8,20,4);
        fields.addView(code);fields.addView(start);fields.addView(end);
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("فتح فترة مالية").setView(fields)
            .setNegativeButton("إلغاء",null).setPositiveButton("فتح",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn->{
            try {
                FinancialPeriodService.openAuthorized(store.getWritableDatabase(),code.getText().toString().trim(),
                    start.getText().toString().trim(),end.getText().toString().trim(),
                    EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                dialog.dismiss();toast("تم فتح الفترة المالية");showBakeryPeriods();
            } catch(Exception ex){toast("تعذر فتح الفترة: "+ex.getMessage());}
        }));
        dialog.show();
    }

    private void closeBakeryPeriodDialog() {
        EditText code=new EditText(this);code.setSingleLine(true);code.setHint("رمز الفترة المطلوب إقفالها");
        LinearLayout fields=new LinearLayout(this);fields.setPadding(20,8,20,4);fields.addView(code);
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("إقفال فترة مالية").setView(fields)
            .setNegativeButton("إلغاء",null).setPositiveButton("إقفال",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn->{
            try {
                FinancialPeriodService.closeAuthorized(store.getWritableDatabase(),code.getText().toString().trim(),
                    EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                dialog.dismiss();toast("تم إقفال الفترة. لن تُقبل قيود جديدة بتاريخ داخلها.");showBakeryPeriods();
            } catch(Exception ex){toast("تعذر إقفال الفترة: "+ex.getMessage());}
        }));
        dialog.show();
    }

    private void showBakeryTrialBalance() {
        try {
            GeneralLedgerReports.TrialBalance report=GeneralLedgerReports.trialBalance(store.getReadableDatabase(),
                "0001-01-01",day,EnterpriseSession.requireBranchCode());
            StringBuilder out=new StringBuilder("ميزان المراجعة حتى ").append(day).append("\n\n");
            for(GeneralLedgerReports.Line line:report.lines) {
                if(line.debitMinor==0&&line.creditMinor==0)continue;
                out.append(line.code).append(" — ").append(line.nameAr).append("\nمدين: ").append(fmt(line.debitMinor))
                    .append(" | دائن: ").append(fmt(line.creditMinor)).append("\n");
            }
            out.append("\nإجمالي المدين: ").append(fmt(report.debitMinor)).append("\nإجمالي الدائن: ").append(fmt(report.creditMinor))
                .append("\n").append(report.isBalanced()?"الميزان متوازن":"الميزان غير متوازن");
            new LocalizedAlertDialogBuilder(this).setTitle("ميزان المراجعة").setMessage(out.toString()).setPositiveButton("إغلاق",null).show();
        } catch(Exception ex){toast("تعذر إعداد ميزان المراجعة: "+ex.getMessage());}
    }

    private void showBakeryIncomeStatement() {
        int year=Calendar.getInstance().get(Calendar.YEAR);
        EditText from=new EditText(this);from.setSingleLine(true);from.setHint("من تاريخ YYYY-MM-DD");from.setText(String.format(Locale.US,"%04d-01-01",year));
        EditText to=new EditText(this);to.setSingleLine(true);to.setHint("إلى تاريخ YYYY-MM-DD");to.setText(day);
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(20,8,20,4);fields.addView(from);fields.addView(to);
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("قائمة الدخل").setView(fields)
            .setNegativeButton("إلغاء",null).setPositiveButton("عرض",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn->{
            try {
                GeneralLedgerReports.IncomeStatement report=GeneralLedgerReports.incomeStatementSummary(store.getReadableDatabase(),
                    from.getText().toString().trim(),to.getText().toString().trim(),EnterpriseSession.requireBranchCode());
                StringBuilder out=new StringBuilder("الإيرادات: ").append(fmt(report.revenueMinor))
                    .append("\nالمصروفات: ").append(fmt(report.expenseMinor))
                    .append("\nصافي الربح: ").append(fmt(report.netProfitMinor)).append("\n\n");
                for(GeneralLedgerReports.Line line:report.lines)if(line.debitMinor!=0||line.creditMinor!=0)
                    out.append(line.code).append(" — ").append(line.nameAr).append(": مدين ").append(fmt(line.debitMinor))
                        .append(" / دائن ").append(fmt(line.creditMinor)).append("\n");
                dialog.dismiss();new LocalizedAlertDialogBuilder(this).setTitle("نتيجة قائمة الدخل").setMessage(out.toString()).setPositiveButton("إغلاق",null).show();
            } catch(Exception ex){toast("تعذر إعداد قائمة الدخل: "+ex.getMessage());}
        }));
        dialog.show();
    }

    private void showAccounts() {
        try {
            long loaves=productionLoaves(), expected=productionValue(), actual=accountedTotal(), difference=exactSubtract(expected,actual);
            Totals dist=distribution(); int bad=rowTotals("workers","rows",4).badRows+dist.badRows+rowTotals("expenses","rows",2).badRows;
            boolean priceConfigured=val("cuts","loaves_per_1000")>0;
            boolean reconciliationValid=BakeryMath.isReconciliationValid(difference,bad,priceConfigured);
            String status=!priceConfigured?"غير مكتمل — أدخل عدد الأرغفة المقابل لـ 1,000 جنيه":bad>0?"غير مكتمل — توجد سطور غير صالحة":difference==0?"متوازن حسابيًا":difference>0?"عجز غير مفسر":"زيادة غير مفسرة";
            String message="تاريخ الدفتر: "+day+
                "\n\nالعيش المنتج: "+fmt(loaves)+" رغيف"+
                "\nقيمة القطعيات حسب السعر المدخل: "+fmt(expected)+" جنيه"+
                "\nالكاش (الشباك والتوزيع): "+fmt(cashTotal())+" جنيه"+
                "\nالديون المستحقة: "+fmt(debtTotal())+" جنيه"+
                "\nالتحويلات البنكية: "+fmt(bankTotal())+" جنيه"+
                "\nكمية التوزيع المسجلة: "+fmt(dist.qty)+" رغيف"+
                "\nفرق السعر: "+fmt(distributionDiff())+" جنيه"+
                "\nيومية العمال المحسوبة من السطور: "+fmt(wages())+" جنيه"+
                "\nمنصرفات المحل: "+fmt(expenseTotal())+" جنيه"+
                "\nقيمة التالف: "+fmt(spoilageValue())+" جنيه"+
                "\nتكلفة المواد المستهلكة: "+fmt(costingTotal())+" جنيه"+
                "\nإجمالي تكلفة التشغيل (مواد + أجور + منصرفات): "+fmt(totalOperatingCost())+" جنيه"+
                "\nهامش الربح الحقيقي (التحصيل ناقص كل تكلفة التشغيل): "+fmt(BakeryMath.salesLessOperatingCost(salesRevenue(),totalOperatingCost()))+" جنيه"+
                "\n\nإجمالي البنود المسجلة: "+fmt(actual)+" جنيه"+
                "\nفرق التسوية (المطلوب صفر): "+fmt(difference)+" جنيه"+
                "\nالنتيجة: "+status+
                (bad>0?"\n\n⚠ توجد "+bad+" سطور غير مكتملة أو غير رقمية. راجع صيغة السطور.":"")+
                (val("cuts","loaves_per_1000")<=0?"\n⚠ أدخل عدد العيش المقابل لـ 1,000 جنيه في القطعيات.":"");
            AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle("🧮 المحاسب والحساب — "+day).setMessage(message)
                .setNegativeButton("الرئيسية",(d,w)->buildHome()).setNeutralButton("مشاركة التقرير",(d,w)->shareReport(message))
                .setPositiveButton("حفظ التقرير", null).create();
            dialog.setOnShowListener(v -> {
                Button save=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                save.setEnabled(reconciliationValid);
                save.setText(reconciliationValid?"حفظ التقرير":"أكمل البيانات أولًا");
                save.setOnClickListener(btn -> {
                    if(!reconciliationValid) { toast("لا يمكن اعتماد التسوية قبل اكتمال البيانات وتطابق الطرفين."); return; }
                    store.put(day,"accounting",jsonSummary(message));
                    toast("تم حفظ ملخص التسوية المتوازنة لهذا التاريخ");
                    dialog.dismiss();
                });
            });
            dialog.show();
        } catch(Exception ex) { toast("تعذر إتمام الحساب بسبب رقم كبير جدًا أو بيانات غير صحيحة. راجع المدخلات."); }
    }
    private JSONObject jsonSummary(String message) { JSONObject j=new JSONObject(); try{j.put("summary",message);j.put("saved_at",System.currentTimeMillis());}catch(Exception ignored){} return j; }
    private void shareReport(String report) {
        Intent i=new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_SUBJECT,"تسوية المخبز "+day); i.putExtra(Intent.EXTRA_TEXT,report);
        startActivity(Intent.createChooser(i,"مشاركة تسوية المخبز"));
    }
    private void updateStatus() {
        if(statusLabel==null) return;
        boolean has=store.has(day);
        statusLabel.setText(has?"حالة "+day+": توجد بيانات محفوظة على هذا الهاتف. افتح المحاسب والحساب للمراجعة.":"حالة "+day+": لم تُحفظ بيانات لهذا التاريخ بعد.");
        updateDashboardMetrics();
    }

    private void updateDashboardMetrics() {
        if (flourMetric == null) return;
        flourMetric.setText(fmt(stockFlourValue()) + " جوال");
        if (workMetric != null) workMetric.setText(fmt(val("cuts","work_units")) + " جوال");
        try {
            long production = productionValue();
            long margin = BakeryMath.salesLessOperatingCost(salesRevenue(), costingTotal());
            if (productionMetric != null) productionMetric.setText(fmt(production) + " ج");
            if (marginMetric != null) marginMetric.setText(fmt(margin) + " ج");
        } catch (Exception ex) {
            if (productionMetric != null) productionMetric.setText("راجع البيانات");
            if (marginMetric != null) marginMetric.setText("راجع البيانات");
        }
    }


    private interface BackupPasswordCallback { void onPassword(char[] password); }

    private void backupRestoreMenu() {
        String[] actions={"تصدير نسخة المخبز المشفرة","تصدير نسخة المصنع المشفرة","استعادة نسخة"};
        new LocalizedAlertDialogBuilder(this).setTitle("نسخ احتياطي مستقل")
            .setMessage("كل نسخة تخص نظاماً واحداً فقط. استعادة نسخة المخبز لا تغير المصنع، واستعادة نسخة المصنع لا تغير المخبز.")
            .setItems(actions,(dialog,which)->{
                if(which==0)startBackupExport("bakery");
                else if(which==1)startBackupExport("factory");
                else startBackupImport();
            }).setNegativeButton("إغلاق",null).show();
    }

    private void startBackupExport(String system){
        pendingBackupExportSystem=system;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/octet-stream");
        String stamp=new SimpleDateFormat("yyyyMMdd-HHmm",Locale.US).format(new Date());
        i.putExtra(Intent.EXTRA_TITLE,"almizan-"+system+"-"+stamp+".mizanbak");
        try{startActivityForResult(i,REQUEST_EXPORT_BACKUP);}catch(Exception ex){toast("تعذر فتح اختيار مكان حفظ النسخة");}
    }

    private void startBackupImport(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
        try{startActivityForResult(i,REQUEST_IMPORT_BACKUP);}catch(Exception ex){toast("تعذر فتح اختيار ملف النسخة الاحتياطية");}
    }

    private void requestBackupPassword(boolean confirmPassword, BackupPasswordCallback callback) {
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(20,8,20,4);
        box.addView(text("استخدم كلمة مرور من 10 أحرف على الأقل. احتفظ بها؛ لا يمكن استعادة النسخة دونها.",14));
        EditText password=new EditText(this);password.setSingleLine(true);password.setHint("كلمة مرور النسخة");password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);box.addView(password);
        EditText confirmation=null;
        if(confirmPassword){confirmation=new EditText(this);confirmation.setSingleLine(true);confirmation.setHint("تأكيد كلمة المرور");confirmation.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);box.addView(confirmation);}
        final EditText confirmField=confirmation;
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this).setTitle(confirmPassword?"تشفير النسخة الاحتياطية":"فتح النسخة الاحتياطية")
            .setView(box).setNegativeButton("إلغاء",null).setPositiveButton(confirmPassword?"تشفير وحفظ":"فك التشفير والاستعادة",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String first=password.getText().toString();
            if(first.length()<10){password.setError("استخدم 10 أحرف على الأقل");return;}
            if(confirmField!=null&&!first.equals(confirmField.getText().toString())){confirmField.setError("كلمتا المرور غير متطابقتين");return;}
            char[] secret=first.toCharArray();password.setText("");if(confirmField!=null)confirmField.setText("");
            dialog.dismiss();callback.onPassword(secret);
        }));
        dialog.show();
    }

    private byte[] readBackupBytes(Uri uri) throws Exception {
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IllegalStateException("تعذر فتح ملف النسخة");
            java.io.ByteArrayOutputStream buffer=new java.io.ByteArrayOutputStream();
            byte[] chunk=new byte[8192];int n;long total=0;
            while((n=in.read(chunk))!=-1){total+=n;if(total>25L*1024*1024)throw new IllegalArgumentException("حجم النسخة أكبر من 25 ميغابايت");buffer.write(chunk,0,n);}
            return buffer.toByteArray();
        }
    }

    private void exportEncryptedBackup(Uri uri,char[] password,String system) {
        try {
            if(!"bakery".equals(system)&&!"factory".equals(system))throw new IllegalArgumentException("نوع النسخة غير معروف");
            JSONArray snapshot=new JSONArray();
            JSONObject manifest=new JSONObject();manifest.put("_type","almizan_backup_manifest");manifest.put("schema_version",1);
            manifest.put("app_id","com.mohammedmustafa.almizan.bakery");manifest.put("app_version",BuildConfig.VERSION_NAME);manifest.put("system",system);
            SimpleDateFormat backupTime=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US);backupTime.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            manifest.put("created_at",backupTime.format(new Date()));snapshot.put(manifest);
            if("bakery".equals(system)){
                SQLiteDatabase backupDb=store.getWritableDatabase();backupDb.beginTransaction();
                try {
                    JSONArray records=store.exportAll();for(int i=0;i<records.length();i++)snapshot.put(records.get(i));
                    snapshot.put(PartyDirectoryBackup.export(backupDb));
                    snapshot.put(exportBakeryProfile());
                    backupDb.setTransactionSuccessful();
                } finally {backupDb.endTransaction();}
            }else{
                snapshot.put(FactoryBackup.export(this));
            }
            byte[] plain=snapshot.toString(2).getBytes(StandardCharsets.UTF_8);
            byte[] encrypted=PortableBackupCrypto.encrypt(plain,password);
            if(encrypted.length>25L*1024*1024)throw new IllegalArgumentException("حجم النسخة أكبر من الحد المدعوم وهو 25 ميغابايت");
            try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                if(out==null)throw new IllegalStateException("تعذر فتح ملف النسخة");
                out.write(encrypted);out.flush();
            }
            toast("تم إنشاء نسخة مشفرة مستقلة لـ"+("bakery".equals(system)?"المخبز":"المصنع")+". احفظ كلمة المرور في مكان آمن.");
        } catch(Exception ex) { toast("تعذر إنشاء النسخة المشفرة: "+ex.getMessage()); }
        finally { java.util.Arrays.fill(password,'\0'); }
    }

    private void importBackupFile(Uri uri) {
        try {
            byte[] bytes=readBackupBytes(uri);
            if(PortableBackupCrypto.isEncrypted(bytes)){
                requestBackupPassword(false,password->{
                    try { importBackupPayload(PortableBackupCrypto.decrypt(bytes,password)); }
                    catch(Exception ex){toast("تعذر فتح النسخة: "+ex.getMessage());}
                    finally {java.util.Arrays.fill(password,'\0');}
                });
            } else {
                new LocalizedAlertDialogBuilder(this).setTitle("نسخة قديمة غير مشفرة")
                    .setMessage("هذا الملف لا يحمل تشفير النسخ الجديد. هل تريد استيراده؟ بعد الاستعادة أنشئ نسخة جديدة مشفرة.")
                    .setNegativeButton("إلغاء",null).setPositiveButton("متابعة الاستيراد",(d,w)->{
                        try {importBackupPayload(bytes);}catch(Exception ex){toast("تعذر استيراد النسخة القديمة: "+ex.getMessage());}
                    }).show();
            }
        } catch(Exception ex){toast("تعذر قراءة ملف النسخة. لم تتغير البيانات الحالية.");}
    }

    private void importBackupPayload(byte[] bytes) throws Exception {
        JSONArray imported=new JSONArray(new String(bytes,StandardCharsets.UTF_8));
        JSONArray records=new JSONArray();JSONObject factorySnapshot=null,partySnapshot=null,bakeryProfileSnapshot=null,manifest=null;
        for(int i=0;i<imported.length();i++){
            JSONObject row=imported.getJSONObject(i);String type=row.optString("_type","");
            if("almizan_backup_manifest".equals(type)){
                if(manifest!=null)throw new IllegalArgumentException("Duplicate backup manifest");
                manifest=row;
            }else if(PartyDirectoryBackup.TYPE.equals(type)){
                if(partySnapshot!=null)throw new IllegalArgumentException("Duplicate bakery party directory section");
                partySnapshot=row;
            }else if(FactoryBackup.TYPE.equals(type)){
                if(factorySnapshot!=null)throw new IllegalArgumentException("Duplicate factory backup section");
                factorySnapshot=row;
            }else if(BAKERY_PROFILE_BACKUP_TYPE.equals(type)){
                if(bakeryProfileSnapshot!=null)throw new IllegalArgumentException("Duplicate bakery identity section");
                bakeryProfileSnapshot=row;
            }else{
                if(!type.isEmpty())throw new IllegalArgumentException("Unknown backup section type");
                records.put(row);
            }
        }
        String system=manifest==null?"":manifest.optString("system","");
        BackupManifestValidator.validate(manifest!=null,manifest==null?null:manifest.optString("app_id"),manifest==null?-1:manifest.optInt("schema_version",-1),system,partySnapshot!=null,factorySnapshot!=null);
        if("bakery".equals(system)&&bakeryProfileSnapshot==null)throw new IllegalArgumentException("نسخة المخبز لا تحتوي على هوية المنشأة");
        if("factory".equals(system)&&bakeryProfileSnapshot!=null)throw new IllegalArgumentException("نسخة المصنع لا يجوز أن تحتوي على هوية المخبز");
        if(!system.isEmpty()){
            restoreBackupSystem(system,records,partySnapshot,factorySnapshot,bakeryProfileSnapshot);
            return;
        }
        final JSONArray legacyRecords=records;
        final JSONObject legacyPartySnapshot=partySnapshot,legacyFactorySnapshot=factorySnapshot,legacyBakeryProfile= bakeryProfileSnapshot;
        new LocalizedAlertDialogBuilder(this).setTitle("اختيار نظام الاستعادة")
            .setMessage("هذه نسخة قديمة أو لا تحدد النظام. اختر نظاماً واحداً فقط. لن تتغير بيانات النظام الآخر.")
            .setNegativeButton("إلغاء",null)
            .setNeutralButton("المصنع",(d,w)->{try{restoreBackupSystem("factory",legacyRecords,legacyPartySnapshot,legacyFactorySnapshot,legacyBakeryProfile);}catch(Exception ex){toast("تعذرت استعادة المصنع: "+ex.getMessage());}})
            .setPositiveButton("المخبز",(d,w)->{try{restoreBackupSystem("bakery",legacyRecords,legacyPartySnapshot,legacyFactorySnapshot,legacyBakeryProfile);}catch(Exception ex){toast("تعذرت استعادة المخبز: "+ex.getMessage());}})
            .show();
    }

    private JSONObject exportBakeryProfile() throws Exception {
        JSONObject profile=new JSONObject();profile.put("_type",BAKERY_PROFILE_BACKUP_TYPE);
        String name=getSharedPreferences("bakery_profile",MODE_PRIVATE).getString("business_name","");
        String currency="";
        Cursor cursor=store.getReadableDatabase().rawQuery("SELECT business_name,base_currency FROM company_settings WHERE id=1",null);
        try{if(cursor.moveToFirst()){if(name==null||name.trim().isEmpty())name=cursor.getString(0);currency=cursor.getString(1);}}finally{cursor.close();}
        profile.put("business_name",name==null?"":name);profile.put("base_currency",currency==null?"":currency);
        return profile;
    }

    private void restoreBakeryProfile(JSONObject profile) throws Exception {
        if(profile==null)return;
        String name=profile.optString("business_name","").trim(),currency=profile.optString("base_currency","").trim();
        ContentValues values=new ContentValues();
        if(!name.isEmpty())values.put("business_name",name);
        if(!currency.isEmpty())values.put("base_currency",currency);
        if(values.size()>0)store.getWritableDatabase().update("company_settings",values,"id=1",null);
        if(!name.isEmpty())getSharedPreferences("bakery_profile",MODE_PRIVATE).edit().putString("business_name",name).apply();
    }

    private void restoreBackupSystem(String system,JSONArray bakeryRecords,JSONObject partyData,JSONObject factoryData,JSONObject bakeryProfileData) throws Exception {
        if("bakery".equals(system)){
            if(bakeryRecords==null||(bakeryRecords.length()==0&&partyData==null))throw new IllegalArgumentException("الملف لا يحتوي على بيانات المخبز");
            if(partyData!=null)PartyDirectoryBackup.validate(partyData);
            JSONObject previousProfile=exportBakeryProfile();boolean profileAttempted=false;
            SQLiteDatabase restoreDb=store.getWritableDatabase();restoreDb.beginTransaction();
            try{
                int count=store.replaceAll(bakeryRecords);
                if(partyData!=null)PartyDirectoryBackup.restore(restoreDb,partyData);
                if(bakeryProfileData!=null){profileAttempted=true;restoreBakeryProfile(bakeryProfileData);}
                restoreDb.setTransactionSuccessful();
                restoreDb.endTransaction();
                updateStatus();toast("اكتملت استعادة بيانات المخبز فقط: "+count+" سجل. لم تتغير بيانات المصنع.");
            }catch(Exception ex){
                if(restoreDb.inTransaction())restoreDb.endTransaction();
                if(profileAttempted&&previousProfile!=null)try{restoreBakeryProfile(previousProfile);}
                catch(Exception rollback){android.util.Log.e("AlMizanBakery","Bakery profile rollback failed",rollback);toast("تعذر استرجاع إعدادات المنشأة السابقة؛ أوقف إدخال العمليات واحتفظ بالنسخة الحالية.");}
                throw ex;
            }
            return;
        }
        if("factory".equals(system)){
            if(factoryData==null)throw new IllegalArgumentException("الملف لا يحتوي على نسخة المصنع");
            FactoryBackup.validate(factoryData);
            JSONObject previousFactory=FactoryBackup.export(this);boolean factoryRestored=false;
            try{
                FactoryBackup.restore(this,factoryData);factoryRestored=true;updateStatus();
                toast("اكتملت استعادة بيانات المصنع فقط. لم تتغير بيانات المخبز.");
            }catch(Exception ex){
                if(factoryRestored&&previousFactory!=null)try{FactoryBackup.restore(this,previousFactory);}catch(Exception rollback){android.util.Log.e("AlMizanBakery","Factory restore rollback failed",rollback);toast("تعذر التراجع عن استعادة المصنع؛ أوقف إدخال العمليات وخذ نسخة من الحالة الحالية.");}
                throw ex;
            }
            return;
        }
        throw new IllegalArgumentException("نوع نظام الاستعادة غير صحيح");
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==REQUEST_PAYMENT_RECEIPT) {
            if(resultCode==RESULT_OK&&data!=null&&data.getData()!=null)sharePaymentReceipt(data.getData());
            return;
        }
        if(requestCode==REQUEST_COMPANY_LOGO) {
            if(resultCode==RESULT_OK&&data!=null&&data.getData()!=null)shareCompanyLogo(data.getData());
            return;
        }
        if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        if(requestCode==REQUEST_EXPORT_BACKUP){
            Uri uri=data.getData();requestBackupPassword(true,password->exportEncryptedBackup(uri,password,pendingBackupExportSystem));
        } else if(requestCode==REQUEST_IMPORT_BACKUP){
            importBackupFile(data.getData());
        }
    }

    private void showUpdateDialog() {
        new LocalizedAlertDialogBuilder(this)
            .setTitle("⬆️ تحديث رقمون حسابات المخابز")
            .setMessage("الإصدار المثبت: " + BuildConfig.VERSION_NAME +
                "\nافتح صفحة الإصدار لمراجعة أحدث نسخة وتنزيلها. عند التحديث، لا تحذف التطبيق الحالي؛ نزّل ملف APK وثبّته فوق النسخة الموجودة للمحافظة على بياناتك. إذا رفض الهاتف التحديث، لا تحذف النسخة الحالية قبل أخذ نسخة احتياطية.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("فتح صفحة التحديث", (dialog, which) -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://moh1442010-arch.github.io/smart-encyclopedias-platform/store/bakery.html"));
                    startActivity(intent);
                } catch (Exception ex) {
                    toast("تعذر فتح صفحة التحديث. تحقق من اتصال الإنترنت ثم أعد المحاولة.");
                }
            })
            .show();
    }

    private void showGuide() {
        WebView guideView=new WebView(this);
        guideView.setBackgroundColor(Color.rgb(246,248,251));
        guideView.setVerticalScrollBarEnabled(true);
        guideView.getSettings().setJavaScriptEnabled(false);
        guideView.getSettings().setAllowFileAccess(true);
        guideView.getSettings().setAllowContentAccess(false);
        guideView.loadUrl("file:///android_asset/bakery-guide.html");
        AlertDialog dialog=new LocalizedAlertDialogBuilder(this)
            .setTitle("📘 الدليل الإرشادي الشامل — "+BuildConfig.VERSION_NAME)
            .setView(guideView)
            .setNegativeButton("الرئيسية",(d,w)->buildHome())
            .setPositiveButton("إغلاق",null)
            .setNeutralButton("الأسئلة الشائعة",(d,w)->showFaq())
            .create();
        dialog.setOnShowListener(ignored->{
            android.view.Window window=dialog.getWindow();
            if(window!=null){
                android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
                window.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT,(int)(metrics.heightPixels*0.82f));
            }
        });
        dialog.show();
    }

    private void showFaq() {
        String faq="الأسئلة الشائعة — حلول المحاسب والمخبز\n\n"+
            "س: لماذا لم يُحفظ شغل اليوم؟\nج: تأكد من إدخال رصيد المخزن أولًا، وأن الرصيد يكفي استهلاك الدقيق وبقية المواد، وأن كل سطر مخزون يحتوي الصنف والرصيد والوحدة والاستهلاك والسعر.\n\n"+
            "س: لماذا يظهر أن رصيد مادة غير كافٍ؟\nج: راجع رصيد بداية اليوم ووحدة القياس ومعدل استهلاك المادة مع جوال واحد. لا تخلط الجالون بالرطل أو الباكو بالوحدة، ولا تسجل الاستهلاك اليومي في خانة الرصيد.\n\n"+
            "س: كيف أحسب استهلاك الخميرة أو الزيت أو الأكياس؟\nج: اقسم الكمية المستخدمة فعليًا على عدد جوالات الدقيق المشغولة لتحصل على معدل لكل جوال، ثم أدخل المعدل وسعر وحدة القياس الصحيح. إذا كان المعدل كسريًا فلا تقرّبه عشوائيًا؛ استخدم وحدة أصغر أو لا تعتمد النتيجة قبل دعم الكسور.\n\n"+
            "س: هل سعر المخزون يساوي تكلفة شغل اليوم؟\nج: لا. تكلفة اليوم هي معدل استهلاك الوحدة لكل جوال × سعر الوحدة × عدد جوالات الشغل، وليس قيمة كل المخزون الموجود.\n\n"+
            "س: كيف أختار سعر تحويل الأرغفة؟\nج: أدخل عدد الأرغفة التي تساوي 1000 جنيه وفق سياسة مخبزك، مثل 3 أو 4 أو 5. راجع الرقم قبل حفظ القطعيات لأن تغييره يغيّر قيمة الإنتاج والتالف.\n\n"+
            "س: لماذا لا يساوي النقد قيمة الإنتاج؟\nج: لأن جزءًا من المبيعات قد يكون ديونًا أو تحويلات بنكك أو مبيعات توزيع. راجع كل وسيلة تحصيل ومبالغ العملاء، ولا تدخل مبيعات التوزيع مرة ثانية في الشباك.\n\n"+
            "س: كيف أسجل فرق السعر؟\nج: أدخله في خانة فرق السعر الخاصة بعميل التوزيع كما هو متفق عليه، وراجع أثره في التسوية والربح. لا تضف الفرق مرة ثانية إلى قيمة البيع إذا كان المبلغ الفعلي يشمله بالفعل.\n\n"+
            "س: لماذا ظهر هامش الربح سالبًا أو أقل من المتوقع؟\nج: راجع مجموع النقدي وبنكك والديون في الشباك والتوزيع، ثم راجع استهلاك الدقيق والخميرة والزيت والأكياس والملح والحطب والغاز والجاز وسعر وحدة كل مادة. تأكد من تسجيل كل تحويل مرة واحدة.\n\n"+
            "س: كيف أراجع خطأ في يوم سابق؟\nج: افتح التاريخ الصحيح وراجع القيود. إذا كانت هناك أيام لاحقة مسجلة، قد يمنع النظام تعديل المخزون السابق حفاظًا على التسلسل؛ راجع الأرصدة بالتاريخ ولا تحذف بيانات عشوائيًا.\n\n"+
            "س: هل يعمل التطبيق بدون إنترنت؟\nج: نعم، تُحفظ السجلات محليًا وتعمل الوظائف الأساسية دون اتصال. الإنترنت مطلوب للتواصل مع الدعم وتنزيل التحديثات، ولأي خدمة سحابية متاحة.\n\n"+
            "س: ماذا أفعل قبل تحديث التطبيق أو تغيير الهاتف؟\nج: صدّر نسخة احتياطية، واحفظها خارج الهاتف، ثم اختبر استعادتها. لا تحذف التطبيق قبل التأكد من أن النسخة الاحتياطية سليمة.\n\n"+
            "س: انتهت التجربة؛ هل ستُحذف حساباتي؟\nج: شاشة الاشتراك تقفل الوصول للدفاتر بعد انتهاء التجربة، لكن البيانات المحلية لا تُحذف تلقائيًا. اختر الباقة وأرسل طلب التفعيل والإيصال للدعم.\n\n"+
            "س: أين أطلب المساعدة؟\nج: واتساب الدعم الفني +249121851285. أرسل وصف المشكلة وتاريخها وصورة للشاشة عند الحاجة، ولا ترسل كلمة مرورك أو بيانات الدخول البنكية.\n\n"+
            "س: هل النسخة معتمدة للبيع التجاري؟\nج: هذه نسخة مراجعة حتى تكتمل الاختبارات العملية على الهاتف، بما فيها المخزون والتسوية والنسخ الاحتياطي والاستعادة.";
        ScrollView sc=new ScrollView(this);
        TextView body=text(faq,15); body.setPadding(16,12,16,12); body.setTextIsSelectable(true); sc.addView(body);
        new LocalizedAlertDialogBuilder(this).setTitle("❓ الأسئلة الشائعة").setView(sc).setNegativeButton("الرئيسية",(d,w)->buildHome()).setPositiveButton("إغلاق",null)
            .setNeutralButton("فتح الدليل",(d,w)->showGuide()).show();
    }

    private long trialDaysRemaining() {
        long start = getPreferences(0).getLong("trial_start", 0L);
        if (start == 0L) return 7L;
        long duration = 7L * 24L * 60L * 60L * 1000L;
        long remaining = duration - Math.max(0L, System.currentTimeMillis() - start);
        if (remaining <= 0L) return 0L;
        return (remaining + 24L * 60L * 60L * 1000L - 1L) / (24L * 60L * 60L * 1000L);
    }

    private void showPaywall() {
        // Keep backup and restore available after trial expiry; operational screens remain gated.
        if (store == null) {
            try { store = new Store(); }
            catch (RuntimeException ex) { android.util.Log.e("AlMizanBakery","Backup database unavailable on paywall",ex); }
        }
        base("🔐 اشتراك رقمون حسابات المخابز");
        boolean licensed = hasActiveLicense();
        boolean expired = !LicenseAccessGate.isAccessAllowed(this);
        paywallLocked = expired;
        String trialMessage = licensed
            ? "اشتراكك مفعّل على هذا الجهاز. يمكنك متابعة الدفاتر أو طلب تجديد الباقة عند الحاجة."
            : expired
                ? "انتهت فترة التجربة المجانية (7 أيام)، وتم إيقاف الوصول إلى الدفاتر حتى التفعيل. بياناتك المحلية محفوظة ولن تُحذف. اختر الباقة وحوّل المبلغ عبر بنكك ثم أرسل الإيصال عبر واتساب لطلب التفعيل."
                : "أهلًا بك في رقمون حسابات المخابز. بقي نحو " + trialDaysRemaining() + " يومًا من التجربة المجانية. يمكنك اختيار باقة مسبقًا؛ ستظل بياناتك محفوظة على الهاتف.";
        content.addView(text(trialMessage,16));
        content.addView(text("الاشتراك الشهري — 55,000 جنيه سوداني",18));
        Button monthly=button("اختيار الباقة الشهرية");
        monthly.setOnClickListener(v->requestActivation("شهرية","55,000 جنيه سوداني"));
        content.addView(monthly);
        content.addView(text("الاشتراك السنوي — 550,000 جنيه سوداني",18));
        Button annual=button("اختيار الباقة السنوية");
        annual.setOnClickListener(v->requestActivation("سنوية","550,000 جنيه سوداني"));
        content.addView(annual);
        content.addView(text("شراء مرة واحدة — 1,050,000 جنيه سوداني",18));
        Button lifetime=button("اختيار باقة الشراء مرة واحدة");
        lifetime.setOnClickListener(v->requestActivation("شراء مرة واحدة","1,050,000 جنيه سوداني"));
        content.addView(lifetime);
        content.addView(text("تنبيه قبل الدفع: الشراء لمرة واحدة يفعّل هذا الإصدار فقط ولا يشمل التحديثات المستقبلية. الباقات الشهرية والسنوية تشمل التحديثات طوال فترة الاشتراك.",13));
        content.addView(text("معرّف هذا الجهاز لربط الاشتراك به:",14));
        content.addView(text(deviceId(),13));
        Button copyDevice=button("📋 نسخ معرّف الجهاز لإرساله للدعم");
        copyDevice.setOnClickListener(v->{
            android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Bakery device ID",deviceId()));
            toast("تم نسخ معرّف الجهاز. أرسله للدعم فقط؛ لا ترسل كلمة مرورك.");
        });
        content.addView(copyDevice);
        Button activate=button("🔑 أدخل رمز التفعيل بعد موافقة الدعم");
        activate.setOnClickListener(v->showActivationDialog());
        content.addView(activate);
        content.addView(text("الدفع المحلي عبر بنكك — رقم الحساب: 1882224",16));
        Button copy=button("نسخ رقم حساب بنكك");
        copy.setOnClickListener(v->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("Bankak",BANKAK));toast("تم نسخ رقم بنكك");});
        content.addView(text("التحويل المصرفي الدولي — IBAN: SD8504018822240001",16));
        Button copyIban=button("نسخ رقم IBAN");
        copyIban.setOnClickListener(v->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("IBAN","SD8504018822240001"));toast("تم نسخ رقم IBAN");});
        content.addView(copy);
        content.addView(text("سجّل طلب الترخيص في البوابة وأدخل مرجع التحويل. أرسل إشعار واتساب للمالك. لن يصدر الترخيص إلا بعد تأكيد وصول المبلغ إلى حساب بنكك وموافقة المالك. لا ترسل الرقم السري أو رمز التحقق البنكي.",14));
        Button logoRequest=button("🌾 إرسال شعار المخبز لتخصيص الفواتير عبر واتساب");
        logoRequest.setOnClickListener(v->chooseCompanyLogo());
        content.addView(logoRequest);
        Button backup=button("🗂️ تصدير / استعادة بياناتك");
        backup.setOnClickListener(v->backupRestoreMenu());
        content.addView(backup);
        if (LicenseAccessGate.isAccessAllowed(this)) { Button back=button("العودة إلى التطبيق"); back.setOnClickListener(v->buildHome()); content.addView(back); }
    }

    private void requestActivation(String plan,String amount) {
        String planCode = "شهرية".equals(plan) ? "monthly" :
            "سنوية".equals(plan) ? "annual" : "lifetime";
        android.net.Uri portal = android.net.Uri.parse(
            "https://moh1442010-arch.github.io/smart-encyclopedias-platform/store/license.html")
            .buildUpon()
            .appendQueryParameter("deviceId", deviceId())
            .appendQueryParameter("plan", planCode)
            .appendQueryParameter("appVersion", BuildConfig.VERSION_NAME)
            .appendQueryParameter("amount", amount)
            .build();
        new LocalizedAlertDialogBuilder(this)
            .setTitle("طلب ترخيص — موافقة المالك إلزامية")
            .setMessage("ستفتح بوابة طلب الترخيص لتسجيل اسم العميل ورقم التواصل ومرجع التحويل. بعد إرسال الطلب، أرسل إشعار واتساب إلى المالك. لن يصدر أي ترخيص إلا بعد مراجعة وصول المبلغ وموافقة المالك.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("متابعة إلى طلب الترخيص", (d,w) -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, portal)); }
                catch (Exception ex) { toast("تعذر فتح بوابة الترخيص. تحقق من اتصال الإنترنت."); }
            })
            .show();
    }

    private void choosePaymentReceipt(String message) {
        pendingActivationMessage = message;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("*/*");
        picker.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*","application/pdf"});
        try { startActivityForResult(picker,REQUEST_PAYMENT_RECEIPT); }
        catch(Exception ex) { toast("تعذر فتح اختيار الإيصال؛ يمكنك إرسال الطلب النصي عبر واتساب."); }
    }

    private void sharePaymentReceipt(Uri uri) {
        try {
            String mime = getContentResolver().getType(uri);
            if (mime == null || (!mime.startsWith("image/") && !mime.equals("application/pdf"))) {
                toast("اختر صورة أو ملف PDF صالحًا للإيصال.");
                return;
            }
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(mime);
            share.putExtra(Intent.EXTRA_STREAM,uri);
            share.putExtra(Intent.EXTRA_TEXT,pendingActivationMessage);
            share.setClipData(android.content.ClipData.newUri(getContentResolver(), "إيصال التحويل", uri));
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share,"إرسال طلب التفعيل والإيصال"));
        } catch(Exception ex) {
            toast("تعذر مشاركة الإيصال. يمكنك فتح واتساب وإرسال الطلب النصي ثم إرفاق الإيصال يدويًا.");
        }
    }

    private void chooseCompanyLogo() {
        pendingActivationMessage = "السلام عليكم، أرسل شعار نشاطي لتخصيص فواتير رقمون حسابات المخابز " + BuildConfig.VERSION_NAME + ".\n"+
            "معرّف الجهاز: "+deviceId()+"\n"+
            "اسم النشاط: [اكتب اسم المخبز]\n"+
            "يرجى استخدام الشعار في الفواتير بعد مراجعة الطلب.";
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("image/*");
        try { startActivityForResult(picker,REQUEST_COMPANY_LOGO); }
        catch(Exception ex) { toast("تعذر فتح اختيار الشعار؛ يمكنك إرسال الشعار يدويًا عبر واتساب."); }
    }

    private void shareCompanyLogo(Uri uri) {
        try {
            String mime = getContentResolver().getType(uri);
            if (mime == null || !mime.startsWith("image/")) {
                toast("اختر ملف صورة صالحًا للشعار.");
                return;
            }
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(mime);
            share.putExtra(Intent.EXTRA_STREAM,uri);
            share.putExtra(Intent.EXTRA_TEXT,pendingActivationMessage);
            share.setClipData(android.content.ClipData.newUri(getContentResolver(),"شعار المخبز",uri));
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share,"إرسال شعار المخبز عبر واتساب"));
        } catch(Exception ex) {
            toast("تعذر مشاركة الشعار. افتح واتساب وأرفق الصورة يدويًا.");
        }
    }

    private void openWhatsApp(String message) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/"+SUPPORT+"?text="+Uri.encode(message)))); }
        catch(Exception e) { toast("تعذر فتح واتساب. الرقم: +249 121 851 285"); }
    }
    private void toast(String s) { Toast.makeText(this,UiText.translate(this,s),Toast.LENGTH_LONG).show(); }

    private class Store extends SQLiteOpenHelper {
        Store(){super(MainActivity.this,"almizan_bakery_250.db",SecureDatabase.passphrase(MainActivity.this,"almizan_bakery_250.db"),null,8,0,null,null,false);}
        @Override public void onConfigure(SQLiteDatabase db) {
            super.onConfigure(db);
            db.execSQL("PRAGMA foreign_keys=ON");
        }
        @Override public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE records (day TEXT NOT NULL, module TEXT NOT NULL, payload TEXT NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(day,module))");
            db.execSQL("CREATE TABLE inventory_usage (day TEXT PRIMARY KEY NOT NULL, flour_bags INTEGER NOT NULL DEFAULT 0, material_usage TEXT NOT NULL DEFAULT '{}')");
            EnterpriseSchema.ensure(db);
            PartyDirectory.migrateLegacyCustomers(db);
        }
        @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) {
            // Schema v3 keeps the existing records table intact and ensures the stock-usage ledger exists.
            // Never drop or recreate user accounting data during an upgrade.
            if (oldVersion < 3) {
                db.execSQL("CREATE TABLE IF NOT EXISTS inventory_usage (day TEXT PRIMARY KEY NOT NULL, flour_bags INTEGER NOT NULL DEFAULT 0)");
            }
            if (oldVersion < 4) {
                try { db.execSQL("ALTER TABLE inventory_usage ADD COLUMN material_usage TEXT NOT NULL DEFAULT '{}'"); } catch (Exception ignored) { }
            }
            EnterpriseSchema.ensure(db);
            PartyDirectory.migrateLegacyCustomers(db);
        }
        JSONObject get(String date,String module) {
            SQLiteDatabase db=getReadableDatabase(); Cursor c=db.rawQuery("SELECT payload FROM records WHERE day=? AND module=?",new String[]{date,module});
            try { if(c.moveToFirst()) return new JSONObject(c.getString(0)); } catch(Exception ignored) {} finally {c.close();}
            return new JSONObject();
        }
        void put(String date,String module,JSONObject value) {
            if ("window".equals(module) || "distribution".equals(module)) {
                BakerySalesLedger.save(getWritableDatabase(),date,module,value,
                    EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                return;
            }
            SQLiteDatabase db=getWritableDatabase();
            boolean ledgerModule="workers".equals(module)||"expenses".equals(module)||"spoilage".equals(module);
            if(ledgerModule)db.beginTransaction();
            try {
                ContentValues cv=new ContentValues(); cv.put("day",date); cv.put("module",module); cv.put("payload",value.toString()); cv.put("updated_at",System.currentTimeMillis());
                db.insertWithOnConflict("records",null,cv,SQLiteDatabase.CONFLICT_REPLACE);
                if(ledgerModule)BakeryOperatingLedger.syncDaily(db,date,module,
                    EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                if(ledgerModule)db.setTransactionSuccessful();
            } finally {if(ledgerModule)db.endTransaction();}
        }

        JSONObject getLatest(String date,String module) {
            SQLiteDatabase db=getReadableDatabase();
            Cursor c=db.rawQuery("SELECT payload FROM records WHERE module=? AND day<=? ORDER BY day DESC LIMIT 1",new String[]{module,date});
            try { if(c.moveToFirst()) return new JSONObject(c.getString(0)); }
            catch(Exception ignored) {} finally { c.close(); }
            return new JSONObject();
        }

        private JSONObject materialUsageFor(String raw,long workUnits) throws Exception {
            JSONObject usage=new JSONObject();
            for(String line:normalizeRows(raw).split("\\r?\n")) {
                if(line.trim().isEmpty()) continue;
                String[] p=line.split("\\|",-1);
                if(p.length==3) p=new String[]{p[0],p[1],(p[0].trim().contains("دقيق")?"1":"0"),p[2]};
                if(p.length<4) throw new IllegalArgumentException("راجع أعمدة المخزون الأربعة");
                long amount=exactMultiply(parseLong(p[2].trim()),workUnits);
                if(amount>0) usage.put(p[0].trim(),amount);
            }
            return usage;
        }
        private String adjustMaterialRows(String raw,JSONObject usage,boolean restore) throws Exception {
            StringBuilder out=new StringBuilder();
            for(String line:normalizeRows(raw).split("\\r?\n")) {
                if(line.trim().isEmpty()) continue;
                String[] p=line.split("\\|",-1);
                if(p.length==3) p=new String[]{p[0],p[1],(p[0].trim().contains("دقيق")?"1":"0"),p[2]};
                if(p.length<4) throw new IllegalArgumentException("صيغة صنف المخزن غير مكتملة");
                String name=p[0].trim();
                String[] qp=p[1].trim().split("\\s+",2);
                long qty=parseLong(qp[0]); String unit=qp.length>1?qp[1]:"وحدة";
                long used=usage.optLong(name,0L);
                long next=restore?exactAdd(qty,used):exactSubtract(qty,used);
                if(next<0) throw new IllegalStateException("الرصيد لا يكفي من الصنف: "+name+"؛ المطلوب "+used+" والمتاح "+qty);
                if(out.length()>0) out.append("\n");
                out.append(name).append(" | ").append(next).append(" ").append(unit).append(" | ").append(p[2].trim()).append(" | ").append(p[3].trim());
            }
            return out.toString();
        }
        private JSONObject readMaterialUsage(String date) {
            Cursor c=getReadableDatabase().rawQuery("SELECT material_usage FROM inventory_usage WHERE day=?",new String[]{date});
            try { if(c.moveToFirst()) return new JSONObject(c.getString(0)); } catch(Exception ignored) { } finally { c.close(); }
            return new JSONObject();
        }

        void saveCutsDraft(String date,JSONObject cuts) throws Exception {
            SQLiteDatabase db=getWritableDatabase();
            ContentValues cv=new ContentValues();
            cv.put("day",date); cv.put("module","cuts"); cv.put("payload",cuts.toString()); cv.put("updated_at",System.currentTimeMillis());
            db.insertWithOnConflict("records",null,cv,SQLiteDatabase.CONFLICT_REPLACE);
        }

        void saveCutsWithInventory(String date,JSONObject cuts,long newWork) throws Exception {
            if(newWork<0) throw new IllegalArgumentException("عدد جوالات الدقيق لا يمكن أن يكون سالبًا");
            SQLiteDatabase db=getWritableDatabase(); db.beginTransaction();
            try {
                long previouslyApplied=usageForDate(date);
                JSONObject previousUsage=readMaterialUsage(date);
                if(previousUsage.length()==0 && previouslyApplied>0) previousUsage.put("دقيق",previouslyApplied);
                if(newWork!=previouslyApplied && hasFutureStockAfter(date))
                    throw new IllegalStateException("لا يمكن تغيير شغل يوم سابق بعد تسجيل أرصدة لأيام لاحقة.");
                JSONObject stock=getLatest(date,"stock");
                if(stock.length()==0 && (newWork>0 || previouslyApplied>0))
                    throw new IllegalStateException("أدخل أرصدة المواد في المخزن أولًا، ثم احفظ شغل اليوم.");
                JSONObject newUsage=new JSONObject();
                if(stock.length()>0) {
                    String raw=stock.optString("items_rows","");
                    if(raw.trim().isEmpty()) raw=legacyStockRows(stock);
                    raw=adjustMaterialRows(raw,previousUsage,true);
                    newUsage=materialUsageFor(raw,newWork);
                    raw=adjustMaterialRows(raw,newUsage,false);
                    stock.put("items_rows",raw);
                    stock.put("flour",String.valueOf(stockFlourQuantityFromRows(raw)));
                    ContentValues scv=new ContentValues(); scv.put("day",date); scv.put("module","stock"); scv.put("payload",stock.toString()); scv.put("updated_at",System.currentTimeMillis());
                    db.insertWithOnConflict("records",null,scv,SQLiteDatabase.CONFLICT_REPLACE);
                }
                ContentValues uv=new ContentValues(); uv.put("day",date); uv.put("flour_bags",newWork); uv.put("material_usage",newUsage.toString());
                db.insertWithOnConflict("inventory_usage",null,uv,SQLiteDatabase.CONFLICT_REPLACE);
                JSONObject cost=get(date,"costing"); cost.put("flour_bags",String.valueOf(newWork));
                ContentValues ccv=new ContentValues(); ccv.put("day",date); ccv.put("module","costing"); ccv.put("payload",cost.toString()); ccv.put("updated_at",System.currentTimeMillis());
                db.insertWithOnConflict("records",null,ccv,SQLiteDatabase.CONFLICT_REPLACE);
                ContentValues cutcv=new ContentValues(); cutcv.put("day",date); cutcv.put("module","cuts"); cutcv.put("payload",cuts.toString()); cutcv.put("updated_at",System.currentTimeMillis());
                db.insertWithOnConflict("records",null,cutcv,SQLiteDatabase.CONFLICT_REPLACE);
                BakeryOperatingLedger.syncDaily(db,date,"cuts",EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                BakeryOperatingLedger.syncDaily(db,date,"spoilage",EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        }
        private long stockFlourQuantityFromRows(String raw) {
            for(String line:normalizeRows(raw).split("\\r?\n")) {
                String[] p=line.split("\\|",-1);
                if(p.length>=2 && (p[0].trim().contains("دقيق") || p[0].trim().equalsIgnoreCase("flour")))
                    return parseLong(p[1].trim().split("\\s+")[0]);
            }
            return 0L;
        }
        long usageForDate(String date) {
            Cursor c=getReadableDatabase().rawQuery("SELECT flour_bags FROM inventory_usage WHERE day=?",new String[]{date});
            try { return c.moveToFirst()?c.getLong(0):0L; } finally { c.close(); }
        }
        boolean hasFutureStockAfter(String date) {
            Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM records WHERE module='stock' AND day>? LIMIT 1",new String[]{date});
            try { return c.moveToFirst(); } finally { c.close(); }
        }

        void saveStockWithInventory(String date,JSONObject stockInput) throws Exception {
            SQLiteDatabase db=getWritableDatabase(); db.beginTransaction();
            try {
                if(hasFutureStockAfter(date)) throw new IllegalStateException("لا يمكن تعديل رصيد مخزن سابق بعد تسجيل أرصدة لأيام لاحقة.");
                long usage=usageForDate(date);
                String raw=stockInput.optString("items_rows","");
                if(raw.trim().isEmpty() && usage>0) throw new IllegalStateException("أدخل رصيد المواد الافتتاحي قبل حفظ المخزن.");
                JSONObject applied=readMaterialUsage(date);
                String closingRows=raw.trim().isEmpty()?raw:adjustMaterialRows(raw,applied,false);
                long closing=stockFlourQuantityFromRows(closingRows);
                if(closing<0) throw new IllegalStateException("رصيد الدقيق لا يكفي لشغل اليوم.");
                stockInput.put("flour",String.valueOf(closing));
                if(!closingRows.trim().isEmpty()) stockInput.put("items_rows",closingRows);
                ContentValues cv=new ContentValues(); cv.put("day",date); cv.put("module","stock"); cv.put("payload",stockInput.toString()); cv.put("updated_at",System.currentTimeMillis());
                db.insertWithOnConflict("records",null,cv,SQLiteDatabase.CONFLICT_REPLACE);
                if(usage>0) {
                    BakeryOperatingLedger.syncDaily(db,date,"cuts",EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                    BakeryOperatingLedger.syncDaily(db,date,"spoilage",EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                }
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        }

        void deleteCutsWithInventory(String date) {
            SQLiteDatabase db=getWritableDatabase(); db.beginTransaction();
            try {
                if(valFromRecord(date,"spoilage","loaves")>0) throw new IllegalStateException("سجّل تسوية التالف قبل حذف إنتاج اليوم حتى لا تضيع علاقة التكلفة بالإنتاج.");
                if(hasFutureStockAfter(date)) throw new IllegalStateException("لا يمكن حذف شغل يوم سابق بعد تسجيل أرصدة مخزن لأيام لاحقة.");
                long usage=usageForDate(date);
                JSONObject previousUsage=readMaterialUsage(date);
                if(previousUsage.length()==0 && usage>0) previousUsage.put("دقيق",usage);
                Cursor c=db.rawQuery("SELECT payload FROM records WHERE day=? AND module='stock'",new String[]{date});
                try {
                    if(c.moveToFirst() && (usage>0 || previousUsage.length()>0)) {
                        JSONObject stock=new JSONObject(c.getString(0));
                        String raw=stock.optString("items_rows","");
                        if(!raw.trim().isEmpty()) raw=adjustMaterialRows(raw,previousUsage,true);
                        long restored=stockFlourQuantityFromRows(raw);
                        stock.put("flour",String.valueOf(restored));
                        if(!raw.trim().isEmpty()) stock.put("items_rows",raw);
                        ContentValues cv=new ContentValues(); cv.put("day",date); cv.put("module","stock"); cv.put("payload",stock.toString()); cv.put("updated_at",System.currentTimeMillis());
                        db.insertWithOnConflict("records",null,cv,SQLiteDatabase.CONFLICT_REPLACE);
                    }
                } finally { c.close(); }
                db.delete("records","day=? AND module='cuts'",new String[]{date});
                db.delete("inventory_usage","day=?",new String[]{date});
                JSONObject cost=get(date,"costing"); cost.put("flour_bags","0");
                ContentValues costCv=new ContentValues(); costCv.put("day",date); costCv.put("module","costing"); costCv.put("payload",cost.toString()); costCv.put("updated_at",System.currentTimeMillis());
                db.insertWithOnConflict("records",null,costCv,SQLiteDatabase.CONFLICT_REPLACE);
                BakeryOperatingLedger.syncDaily(db,date,"cuts",EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                db.setTransactionSuccessful();
            } catch(Exception ex) {
                throw new IllegalStateException("تعذر إرجاع المخزون بأمان؛ لم تكتمل عملية مسح شغل اليوم.",ex);
            } finally { db.endTransaction(); }
        }

        void delete(String date,String module) {
            SQLiteDatabase db=getWritableDatabase();
            if ("window".equals(module) || "distribution".equals(module)) {
                BakerySalesLedger.delete(db,date,module,EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                return;
            }
            if("cuts".equals(module)){deleteCutsWithInventory(date);return;}
            boolean ledgerModule="workers".equals(module)||"expenses".equals(module)||"spoilage".equals(module);
            db.beginTransaction();
            try {
                if("stock".equals(module)&&(usageForDate(date)>0||hasFutureStockAfter(date)))
                    throw new IllegalStateException("لا يمكن حذف سجل المخزون المرتبط باستهلاك أو بأرصدة أيام لاحقة.");
                db.delete("records","day=? AND module=?",new String[]{date,module});
                if(ledgerModule)BakeryOperatingLedger.syncDaily(db,date,module,
                    EnterpriseSession.requireUsername(),EnterpriseSession.requireBranchCode());
                db.setTransactionSuccessful();
            } finally {db.endTransaction();}
        }
        private long valFromRecord(String date,String module,String key) {
            JSONObject payload=get(date,module);
            try{return Math.max(0,LocalizedNumberParser.parseWhole(payload.optString(key,"0")));}catch(Exception ex){return 0;}
        }
        boolean has(String date) { Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM records WHERE day=? LIMIT 1",new String[]{date}); try{return c.moveToFirst();}finally{c.close();} }

        JSONArray exportAll() throws Exception {
            JSONArray result=new JSONArray(); Cursor c=getReadableDatabase().rawQuery("SELECT day,module,payload,updated_at FROM records ORDER BY day,module",null);
            try {
                while(c.moveToNext()) {
                    JSONObject row=new JSONObject(); row.put("day",c.getString(0)); row.put("module",c.getString(1));
                    row.put("payload",new JSONObject(c.getString(2))); row.put("updated_at",c.getLong(3)); result.put(row);
                }
            } finally { c.close(); }
            Cursor u=getReadableDatabase().rawQuery("SELECT day,flour_bags,material_usage FROM inventory_usage ORDER BY day",null);
            try {
                while(u.moveToNext()) {
                    JSONObject row=new JSONObject(); row.put("day",u.getString(0)); row.put("module","inventory_usage");
                    JSONObject payload=new JSONObject(); payload.put("flour_bags",u.getLong(1));
                    try { payload.put("material_usage",new JSONObject(u.getString(2))); } catch(Exception ignored) { payload.put("material_usage",new JSONObject()); }
                    row.put("payload",payload); row.put("updated_at",System.currentTimeMillis()); result.put(row);
                }
            } finally { u.close(); }
            return result;
        }
        int restoreAll(JSONArray rows) throws Exception { return applyBackupRows(rows,false); }
        int replaceAll(JSONArray rows) throws Exception { return applyBackupRows(rows,true); }

        private int applyBackupRows(JSONArray rows,boolean replace) throws Exception {
            java.util.ArrayList<ContentValues> prepared=new java.util.ArrayList<>();
            java.util.HashSet<String> allowed=new java.util.HashSet<>(java.util.Arrays.asList("stock","cuts","workers","window","distribution","expenses","spoilage","costing","accounting","inventory_usage","customers"));
            for(int i=0;i<rows.length();i++) {
                JSONObject row=rows.getJSONObject(i);String date=row.getString("day"),module=row.getString("module");
                if(!BakeryDataValidation.isValidIsoDate(date)||!allowed.contains(module))throw new IllegalArgumentException("Invalid backup record date or module");
                JSONObject payload=row.getJSONObject("payload");
                if("inventory_usage".equals(module)){
                    if(!payload.has("flour_bags"))throw new IllegalArgumentException("Backup inventory usage is missing flour_bags");
                    BakeryDataValidation.requireNonNegative(payload.getLong("flour_bags"),"inventory_usage.flour_bags");
                }
                ContentValues cv=new ContentValues();cv.put("day",date);cv.put("module",module);cv.put("payload",payload.toString());
                cv.put("updated_at",row.optLong("updated_at",System.currentTimeMillis()));prepared.add(cv);
            }
            SQLiteDatabase db=getWritableDatabase();boolean ownTransaction=!db.inTransaction();if(ownTransaction)db.beginTransaction();
            try {
                if(replace){db.delete("records",null,null);db.delete("inventory_usage",null,null);}
                for(ContentValues cv:prepared){
                    if("inventory_usage".equals(cv.getAsString("module"))){
                        JSONObject payload=new JSONObject(cv.getAsString("payload"));
                        ContentValues uv=new ContentValues();uv.put("day",cv.getAsString("day"));uv.put("flour_bags",payload.getLong("flour_bags"));
                        uv.put("material_usage",payload.optJSONObject("material_usage")!=null?payload.optJSONObject("material_usage").toString():"{}");
                        db.insertWithOnConflict("inventory_usage",null,uv,SQLiteDatabase.CONFLICT_REPLACE);
                    }else db.insertWithOnConflict("records",null,cv,SQLiteDatabase.CONFLICT_REPLACE);
                }
                if(ownTransaction)db.setTransactionSuccessful();
            }finally{if(ownTransaction)db.endTransaction();}
            return prepared.size();
        }

    }
}
