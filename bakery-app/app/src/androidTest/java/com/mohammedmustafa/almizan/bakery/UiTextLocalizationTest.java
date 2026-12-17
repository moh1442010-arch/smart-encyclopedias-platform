package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class UiTextLocalizationTest {
    private Context context;
    private String previous;
    @Before public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        previous = context.getSharedPreferences("almizan_ui_preferences", Context.MODE_PRIVATE)
            .getString("language", "ar");
    }
    @After public void tearDown() {
        context.getSharedPreferences("almizan_ui_preferences", Context.MODE_PRIVATE)
            .edit().putString("language", previous).commit();
    }
    @Test public void translatesBakeryFactoryAndLedgerLabelsOffline() {
        context.getSharedPreferences("almizan_ui_preferences", Context.MODE_PRIVATE)
            .edit().putString("language", "en").commit();
        assertEquals("📦 Inventory", UiText.translate(context, "📦 المخزن"));
        assertEquals("🏭 Bakery, Sweets and Basbousa Factory",
            UiText.translate(context, "🏭 مصنع الخبائز والحلويات والباسطة"));
        assertEquals("Sales Returns", UiText.translate(context, "مرتجعات المبيعات"));
        assertEquals("Journal Entries", UiText.translate(context, "دفتر القيود"));
        assertEquals("Save Customer", UiText.translate(context, "حفظ العميل"));
        assertEquals("🔐 Employee Sign-in", UiText.translate(context, "🔐 تسجيل دخول الموظفين"));
        assertEquals("👥 Employee Accounts and Roles", UiText.translate(context, "👥 إدارة حسابات الموظفين والأدوار"));
        assertEquals("Username (English)", UiText.translate(context, "اسم الدخول بالإنجليزية"));
        assertEquals("Save Employee and Role", UiText.translate(context, "حفظ الموظف والدور"));
        assertEquals("Supplier Purchase Invoices", UiText.translate(context, "فواتير مشتريات الموردين"));
        assertEquals("Save Purchase Invoice and Post", UiText.translate(context, "حفظ فاتورة الشراء وترحيلها"));
        assertEquals("Supplier opening balance data is invalid", UiText.translate(context, "بيانات الرصيد الافتتاحي للمورد غير صحيحة"));
        assertEquals("🔄 Sign Out and Switch Employee", UiText.translate(context, "🔄 تسجيل الخروج وتبديل الموظف"));
    }
    @Test public void keepsArabicAsDefaultAndDoesNotTranslateUserEnteredText() {
        context.getSharedPreferences("almizan_ui_preferences", Context.MODE_PRIVATE)
            .edit().putString("language", "ar").commit();
        assertEquals("📦 المخزن", UiText.translate(context, "📦 المخزن"));
        assertEquals("محمد", UiText.translate(context, "محمد"));
    }
}
