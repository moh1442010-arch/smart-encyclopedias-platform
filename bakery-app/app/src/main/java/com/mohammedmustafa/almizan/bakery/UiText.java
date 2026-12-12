package com.mohammedmustafa.almizan.bakery;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Offline Arabic/English UI dictionary. User-entered values and database records are never translated. */
public final class UiText {
    private static final String PREFS = "almizan_ui_preferences";
    private static final String KEY_LANGUAGE = "language";
    private static final Map<String,String> WORDS = new LinkedHashMap<>();
    private static final WeakHashMap<TextView,CharSequence> ORIGINAL = new WeakHashMap<>();
    static {
        String entries =
            "المحاسب الميزان للمخابز\tAl-Mizan Bakery Accounting\n" +
            "منظومة يومية متكاملة للمخبز — من رصيد الدقيق إلى الإنتاج والتحصيل وهامش الربح.\tComplete daily bakery operations: flour balances, production, collections and profit.\n" +
            "⌂ الرئيسية\t⌂ Home\n⌂ العودة إلى الرئيسية\t⌂ Back to Home\n⌂ العودة إلى مصنع الخبائز والحلويات والباسطة\t⌂ Back to Factory\n" +
            "↩ العودة إلى قائمة المخبز الرئيسية\t↩ Back to Bakery Menu\n↩ رجوع إلى الشاشة السابقة\t↩ Back\n" +
            "⌂ العودة إلى الرئيسية\t⌂ Back to Home\n" +
            "🖨️ طباعة الشاشة\t🖨️ Print Screen\n🖨️ طباعة الشاشة الحالية\t🖨️ Print Current Screen\n🖨️ طباعة شغل اليوم\t🖨️ Print Daily Work\n" +
            "🖨️ إعداد الطابعة والطباعة\t🖨️ Printer Settings\n🖨️ إعداد الطابعة / طباعة تقرير المصنع\t🖨️ Printer / Factory Report\n🖨️ طباعة تقرير المصنع\t🖨️ Print Factory Report\n" +
            "🖨️ طباعة سجل العملاء والموردين والحسابات\t🖨️ Print Parties and Bank Accounts\n" +
            "🏷️ بيانات المنشأة\t🏷️ Business Profile\nبيانات المنشأة\tBusiness Profile\nاسم المخبز أو المصنع\tBakery or Factory Name\nاسم المصنع\tFactory Name\nبيانات المصنع\tFactory Details\n" +
            "عملة المشروع الأساسية\tBase Currency\nكلمة المرور الجديدة — 6 أرقام على الأقل\tNew Password — at least 6 digits\nتأكيد كلمة المرور\tConfirm Password\n🔐 تسجيل الدخول\t🔐 Sign In\nدخول\tSign In\n" +
            "حفظ\tSave\nحفظ كلمة المرور\tSave Password\nإلغاء\tCancel\nإغلاق\tClose\nنعم\tYes\nلا\tNo\nبحث\tSearch\nبحث واختيار العميل\tFind Customer\nبحث واختيار المورد\tFind Supplier\n" +
            "📦 المخزن\t📦 Inventory\nالمخزن\tInventory\n1. مخزن المواد الخام ومستلزمات المصنع\t1. Raw Materials and Supplies\nمخزن الخامات\tRaw Materials Store\n" +
            "🥖 شغل اليوم\t🥖 Daily Production\n🥖 2. شغل اليوم والإنتاج\t🥖 2. Daily Production\n2. الإنتاج: اسم المنتج والكمية وسعر الوحدة\t2. Products and Unit Prices\n" +
            "👷 3. يومية العمال\t👷 3. Labour Records\nيومية العمال\tLabour Records\n" +
            "💵 4. الكاش وبيع الشباك\t💵 4. Counter Sales and Cash\nالنقد\tCash\nالكاش\tCash\nالديون\tCredit Sales\nتحويلات بنكك\tBankak Transfers\nسداد نقدي\tCash Payment\nسداد بنكك\tBankak Payment\nرقم العملية\tTransaction Reference\nمرجع بنكك\tBankak Reference\n" +
            "🚚 5. التوزيع\t🚚 5. Distribution\nالتوزيع\tDistribution\n🧾 6. منصرفات المحل\t🧾 6. Operating Expenses\nمنصرفات المحل\tShop Expenses\n♻️ 7. التالف\t♻️ 7. Waste\nالتالف\tWaste\n" +
            "🧮 8. المحاسب والحساب\t🧮 8. Accounts and Reconciliation\nالحسابات والأرصدة والتقارير\tAccounts, Balances and Reports\n🧮 9. حساب التشغيل والتكلفة\t🧮 9. Costing\nحساب التشغيل والتكلفة\tOperating Costing\nحساب التشغيل وهامش الربح\tOperating Cost and Profit Margin\n" +
            "🏭 مصنع الخبائز والحلويات والباسطة\t🏭 Bakery, Sweets and Basbousa Factory\nالمصنع\tFactory\n4. الإنتاج والتشغيل اليومي\t4. Production and Operations\n5. نقطة البيع\t5. Point of Sale\n5.1 مبيعات التوزيع\t5.1 Distribution Sales\n6. المصروفات والتالف\t6. Expenses and Waste\n7. حساب التشغيل والتكلفة\t7. Costing\n8. الحسابات والأرصدة والتقارير\t8. Accounts and Reports\n10. التقارير المالية والتحليل\t10. Financial Reports and Analysis\n9. مرتجعات المبيعات والأعمال تحت التشغيل وعكس القيود\t9. Sales Returns, Work in Progress and Reversals\n" +
            "3. الوصفات ومكونات الإنتاج\t3. Recipes and Production Components\nالوصفات ومكونات الإنتاج\tRecipes and Production Components\n" +
            "🗂️ نسخ احتياطي واستعادة البيانات\t🗂️ Backup and Restore\nنسخ احتياطي مستقل\tSeparate Backup\nتصدير / استعادة بياناتك\tExport / Restore Data\n" +
            "📘 الدليل الإرشادي الشامل\t📘 User Guide\nالأسئلة الشائعة\tFrequently Asked Questions\n❓ الأسئلة الشائعة وحلول المشكلات\t❓ FAQs and Troubleshooting\n" +
            "⬆️ التحقق من التحديثات وتنزيل أحدث إصدار\t⬆️ Check for Updates\n⬆️ تحديث المحاسب الميزان للمخابز\t⬆️ Al-Mizan Update\nالتحقق من التحديثات\tCheck for Updates\nفتح صفحة التحديث\tOpen Update Page\n" +
            "🔐 الاشتراك والأسعار والتفعيل\t🔐 Subscription and Activation\nعرض الباقات والاشتراك\tView Plans and Subscribe\nاختيار الباقة الشهرية\tChoose Monthly Plan\nاختيار الباقة السنوية\tChoose Annual Plan\nاختيار باقة الشراء مرة واحدة\tChoose One-time Purchase\n" +
            "🟢 الدعم الفني والتفعيل عبر واتساب\t🟢 WhatsApp Support and Activation\nتفعيل الاشتراك\tActivate Subscription\n🔑 تفعيل الاشتراك\t🔑 Activate Subscription\nتفعيل\tActivate\n" +
            "سجل عملاء وموردي المصنع\tFactory Customers and Suppliers\n👥 العملاء والموردون والحسابات البنكية\t👥 Customers, Suppliers and Bank Accounts\nالعملاء الأساسيون\tCustomers\nالموردون الأساسيون\tSuppliers\nاسم العميل\tCustomer Name\nاسم المورد\tSupplier Name\nرقم الهاتف\tPhone Number\nإجمالي المديونية\tOpening Balance\nقيمة الفاتورة\tInvoice Amount\nحفظ العميل\tSave Customer\nحفظ المورد والفاتورة الافتتاحية\tSave Supplier and Opening Invoice\nبحث عن عميل مسجل\tFind Existing Customer\nبحث عن مورد مسجل\tFind Existing Supplier\n" +
            "حسابات استقبال العملات وبيانات IBAN\tForeign Currency Accounts and IBAN\nاسم الحساب/صاحب الحساب\tAccount Holder\nاسم البنك\tBank Name\nرقم الحساب المحلي\tLocal Account Number\nحفظ الحساب البنكي\tSave Bank Account\nأسعار الصرف المؤرخة\tDated Exchange Rates\nبسط سعر الصرف\tExchange Rate Numerator\nمقام سعر الصرف\tExchange Rate Denominator\nتاريخ السريان YYYY-MM-DD\tEffective Date YYYY-MM-DD\nمصدر السعر\tRate Source\nحفظ سعر الصرف\tSave Exchange Rate\n" +
            "الصنف\tItem\nاسم الصنف\tItem Name\nالوحدة\tUnit\nوحدة القياس\tUnit of Measure\nالكمية\tQuantity\nالكمية المتاحة\tAvailable Quantity\nسعر الوحدة\tUnit Price\nسعر الوحدة SDG\tUnit Price (SDG)\nالتكلفة\tCost\nقيمة\tValue\nمبلغ\tAmount\nالرصيد\tBalance\n" +
            "اسم المنتج\tProduct Name\nاسم المنتج الجديد\tNew Product Name\nالتصنيف\tCategory\nسعر بيع الوحدة بالجنيه\tUnit Selling Price (SDG)\nحفظ المنتج وسعر الوحدة\tSave Product and Unit Price\nإضافة منتج\tAdd Product\nاسم المادة المطابق\tMatching Material\nكمية المادة لكل دفعة\tMaterial Quantity per Batch\nإضافة مكون للوصفة\tAdd Recipe Component\n" +
            "مرجع الدفعة (رقم فريد)\tBatch Reference (Unique)\nعدد الدفعات\tNumber of Batches\nالكمية السليمة المنتجة\tGood Quantity Produced\nأجور العمال لهذه الدفعة بالجنيه\tLabour Cost for this Batch (SDG)\nتكاليف تشغيل مباشرة أخرى بالجنيه\tOther Direct Costs (SDG)\nترحيل دفعة الإنتاج نهائياً\tPost Production Batch\n" +
            "العميل المختار من السجل\tSelected Customer\nالكمية المباعة\tQuantity Sold\nالمبلغ النقدي المستلم\tCash Received\nالمبلغ المحول عبر بنكك\tBankak Amount\nرقم عملية بنكك عند التحويل\tBankak Transaction Reference\nتسجيل البيع وترحيل الحسابات\tSave Sale and Post Accounts\nتحصيل مديونية سابقة\tCollect Previous Debt\nتسجيل التحصيل\tRecord Collection\n" +
            "بند المصروف\tExpense Item\nقيمة المصروف بالجنيه\tExpense Amount (SDG)\nطريقة السداد\tPayment Method\nحفظ المصروف\tSave Expense\nاسم المنتج التالف\tWasted Product\nكمية التالف\tWaste Quantity\nسبب التلف\tWaste Reason\nتسجيل التالف\tRecord Waste\n" +
            "أولاً — قائمة الدخل التشغيلية الموحدة\t1. Consolidated Operating Income Statement\nثانياً — التحصيلات والذمم\t2. Collections and Receivables\nثالثاً — الأرصدة والمخزون\t3. Balances and Inventory\nرابعاً — تفاصيل الإنتاج\t4. Production Details\n" +
            "مرتجعات المبيعات\tSales Returns\nالأعمال تحت التشغيل WIP\tWork in Progress (WIP)\nدفتر القيود وعكس القيد\tJournal and Reversal\nرقم الفاتورة\tInvoice Number\nكمية المرتجع\tReturn Quantity\nرد نقدي\tCash Refund\nرد بنكك\tBankak Refund\nسبب المرتجع\tReturn Reason\nحفظ المرتجع\tSave Return\n" +
            "مرجع أمر التشغيل الفريد\tUnique Work Order Reference\nالكمية المخططة\tPlanned Quantity\nبدء أمر التشغيل وصرف الخامات\tStart Work Order and Issue Materials\nالكمية المنتجة فعلياً\tActual Quantity Produced\nأجور الأمر\tWork Order Labour\nتكاليف صناعية غير مباشرة\tManufacturing Overhead\nترحيل مرحلة الإنتاج إلى مخزون المنتج التام\tPost Production Stage to Finished Goods\n" +
            "دفتر القيود\tJournal Entries\nمرجع القيد الفريد\tUnique Journal Reference\nشرح القيد\tJournal Description\nالحساب المدين\tDebit Account\nالحساب الدائن\tCredit Account\nالمبلغ\tAmount\nترحيل القيد\tPost Journal Entry\nإنشاء القيد العكسي\tCreate Reversal Entry\n" +
            "حفظ التقرير\tSave Report\nمشاركة التقرير\tShare Report\nتعديل بيانات التكلفة\tEdit Cost Data\nتكلفة المواد المستهلكة\tConsumed Materials Cost\nإجمالي تكلفة التشغيل\tTotal Operating Cost\nهامش الربح الحقيقي\tNet Operating Margin\nأجور العمال\tLabour\nمنصرفات التشغيل\tOperating Expenses\n" +
            "اسم المصنع\tFactory Name\nاسم الخامة الجديدة\tNew Material Name\nالوحدة الجديدة\tNew Unit\nالرصيد الافتتاحي\tOpening Balance\nتكلفة الوحدة بالجنيه السوداني\tUnit Cost (SDG)\nإضافة خامة مع الرصيد الافتتاحي والتكلفة\tAdd Material with Opening Balance and Cost\n" +
            "إضافة وارد مخزني\tAdd Stock Receipt\nحفظ فاتورة المورد وتحديث المخزون\tSave Supplier Invoice and Update Stock\nسداد مديونية مورد\tPay Supplier Balance\nحفظ سداد المورد\tSave Supplier Payment\nتسجيل استهلاك خامة خلال اليوم\tRecord Daily Material Usage\nكمية الاستهلاك اليومي\tDaily Usage Quantity\nتسجيل الاستهلاك وخصمه من رصيد المخزن\tRecord Usage and Deduct from Stock\n" +
            "الرئيسية\tHome\nالإصدار المثبت\tInstalled Version\nالتاريخ\tDate\nالمنشأة\tBusiness\nالمخبز\tBakery\nالمورد المختار\tSelected Supplier\nالعميل المختار\tSelected Customer\n";
        for (String line : entries.split("\\n")) {
            int tab = line.indexOf('\\t');
            if (tab > 0) WORDS.put(line.substring(0, tab), line.substring(tab + 1));
        }
    }

