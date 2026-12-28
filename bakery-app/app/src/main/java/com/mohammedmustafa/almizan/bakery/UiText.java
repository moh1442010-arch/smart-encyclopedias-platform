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

        entries +=
            "التجربة المجانية مفعّلة\tFree trial active\n" +
            "انتهت التجربة المجانية. يلزم تفعيل باقة للوصول إلى الدفاتر. بياناتك المحلية لا تُحذف.\tYour free trial has ended. Activate a plan to access the ledgers. Your local data remains saved.\n" +
            "بعد إكمال 7 أيام ستظهر شاشة الاشتراك، وتبقى بياناتك محفوظة دون حذف.\tAfter the 7-day trial, the subscription screen appears. Your data remains saved.\n" +
            "انتهت التجربة أو لا يوجد ترخيص ساري. بياناتك محفوظة؛ يرجى التفعيل للمتابعة.\tThe trial ended or no valid licence exists. Your data is saved. Activate to continue.\n" +
            "التجربة المجانية: \tFree trial: \n يوم متبقٍ — البيانات محفوظة محليًا\t days remaining — data saved locally\n" +
            "تعذر فتح الصفحة الرئيسية بعد تسجيل الدخول.\tCould not open the home screen after sign-in.\n" +
            "⚠️ تعذر فتح التطبيق\t⚠️ Could not open the app\n" +
            "تم تسجيل الخطأ بدل إغلاق التطبيق فجأة. لم تُحذف بيانات الدفاتر. أرسل التقرير للدعم لتحديد السبب بدقة.\tThe error was logged instead of closing the app. Ledger data was not deleted. Send the report to support for diagnosis.\n" +
            "إرسال تقرير الخطأ عبر واتساب\tSend Error Report via WhatsApp\n" +
            "إعادة محاولة فتح الصفحة الرئيسية\tRetry Opening Home\n" +
            "ابدأ إعداد منشأتك. أدخل اسم المخبز أو المصنع كما سيظهر في الشاشات والفواتير والتقارير، ثم اختر عملة الدفاتر الأساسية وأنشئ كلمة المرور.\tSet up your business. Enter the bakery or factory name, choose the ledger base currency, and create a password.\n" +
            "كلمة المرور غير صحيحة\tIncorrect password\n" +
            "كلمتا المرور غير متطابقتين\tPasswords do not match\n" +
            "أدخل 6 أرقام على الأقل\tEnter at least 6 digits\n" +
            "تم إنشاء كلمة المرور. احفظها في مكان آمن.\tPassword created. Keep it in a safe place.\n" +
            "انسخ رمز التفعيل كاملًا كما وصلك من إدارة الميزان، من أول حرف إلى آخر حرف. \tCopy the complete activation code exactly as received from Al-Mizan administration. \n" +
            "الصق رمز التفعيل كاملًا هنا\tPaste the full activation code here\n" +
            "لصق الرمز من الحافظة\tPaste Code from Clipboard\n" +
            "الحافظة لا تحتوي على رمز نصي.\tThe clipboard does not contain text.\n" +
            "تعذر التحقق من الترخيص على هذا الجهاز. تواصل مع الدعم دون حذف بياناتك.\tCould not verify the licence on this device. Contact support without deleting your data.\n" +
            "تم تفعيل الاشتراك والتحقق من الرمز. سجّل الدخول للمتابعة.\tSubscription activated and code verified. Sign in to continue.\n" +
            "سيظهر الاسم في رأس الشاشات والمطبوعات.\tThis name appears in screen headers and printouts.\n" +
            "التجربة المجانية مفعّلة — متبقٍ \tFree trial active — \n" +
            "📊 ملخص المخبز لهذا اليوم\t📊 Bakery Summary for Today\n" +
            "📦 رصيد الدقيق\t📦 Flour Balance\n" +
            "المتبقي بعد خصم شغل اليوم\tRemaining after today's production\n" +
            "خصم آلي من الرصيد\tAutomatic stock deduction\n" +
            "قيمة الإنتاج\tProduction Value\n" +
            "فتح القسم  ←\tOpen Section →\n" +
            "تعذر تجهيز المخزون للتحرير؛ لم تُمسح أي بيانات.\tCould not prepare inventory for editing. No data was deleted.\n" +
            "＋ إضافة مادة للمخزون\t＋ Add Inventory Item\n" +
            "المعدات (اختياري)\tEquipment (Optional)\n" +
            "ملاحظات المخزن\tInventory Notes\n" +
            "حفظ جدول المخزون\tSave Inventory Table\n" +
            "حُفظ جدول المواد ومعدلات الاستهلاك. سيُخصم الاستخدام عند حفظ شغل اليوم.\tMaterials and usage rates saved. Usage will be deducted when daily production is saved.\n" +
            "لم يُحفظ المخزون: \tInventory not saved: \n" +
            "＋ إضافة عامل\t＋ Add Worker\n" +
            "ملاحظات يومية العمال\tWorker Daily Notes\n" +
            "حفظ الجدول\tSave Table\n" +
            "تم حفظ جدول العمال المسطّر.\tWorker table saved.\n" +
            "لم يُحفظ جدول العمال: \tWorker table not saved: \n" +
            "＋ إضافة تحويل بنكك\t＋ Add Bankak Transfer\n" +
            "إجمالي بنكك: 0\tBankak Total: 0\n" +
            "راجع مبالغ بنكك\tReview Bankak Amounts\n" +
            "تم حفظ تحويلات الشباك.\tCounter transfers saved.\n" +
            "تعذر الحفظ: \tCould not save: \n" +
            "كل عميل في صف مستقل. أدخل النقدي وبنكك ورقم العملية والديون وفرق السعر. العملاء الثابتون محفوظون للاستخدام المتكرر.\tEnter each customer on a separate row with cash, Bankak, reference, credit and price difference. Saved customers can be reused.\n" +
            "إدارة العملاء الأساسيين\tManage Customers\n" +
            "＋ إضافة عميل\t＋ Add Customer\n" +
            "تم حفظ بيانات التوزيع.\tDistribution data saved.\n" +
            "تعذر حفظ التوزيع: \tCould not save distribution: \n" +
            "شغل اليوم — أدخل عدد جوالات الشغل، وعدد الأرغفة التي تساوي 1,000 جنيه. سجّل كل قطعية في صف مستقل؛ الإجمالي وقيمة الإنتاج يُحسبان تلقائيًا ويُحفظان مع التاريخ.\tDaily production: enter flour sacks used and loaves per SDG 1,000. Enter each batch separately; totals and production value are calculated and saved by date.\n" +
            "عدد شغل اليوم (جوال دقيق)\tToday's Production (Flour Sacks)\n" +
            "إجمالي الرغيف المنتج: 0 رغيف\tTotal Loaves Produced: 0\n" +
            "إجمالي الرغيف المنتج من جميع القطعيات: \tTotal Loaves from All Batches: \n" +
            "＋ إضافة قطعية\t＋ Add Production Batch\n" +
            "ملاحظات شغل اليوم\tDaily Production Notes\n" +
            "🖨️ طباعة البيانات\t🖨️ Print Data\n" +
            "حفظ شغل اليوم\tSave Daily Production\n" +
            "تم حفظ شغل اليوم والقطعيات وتحديث المخزون والتكلفة. إجمالي الإنتاج \tDaily production and batches saved; inventory and cost updated. Total production: \n" +
            "تعذر حفظ بيانات شغل اليوم: \tCould not save daily production: \n" +
            "مسح خانات هذا القسم\tClear This Section\n" +
            "هل تريد مسح بيانات هذا القسم لهذا التاريخ؟\tDo you want to clear this section for this date?\n" +
            "نعم، امسح القسم\tYes, Clear Section\n" +
            "تم مسح القسم المحدد لهذا التاريخ فقط\tOnly the selected section for this date was cleared.\n" +
            "حفظ بيانات القسم\tSave Section Data\n" +
            "حُفظ جدول المخزون. راجع الكميات وأسعار الوحدات.\tInventory table saved. Review quantities and unit prices.\n" +
            "حُفظ شغل اليوم. تم تحديث رصيد الدقيق والتكلفة تلقائيًا.\tDaily production saved. Flour balance and cost were updated automatically.\n" +
            "حساب التشغيل وهامش الربح — \tOperating Cost and Profit Margin — \n" +
            "تعذر حساب هامش الربح. راجع التحصيل وكميات وأسعار مواد التشغيل وأجور العمال والمنصرفات.\tCould not calculate profit. Review collections, material quantities and prices, labour and expenses.\n" +
            "🧮 المحاسب والحساب — \t🧮 Accounts and Reconciliation — \n" +
            "لا يمكن اعتماد التسوية قبل اكتمال البيانات وتطابق الطرفين.\tReconciliation cannot be approved until all data is complete and both sides match.\n" +
            "تم حفظ ملخص التسوية المتوازنة لهذا التاريخ\tBalanced reconciliation summary saved for this date.\n" +
            "تعذر إتمام الحساب بسبب رقم كبير جدًا أو بيانات غير صحيحة. راجع المدخلات.\tCould not complete calculation because a value is too large or invalid. Review the inputs.\n" +
            "راجع البيانات\tReview Data\n" +
            "كل نسخة تخص نظاماً واحداً فقط. استعادة نسخة المخبز لا تغير المصنع، واستعادة نسخة المصنع لا تغير المخبز.\tEach backup belongs to one system only. Restoring a bakery backup does not change the factory, and vice versa.\n" +
            "تعذر فتح اختيار مكان حفظ النسخة\tCould not open backup save location.\n" +
            "تعذر فتح اختيار ملف النسخة الاحتياطية\tCould not open backup file picker.\n" +
            "كلمة مرور النسخة\tBackup Password\n" +
            "تم إنشاء نسخة مشفرة مستقلة لـ\tEncrypted backup created for\n" +
            "تعذر إنشاء النسخة المشفرة: \tCould not create encrypted backup: \n" +
            "نسخة قديمة غير مشفرة\tLegacy Unencrypted Backup\n" +
            "متابعة الاستيراد\tContinue Import\n" +
            "تعذر استيراد النسخة القديمة: \tCould not import legacy backup: \n" +
            "اختيار نظام الاستعادة\tChoose System to Restore\n" +
            "هذه نسخة قديمة أو لا تحدد النظام. اختر نظاماً واحداً فقط. لن تتغير بيانات النظام الآخر.\tThis backup is old or does not identify its system. Choose one system only. The other system's data will not change.\n" +
            "المصنع\tFactory\n" +
            "تعذرت استعادة المصنع: \tCould not restore factory: \n" +
            "تعذرت استعادة المخبز: \tCould not restore bakery: \n" +
            "اكتملت استعادة بيانات المخبز فقط: \tBakery data restored only: \n" +
            "اكتملت استعادة بيانات المصنع فقط. لم تتغير بيانات المخبز.\tFactory data restored only. Bakery data was not changed.\n" +
            "⬆️ تحديث المحاسب الميزان للمخابز\t⬆️ Update Al-Mizan Bakery\n" +
            "الإصدار المثبت: \tInstalled Version: \n" +
            "تعذر فتح صفحة التحديث. تحقق من اتصال الإنترنت ثم أعد المحاولة.\tCould not open update page. Check your internet connection and try again.\n" +
            "📘 الدليل الإرشادي الشامل — \t📘 Complete User Guide — \n" +
            "فتح الدليل\tOpen Guide\n" +
            "الاشتراك الشهري — 55,000 جنيه سوداني\tMonthly Subscription — SDG 55,000\n" +
            "الاشتراك السنوي — 550,000 جنيه سوداني\tAnnual Subscription — SDG 550,000\n" +
            "شراء مرة واحدة — 1,050,000 جنيه سوداني\tOne-time Purchase — SDG 1,050,000\n" +
            "معرّف هذا الجهاز لربط الاشتراك به:\tDevice ID for Subscription Binding:\n" +
            "📋 نسخ معرّف الجهاز لإرساله للدعم\t📋 Copy Device ID for Support\n" +
            "🔑 أدخل رمز التفعيل بعد موافقة الدعم\t🔑 Enter Activation Code after Support Approval\n" +
            "الدفع المحلي عبر بنكك — رقم الحساب: 1882224\tLocal Payment via Bankak — Account: 1882224\n" +
            "نسخ رقم حساب بنكك\tCopy Bankak Account\n" +
            "التحويل المصرفي الدولي — IBAN: SD8504018822240001\tInternational Bank Transfer — IBAN: SD8504018822240001\n" +
            "نسخ رقم IBAN\tCopy IBAN\n" +
            "متابعة إلى طلب الترخيص\tContinue to Licence Request\n" +
            "تعذر فتح بوابة الترخيص. تحقق من اتصال الإنترنت.\tCould not open the licensing portal. Check your internet connection.\n" +
            "تعذر فتح واتساب. الرقم: +249 121 851 285\tCould not open WhatsApp. Number: +249 121 851 285\n" +
            "مخزن المواد الخام ومستلزمات المصنع\tRaw Materials and Factory Supplies\n" +
            "ملخص أرصدة المخزن للعرض والمراجعة فقط. لإدخال البيانات استخدم حقول الوارد وإضافة الخامة أسفل الجدول. كل خانة إدخال مستقلة وقابلة للكتابة.\tInventory balances are shown for review. Use the receipt fields and Add Material form below to enter data. Each field is editable.\n" +
            "إضافة وارد مخزني — اكتب الكمية وسعر الوحدة في الحقول أدناه\tAdd Stock Receipt — Enter quantity and unit price below\n" +
            "بحث واختيار المورد\tFind Supplier\n" +
            "سعر الوحدة SDG\tUnit Price (SDG)\n" +
            "حفظ فاتورة المورد وتحديث المخزون\tSave Supplier Invoice and Update Inventory\n" +
            "اختر مورداً مسجلاً وأدخل الصنف والكمية والسعر والسداد\tSelect a registered supplier and enter item, quantity, price and payment.\n" +
            "تم حفظ فاتورة المورد\tSupplier invoice saved.\n" +
            "تم تحديث المخزون. هل تريد طباعة الفاتورة؟\tInventory updated. Would you like to print the invoice?\n" +
            "سداد مديونية مورد\tPay Supplier Balance\n" +
            "حفظ سداد المورد\tSave Supplier Payment\n" +
            "تسجيل استهلاك خامة خلال اليوم\tRecord Daily Material Usage\n" +
            "كمية الاستهلاك اليومي\tDaily Usage Quantity\n" +
            "تسجيل الاستهلاك وخصمه من رصيد المخزن\tRecord Usage and Deduct from Inventory\n" +
            "اسم الخامة الجديدة\tNew Material Name\n" +
            "الوحدة: كجم، جرام، لتر، مل، قطعة، طبق، كيس، جوال، صندوق أو وحدة أخرى\tUnit: kg, g, litre, ml, piece, tray, bag, sack, box or other\n" +
            "الرصيد الافتتاحي — اكتب الكمية\tOpening Balance — Enter Quantity\n" +
            "تكلفة الوحدة بالجنيه السوداني\tUnit Cost (SDG)\n" +
            "إضافة خامة مع الرصيد الافتتاحي والتكلفة\tAdd Material with Opening Balance and Cost\n" +
            "المنتجات الأساسية: باسطة، فطائر، خبائز، حلويات، بلح شام. يمكنك إضافة منتجات أخرى. الكمية المعروضة هي الرصيد الفعلي الناتج من الإنتاج.\tCore products include basbousa, pastries, baked goods, sweets and balah el-sham. Add more products. Displayed quantity is actual finished stock.\n" +
            "التصنيف: حلويات، خبائز، باسطة، فطائر...\tCategory: sweets, baked goods, basbousa, pastries...\n" +
            "وحدة بيع المنتج: قطعة، كجم، طبق، صينية، علبة، صندوق...\tSales unit: piece, kg, tray, pan, box...\n" +
            "أنشئ المنتج أولاً ثم أضف مكوناته. كمية المكون هي الكمية اللازمة لإنتاج دفعة واحدة.\tCreate the product first, then add its ingredients. Ingredient quantity is the amount required for one batch.\n" +
            "ترحيل الإنتاج النهائي ينفذ داخل معاملة واحدة، ويمنع خصم المواد أكثر من مرة عند إعادة المحاولة.\tFinal production posting runs in one transaction and prevents duplicate material deductions on retry.\n" +
            "الكمية يجب أن تكون أكبر من صفر\tQuantity must be greater than zero\n" +
            "تم ترحيل الإنتاج وخصم المواد وإضافة المنتج للمخزون\tProduction posted, materials deducted and finished goods added to stock.\n" +
            "تسجيل البيع وترحيل الحسابات\tRecord Sale and Post Accounts\n" +
            "تم حفظ فاتورة البيع\tSales invoice saved.\n" +
            "تحصيل مديونية سابقة\tCollect Previous Receivable\n" +
            "تم التحصيل وتخفيض مديونية العميل\tCollection recorded and customer balance reduced.\n" +
            "بند المصروف: إيجار، كهرباء، وقود، صيانة، أجور...\tExpense item: rent, electricity, fuel, maintenance, labour...\n" +
            "التالف من المنتج النهائي يخصم من مخزون المنتج ويسجل خسارة مرة واحدة.\tFinished goods waste is deducted from product stock and recorded once as a loss.\n" +
            "تقارير المصنع من ملخص محاسبي موحد. المبيعات تشمل النقد وبنكك والآجل في المخبز والتوزيع. التحصيل النقدي منفصل عن الإيراد.\tFactory reports use a consolidated accounting summary. Sales include cash, Bankak and credit. Cash collection is distinct from revenue.\n" +
            "هذه تقارير تشغيلية وليست حتى الآن ميزان مراجعة شاملاً أو قوائم مالية معيارية مكتملة. يجب استكمال ربط كل مصادر المخبز والتوزيع بالمركز المحاسبي قبل اعتماد تقارير المنشأة الموحدة.\tThese are operational reports, not yet a complete trial balance or standard financial statements. All bakery and distribution sources must be linked to the central ledger before consolidated statements are approved.\n" +
            "عمليات مستقلة تحفظ في قاعدة بيانات المصنع نفسها، وتعمل دون اتصال بالإنترنت.\tIndependent operations stored in the factory database and available offline.\n" +
            "أدخل رقم فاتورة البيع. يعيد النظام المخزون بتكلفة البضاعة الأصلية، ويحسب قيمة الرد التراكمية لمنع أخطاء التقريب. المبلغ المتبقي يخفض مديونية العميل.\tEnter the sales invoice number. Stock is restored at original cost; cumulative refunds prevent rounding errors. The remaining amount reduces customer debt.\n" +
            "يحوّل أمر التشغيل الخامات المصروفة إلى أعمال تحت التشغيل. يمكنك إكمال الإنتاج على مراحل؛ كل مرحلة تضيف الكمية والأجور والتكاليف وتحول تكلفتها إلى مخزون الإنتاج التام، ويظل رصيد الأمر المتبقي تحت التشغيل.\tA work order transfers issued materials to WIP. Complete production in stages; each stage adds output, labour and costs, then transfers its cost to finished goods. The remaining balance stays in WIP.\n" +
            "القيد المتوازن يتكون من طرف مدين وطرف دائن بالقيمة نفسها. يسمح بعكس القيود اليدوية فقط. قيود المرتجعات وWIP مرتبطة بمستندات مخزنية ولا تعكس من هذه الشاشة حتى لا تختلف الأرصدة.\tA balanced journal has equal debit and credit totals. Only manual entries can be reversed here. Returns and WIP entries are linked to inventory documents and must be reversed through their source documents.\n";
        entries +=
            "اسم المستخدم — owner للمالك\tUsername — owner for the business owner\n" +
            "أدخل الرقم السري الخاص بحسابك\tEnter your account PIN\n" +
            "أدخل اسم المستخدم والرقم السري المخصص لك. لكل موظف حساب مستقل.\tEnter your username and assigned PIN. Each employee has a separate account.\n" +
            "🔐 تسجيل دخول الموظفين\t🔐 Employee Sign-in\n" +
            "أدخل اسم المستخدم\tEnter username\n" +
            "أدخل رقمًا سريًا من 6 أرقام على الأقل\tEnter a PIN of at least 6 digits\n" +
            "اسم المستخدم أو الرقم السري غير صحيح، أو الحساب معطل\tUsername or PIN is incorrect, or the account is disabled\n" +
            "تعذر التحقق. أعد المحاولة.\tCould not verify. Try again.\n" +
            "المستخدم الحالي: \tCurrent user: \n" +
            "🔄 تسجيل الخروج وتبديل الموظف\t🔄 Sign Out and Switch Employee\n" +
            "سيتم قفل الدفاتر الحالية والعودة إلى تسجيل الدخول. هل تريد المتابعة؟\tThe current ledgers will be locked and you will return to sign-in. Continue?\n" +
            "تبديل المستخدم\tSwitch User\n" +
            "👥 إدارة حسابات الموظفين والأدوار\t👥 Employee Accounts and Roles\n" +
            "إدارة حسابات الموظفين\tEmployee Account Management\n" +
            "إنشاء موظف أو تحديث حسابه\tCreate Employee or Update Account\n" +
            "اسم الدخول بالإنجليزية\tUsername (English)\n" +
            "اسم الموظف الكامل\tEmployee Full Name\n" +
            "رقم سري جديد (اتركه فارغًا للإبقاء على الحالي)\tNew PIN (leave blank to keep current)\n" +
            "مدير\tManager\n" +
            "محاسب\tAccountant\n" +
            "أمين مخزن\tStorekeeper\n" +
            "كاشير\tCashier\n" +
            "مراجع\tAuditor\n" +
            "حفظ الموظف والدور\tSave Employee and Role\n" +
            "سياسة الحسابات: رقم سري من 6 إلى 32 رقمًا، لكل موظف اسم دخول مستقل، ولا يمكن تعطيل حساب المالك. الصلاحيات تطبق من طبقة البيانات.\tAccount policy: PINs must be 6–32 digits; each employee has a unique username; the owner cannot be disabled. Permissions are enforced in the data layer.\n" +
            "تم حفظ حساب الموظف وتعيين دوره.\tEmployee account and role saved.\n" +
            "الحسابات المسجلة\tRegistered Accounts\n" +
            "نشط\tActive\n" +
            "معطل\tDisabled\n" +
            "تعطيل الحساب\tDisable Account\n" +
            "إعادة تفعيل الحساب\tReactivate Account\n" +
            "تعطيل\tDisable\n" +
            "تفعيل\tEnable\n" +
            "حساب \tAccount \n" +
            "لا يمكن تعطيل حساب المالك أو حساب الجلسة الحالية\tCannot disable the owner or the current session account\n" +
            "لا تملك صلاحية إدارة الموظفين أو تعذر فتح الدفاتر: \tYou do not have permission to manage employees or the ledgers could not be opened: \n";
        entries +=
            "اسم المستخدم يجب أن يكون 3 إلى 32 حرفًا إنجليزيًا أو رقمًا، ولا يجوز استخدام owner\tUsername must be 3–32 English letters, numbers, dots, underscores or hyphens; owner is reserved.\n" +
            "أدخل اسم الموظف\tEnter employee name\n" +
            "الدور الوظيفي غير مسموح\tThis employee role is not allowed\n" +
            "أنشئ رقمًا سريًا من 6 إلى 32 رقمًا\tCreate a PIN containing 6–32 digits\n" +
            "الرقم السري يجب أن يتكون من 6 إلى 32 رقمًا\tPIN must contain 6–32 digits\n" +
            "تعذر إنشاء بيانات الرقم السري\tCould not create PIN credentials\n" +
            "حساب الموظف غير موجود في سجل المخبز\tEmployee account was not found in the bakery ledger\n" +
            "حساب الموظف معطل\tEmployee account is disabled\n" +
            "جلسة الموظف غير صالحة\tEmployee session is invalid\n" +
            "غير مصرح بتنفيذ العملية: \tNot authorized to perform this operation: \n" +
            "يجب تسجيل الدخول قبل تنفيذ العملية\tSign in before performing this operation\n" +
            "لا يوجد فرع نشط للجلسة\tNo active branch is assigned to this session\n" +
            "لا يمكن تعطيل حساب المالك\tThe owner account cannot be disabled\n" +
            "تعذر ربط كلمة مرور المالك بحساب الدفاتر\tCould not link the owner PIN to the ledger account\n" +
            "بيانات اعتماد المالك غير صالحة\tOwner credentials are invalid\n";
        entries +=
            "🖨️ إعداد الطابعة\t🖨️ Printer Setup\n" +
            "يمكنك استخدام خدمة طباعة Android أو الطباعة الحرارية المباشرة لطابعات ESC/POS المتوافقة عبر Bluetooth أو USB أو الشبكة المحلية. اختر 58 أو 80 مم. الأجهزة ذات البروتوكولات المغلقة تحتاج إلى خدمة الشركة المصنعة.\tUse Android Print Service or direct ESC/POS thermal printing over Bluetooth, USB, or local network. Choose 58 or 80 mm. Proprietary devices require their manufacturer's service.\n" +
            "طباعة Android\tAndroid Print\n" +
            "طباعة حرارية مباشرة\tDirect Thermal Print\n" +
            "الطباعة الحرارية ESC/POS\tESC/POS Thermal Printing\n" +
            "Bluetooth — طابعة مقترنة\tBluetooth — Paired Printer\n" +
            "USB — طابعة موصولة\tUSB — Connected Printer\n" +
            "Wi-Fi / LAN — عنوان IP\tWi-Fi / LAN — IP Address\n" +
            "اختيار عرض الورق\tSelect Paper Width\n" +
            "عرض الورق\tPaper Width\n" +
            "تم حفظ عرض الورق.\tPaper width saved.\n" +
            "لا توجد طابعات Bluetooth مقترنة. اقترن بالطابعة من إعدادات الهاتف أولاً.\tNo paired Bluetooth printers. Pair your printer in Android settings first.\n" +
            "اختر الطابعة المقترنة\tSelect Paired Printer\n" +
            "تعذر قراءة أجهزة Bluetooth: \tCould not read Bluetooth devices: \n" +
            "لم يتم العثور على طابعة USB ذات منفذ Bulk OUT. تحقق من كابل OTG والطاقة.\tNo USB printer with a Bulk OUT endpoint was found. Check the OTG cable and power.\n" +
            "اختر طابعة USB\tSelect USB Printer\n" +
            "طابعة الشبكة\tNetwork Printer\n" +
            "عنوان IP للطابعة مثل 192.168.1.50\tPrinter IP address, e.g. 192.168.1.50\n" +
            "المنفذ\tPort\n" +
            "أدخل عنوان IP ومنفذًا صحيحًا.\tEnter a valid IP address and port.\n" +
            "إرسال إلى الطابعة\tSend to Printer\n" +
            "خدمة الطباعة في Android\tAndroid Print Service\n" +
            "طابعة حرارية ESC/POS مباشرة\tDirect ESC/POS Thermal Printer\n" +
            "إرسال أمر الطباعة إلى الطابعة.\tPrint data sent to printer.\n" +
            "تم إرسال أمر الطباعة إلى عنوان الشبكة.\tPrint data sent to network printer.\n" +
            "تم إرسال أمر الطباعة عبر USB.\tPrint data sent over USB.\n" +
            "فشلت الطباعة عبر Bluetooth: \tBluetooth printing failed: \n" +
            "فشلت الطباعة عبر USB: \tUSB printing failed: \n" +
            "فشلت الطباعة عبر الشبكة: \tNetwork printing failed: \n" +
            "يلزم السماح بالاتصال بأجهزة Bluetooth\tBluetooth connection permission is required\n" +
            "لا يدعم هذا الهاتف Bluetooth\tThis phone does not support Bluetooth\n" +
            "Bluetooth غير متاح\tBluetooth is unavailable\n" +
            "لم تمنح إذن USB للطابعة.\tUSB printer permission was denied.\n" +
            "واجهة USB لا تعرض منفذ طباعة Bulk OUT\tUSB interface has no printer Bulk OUT endpoint\n" +
            "تعذر فتح جهاز USB\tCould not open USB device\n" +
            "تعذر حجز واجهة الطابعة\tCould not claim printer interface\n" +
            "انقطع إرسال بيانات الطباعة عبر USB\tUSB printer data transfer was interrupted\n" +
            "خدمة USB غير متاحة\tUSB service is unavailable\n" +
            "يلزم السماح بالاتصال بأجهزة Bluetooth.\tBluetooth connection permission is required.\n";
        entries +=
            "مشتريات تشغيلية مباشرة لا تخص المخزون (جنيه)\tDirect operating purchases excluding inventory (SDG)\n" +
            "فواتير مشتريات الموردين\tSupplier Purchase Invoices\n" +
            "سجّل كل فاتورة شراء للمورد الحالي. تُحدّث مديونية المورد ويُرحّل المخزون الخام والسداد داخل معاملة واحدة.\tRecord each supplier purchase invoice. The payable balance and raw-material inventory journal are updated atomically with payment.\n" +
            "اختر المورد أولاً\tSelect a supplier first\nحساب الطرف غير متاح\tParty account is unavailable\n" +
            "أدخل مبلغ السداد\tEnter the payment amount\n" +
            "سجّل المورد مرة واحدة. ثم استخدمه في فواتير الشراء وسداد المديونية.\tRegister each supplier once, then use the account for purchase invoices and payments.\n" +
            "اختر المورد\tSelect Supplier\nلم يتم اختيار مورد\tNo supplier selected\n" +
            "رقم فاتورة المورد\tSupplier Invoice Number\nالكمية بثلاث خانات عشرية\tQuantity (3 decimal places)\n" +
            "حفظ فاتورة الشراء وترحيلها\tSave Purchase Invoice and Post\n" +
            "تم حفظ فاتورة الشراء وترحيلها. رقم الفاتورة \tPurchase invoice saved and posted. Invoice number \n" +
            "لم تُحفظ فاتورة الشراء: \tPurchase invoice was not saved: \n" +
            "سداد مستحقات الموردين\tSettle Supplier Payables\n" +
            "اختر المورد المسجل. يُخصم السداد من رصيده ويُرحّل إلى الصندوق أو البنك والأستاذ العام في معاملة واحدة.\tSelect a registered supplier. The payment reduces the payable balance and posts to cash or bank and the general ledger in one transaction.\n" +
            "مبلغ السداد\tPayment Amount\nرقم عملية بنكك عند التحويل\tBankak Transfer Reference\n" +
            "بنكك / تحويل بنكي\tBankak / Bank Transfer\nحفظ سداد المورد وترحيله\tSave Supplier Payment and Post\n" +
            "تم حفظ سداد المورد وترحيله. رقم العملية \tSupplier payment saved and posted. Transaction number \n" +
            "لم يُحفظ سداد المورد: \tSupplier payment was not saved: \n" +
            "سجل العملاء والموردين والحسابات البنكية\tCustomers, Suppliers and Bank Accounts\n" +
            "سجّل العميل مرة واحدة. يظهر بعد ذلك في مؤشر البحث داخل شاشات البيع والتوزيع والتحصيل.\tRegister each customer once for reuse in sales, distribution and collections.\n" +
            "تم حفظ العميل برقم \tCustomer saved. ID: \nلم يُحفظ العميل: \tCustomer was not saved: \n" +
            "تم حفظ المورد برقم \tSupplier saved. ID: \nلم يُحفظ المورد: \tSupplier was not saved: \n" +
            "التسجيل أفقي: اسم العميل | الهاتف | إجمالي المديونية | نقدي | بنكك | رقم العملية | العملة. تُحفظ المديونية المتبقية بعد خصم السداد الافتتاحي. وتبقى التحصيلات اللاحقة في شاشة التحصيل.\tFields: customer name, phone, opening receivable, cash, Bankak, reference and currency. Remaining receivable is saved after opening payments.\n" +
            "التسجيل أفقي: اسم المورد | الهاتف | الصنف | الوحدة | الكمية | قيمة الفاتورة | نقدي | بنكك | رقم العملية | العملة. تحفظ الفاتورة الافتتاحية والمديونية المتبقية في سجل المورد.\tFields: supplier, phone, item, unit, quantity, invoice amount, cash, Bankak, reference and currency. The opening invoice and remaining payable are saved.\n" +
            "أضف بيانات الحساب البنكي التي تصدرها الجهة المصرفية. لا نضع أرقام IBAN افتراضية.\tEnter bank account details exactly as issued by the bank. No sample IBANs are inserted.\n" +
            "تم حفظ حساب الاستقبال.\tReceiving account saved.\nلم يُحفظ الحساب: \tAccount was not saved: \n" +
            "تم حفظ سداد المورد وترحيله. رقم العملية \tSupplier payment saved and posted. Transaction number \n" +
            "لم يُحفظ سداد المورد: \tSupplier payment was not saved: \n" +
            "تعذر فتح الطباعة: \tCould not open printing: \nتعذر عرض القائمة: \tCould not display list: \n" +
            "بيانات الرصيد الافتتاحي للمورد غير صحيحة\tSupplier opening balance data is invalid\n" +
            "عملة الرصيد الافتتاحي يجب أن تطابق عملة المورد\tOpening balance currency must match supplier currency\n" +
            "بيانات فاتورة الشراء غير مكتملة أو غير متوازنة\tSupplier invoice data is incomplete or unbalanced\n" +
            "راجع رقم عملية بنكك مع وسيلة السداد\tCheck the Bankak reference and payment method\n" +
            "المورد غير موجود أو غير نشط\tSupplier does not exist or is inactive\n" +
            "عملة الفاتورة يجب أن تطابق عملة المورد\tInvoice currency must match supplier currency\n" +
            "تجاوز رصيد المورد الحد الرقمي\tSupplier balance exceeds the numeric limit\n" +
            "تغير رصيد المورد أثناء حفظ الفاتورة؛ أعد المحاولة\tSupplier balance changed while saving. Please retry.\n" +
            "مبالغ فاتورة الشراء غير متوازنة\tSupplier invoice amounts do not balance\n" +
            "لا يوجد سعر صرف معتمد بتاريخ العملية من \tNo approved exchange rate on the transaction date from \n" +
            "تغير رصيد فاتورة المورد أثناء توزيع السداد\tSupplier invoice balance changed while allocating payment\n" +
            "تغير رصيد الطرف أثناء التسوية؛ أعد المحاولة\tParty balance changed during settlement. Please retry.\n";
        entries +=
            "أدخل رمز التفعيل المختصر الذي وصلك من الدعم. لا تحتاج إلى نسخ أي أكواد طويلة؛ سيتحقق التطبيق من الرمز والجهاز تلقائيًا.\tEnter the short activation code from support. No long code is needed; the app checks the code and device automatically.\n" +
            "يرتبط اشتراكك بهذا الهاتف تلقائيًا. لن تحتاج إلى نسخ معرّف الجهاز أو إرسال أكواد طويلة.\tYour subscription is linked to this phone automatically. No device ID or long code is needed.\n" +
            "أدخل رمز التفعيل المختصر\tEnter Short Activation Code\n" +
            "🔑 أدخل رمز التفعيل المختصر\t🔑 Enter Short Activation Code\n" +
            "تحقق وتفعيل\tVerify and Activate\n" +
            "جارٍ التحقق…\tVerifying…\n" +
            "أدخل الرمز المختصر بالشكل XXXX-XXXX-XXXX.\tEnter the short code in the format XXXX-XXXX-XXXX.\n" +
            "هذا الرمز صادر لجهاز آخر. تواصل مع الدعم لتصحيح ربط الجهاز.\tThis code was issued for another device. Contact support to correct the device binding.\n" +
            "انتهت صلاحية هذا الرمز. تواصل مع الدعم لإصدار رمز جديد.\tThis activation code has expired. Contact support for a new code.\n" +
            "تجاوزت عدد المحاولات. انتظر 15 دقيقة ثم حاول مجددًا.\tToo many attempts. Wait 15 minutes and try again.\n" +
            "الرمز غير صحيح أو استُخدم من قبل. راجع الرمز أو تواصل مع الدعم.\tThe code is invalid or already used. Check the code or contact support.\n" +
            "تم استلام الترخيص لكن تعذر التحقق من توقيعه أو بياناته. لم يتم تفعيل التطبيق.\tThe licence was received but its signature or details could not be verified. The app was not activated.\n" +
            "تعذر حفظ الترخيص والتحقق منه على هذا الجهاز. بياناتك لم تُحذف.\tThe licence could not be saved and verified on this device. Your data was not deleted.\n" +
            "تعذر الاتصال بخدمة التفعيل. تحقق من الإنترنت وحاول مرة أخرى.\tCould not connect to activation service. Check your internet and try again.\n" +
            "تم تفعيل اشتراكك بنجاح. سجّل الدخول للمتابعة.\tYour subscription was activated successfully. Sign in to continue.\n" +
            "تعذر التحقق من الترخيص. بياناتك محفوظة؛ تواصل مع الدعم.\tCould not verify the licence. Your data is saved; contact support.\n" +
            "🛡️ إدارة تراخيص تطبيقات العملاء\t🛡️ Customer App Licensing Center\n" +
            "مساحة العمل المحلية متاحة دون قفل تجريبي\tLocal workspace remains available without a trial lock\n";
        for (String line : entries.split("\\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0) WORDS.put(line.substring(0, tab), line.substring(tab + 1));
        }
    }

    private static java.util.List<Map.Entry<String,String>> orderedEntries() {
        java.util.ArrayList<Map.Entry<String,String>> list = new java.util.ArrayList<>(WORDS.entrySet());
        java.util.Collections.sort(list, (a,b) -> Integer.compare(b.getKey().length(), a.getKey().length()));
        return list;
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
        for (Map.Entry<String,String> entry : orderedEntries()) {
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
        view.setLayoutDirection(en ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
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
        for (Map.Entry<String,String> entry : orderedEntries()) if (entry.getValue().equals(result)) return entry.getKey();
        return result;
    }
}