    private UiText() {}
    public static boolean isEnglish(Context c) {
        return "en".equals(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, "ar"));
    }
    public static void toggle(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        p.edit().putString(KEY_LANGUAGE, isEnglish(c) ? "ar" : "en").apply();
    }
    public static String languageButtonLabel(Context c) { return isEnglish(c) ? "العربية" : "English"; }
    public static String translate(Context c, String value) {
        if (value == null || value.isEmpty()) return value;
        boolean en = isEnglish(c);
        if (!en) return value;
        String exact = WORDS.get(value);
        if (exact != null) return exact;
        String result = value;
        for (Map.Entry<String,String> entry : WORDS.entrySet()) {
            if (entry.getKey().length() > 2 && result.contains(entry.getKey()))
                result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }
    public static void apply(Activity activity, View root) {
        boolean en = isEnglish(activity);
        if (root != null) root.setLayoutDirection(en ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        applyTree(activity, root, en);
    }
    private static void applyTree(Context context, View view, boolean en) {
        if (view == null) return;
        if (view instanceof TextView) {
            TextView tv = (TextView)view;
            if (!(tv instanceof EditText)) {
                CharSequence current = tv.getText();
                CharSequence original = ORIGINAL.get(tv);
                if (original == null || (!current.toString().equals(translateFrom(original.toString(), true))
                        && !current.toString().equals(translateFrom(original.toString(), false)))) {
                    original = current;
                    ORIGINAL.put(tv, original);
                }
                String rendered = translateFrom(original == null ? "" : original.toString(), en);
                if (!current.toString().equals(rendered)) tv.setText(rendered);
            }
            if (view instanceof EditText) {
                CharSequence hint = ((EditText)view).getHint();
                if (hint != null) ((EditText)view).setHint(translateFrom(hint.toString(), en));
            }
            CharSequence desc = view.getContentDescription();
            if (desc != null) view.setContentDescription(translateFrom(desc.toString(), en));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i=0;i<group.getChildCount();i++) applyTree(context, group.getChildAt(i), en);
        }
    }
    private static String translateFrom(String value, boolean en) {
        if (value == null || value.isEmpty()) return value;
        if (en) {
            String exact = WORDS.get(value);
            if (exact != null) return exact;
            String result = value;
            for (Map.Entry<String,String> entry : WORDS.entrySet()) {
                if (entry.getKey().length() > 2 && result.contains(entry.getKey()))
                    result = result.replace(entry.getKey(), entry.getValue());
            }
            return result;
        }
        String result = value;
        for (Map.Entry<String,String> entry : WORDS.entrySet()) {
            if (entry.getKey().length() > 2 && result.contains(entry.getValue()))
                result = result.replace(entry.getValue(), entry.getKey());
        }
        for (Map.Entry<String,String> entry : WORDS.entrySet()) if (entry.getValue().equals(result)) return entry.getKey();
        return result;
    }
}
