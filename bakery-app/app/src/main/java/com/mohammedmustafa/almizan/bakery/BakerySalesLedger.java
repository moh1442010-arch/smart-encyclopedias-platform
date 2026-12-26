package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Atomically saves bakery window/distribution records and their daily sales journal. */
final class BakerySalesLedger {
    private BakerySalesLedger() {}
    static final class Totals {
        final long cash,bank,receivable,revenue;
        Totals(long cash,long bank,long receivable){this.cash=cash;this.bank=bank;this.receivable=receivable;this.revenue=add(add(cash,bank),receivable);}
        boolean same(Totals o){return o!=null&&cash==o.cash&&bank==o.bank&&receivable==o.receivable&&revenue==o.revenue;}
    }
    static Totals summarize(JSONObject window,JSONObject distribution) {
        long cash=nonNegative(window.optString("cash","0"),"نقد الشباك");
        long debt=nonNegative(window.optString("debt","0"),"ديون الشباك");
        long bank=windowBank(window);long[] d=distributionTotals(distribution.optString("rows",""));
        return new Totals(add(cash,d[0]),add(bank,d[1]),add(debt,d[2]));
    }
    static long[] distributionTotals(String raw) {
        long cash=0,bank=0,debt=0;if(raw==null||raw.trim().isEmpty())return new long[]{0,0,0};
        for(String line:raw.replace("\\r","").split("\\n")) {
            if(line.trim().isEmpty())continue;String[] p=line.split("\\|",-1);
            if(p.length<4)throw new IllegalArgumentException("سطر توزيع غير مكتمل؛ راجع بيانات العميل والمبالغ");
            nonNegative(p[1],"كمية التوزيع");
            long c,b,d;
            if(p.length>=7){c=nonNegative(p[2],"نقد التوزيع");b=nonNegative(p[3],"بنكك التوزيع");d=nonNegative(p[5],"ديون التوزيع");nonNegative(p[6],"فرق سعر التوزيع");if(b>0&&p[4].trim().isEmpty())throw new IllegalArgumentException("رقم عملية بنكك مطلوب في التوزيع");}
            else if(p.length>=6){c=nonNegative(p[2],"نقد التوزيع");d=nonNegative(p[3],"ديون التوزيع");b=nonNegative(p[4],"بنكك التوزيع");nonNegative(p[5],"فرق سعر التوزيع");}
            else if(p.length>=5){c=nonNegative(p[2],"نقد التوزيع");d=nonNegative(p[3],"ديون التوزيع");b=0;nonNegative(p[4],"فرق سعر التوزيع");}
            else {c=0;d=nonNegative(p[2],"قيمة بيع التوزيع القديم");b=0;nonNegative(p[3],"فرق سعر التوزيع");}
            cash=add(cash,c);bank=add(bank,b);debt=add(debt,d);
        }
        return new long[]{cash,bank,debt};
    }
    private static long windowBank(JSONObject w) {
        String transfers=w.optString("bank_transfers","");
        if(transfers.trim().isEmpty()){return nonNegative(w.optString("bank","0"),"بنكك الشباك");}
        long total=0;for(String line:transfers.replace("\\r","").split("\\n")){if(line.trim().isEmpty())continue;String[] p=line.split("\\|",-1);if(p.length<2||p[1].trim().isEmpty())throw new IllegalArgumentException("رقم عملية بنكك غير مكتمل");total=add(total,nonNegative(p[0],"تحويل بنكك"));}return total;
    }
    static void save(SQLiteDatabase db,String date,String module,JSONObject payload,String actor,String branch) {
        if(db==null||payload==null||!validDate(date)||!("window".equals(module)||"distribution".equals(module)))throw new IllegalArgumentException("بيانات مبيعات المخبز غير مكتملة");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try{PermissionService.requirePermission(db,actor,branch,"SALES_CREATE");putRecord(db,date,module,payload);reconcile(db,date,actor,branch);if(own)db.setTransactionSuccessful();}
        finally{if(own)db.endTransaction();}
    }
    static void delete(SQLiteDatabase db,String date,String module,String actor,String branch) {
        if(db==null||!validDate(date)||!("window".equals(module)||"distribution".equals(module)))throw new IllegalArgumentException("بيانات حذف مبيعات المخبز غير صحيحة");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try{PermissionService.requirePermission(db,actor,branch,"SALES_VOID");db.delete("records","day=? AND module=?",new String[]{date,module});reconcile(db,date,actor,branch);if(own)db.setTransactionSuccessful();}
        finally{if(own)db.endTransaction();}
    }
    private static void putRecord(SQLiteDatabase db,String date,String module,JSONObject payload) {
        ContentValues row=new ContentValues();row.put("day",date);row.put("module",module);row.put("payload",payload.toString());row.put("updated_at",System.currentTimeMillis());db.insertWithOnConflict("records",null,row,SQLiteDatabase.CONFLICT_REPLACE);
    }
    private static JSONObject record(SQLiteDatabase db,String date,String module) {
        Cursor c=db.rawQuery("SELECT payload FROM records WHERE day=? AND module=?",new String[]{date,module});
        try{return c.moveToFirst()?new JSONObject(c.getString(0)):new JSONObject();}
        catch(Exception ex){throw new IllegalStateException("تعذر قراءة سجل "+module+" قبل الترحيل",ex);}finally{c.close();}
    }
    private static void reconcile(SQLiteDatabase db,String date,String actor,String branch) {
        Totals daily=summarize(record(db,date,"window"),record(db,date,"distribution"));
        String currency=baseCurrency(db);
        int minorUnits=currencyMinorUnits(db,currency);
        Totals next=new Totals(toMinorUnits(daily.cash,minorUnits),toMinorUnits(daily.bank,minorUnits),
            toMinorUnits(daily.receivable,minorUnits));
        long cash=0,bank=0,receivable=0,revision=0;String oldRef=null;
        Cursor c=db.rawQuery("SELECT revision,entry_ref,cash_minor,bank_minor,receivable_minor FROM bakery_sales_posting_state WHERE day=?",new String[]{date});
        try{if(c.moveToFirst()){revision=c.getLong(0);oldRef=c.isNull(1)?null:c.getString(1);cash=c.getLong(2);bank=c.getLong(3);receivable=c.getLong(4);}}finally{c.close();}
        if(new Totals(cash,bank,receivable).same(next))return;
        if(oldRef!=null&&!oldRef.trim().isEmpty()){
            PermissionService.requirePermission(db,actor,branch,"SALES_VOID");
            PermissionService.requirePermission(db,actor,branch,"JOURNAL_REVERSE");
            GeneralLedger.reverseAuthorized(db,oldRef,"BAK-REV-"+date.replace("-","")+"-R"+revision,date,actor);
        }
        String newRef=null;long newRevision=revision;
        if(next.revenue>0){
            newRevision=revision+1;newRef="BAK-SALES-"+date.replace("-","")+"-R"+newRevision;
            List<GeneralLedger.Line> lines=new ArrayList<>();
            if(next.cash>0)lines.add(new GeneralLedger.Line("1000",branch,currency,next.cash,0,1,1));
            if(next.bank>0)lines.add(new GeneralLedger.Line("1010",branch,currency,next.bank,0,1,1));
            if(next.receivable>0)lines.add(new GeneralLedger.Line("1100",branch,currency,next.receivable,0,1,1));
            lines.add(new GeneralLedger.Line("4000",branch,currency,0,next.revenue,1,1));
            GeneralLedger.postAuthorized(db,new GeneralLedger.Entry(newRef,"مبيعات المخبز اليومية — الشباك والتوزيع",date,"BAKERY_DAILY_SALES",date+":R"+newRevision,"bakery-daily-sales:"+date+":R"+newRevision,actor,lines),actor);
        }
        ContentValues state=new ContentValues();state.put("day",date);state.put("revision",newRevision);if(newRef==null)state.putNull("entry_ref");else state.put("entry_ref",newRef);
        state.put("cash_minor",next.cash);state.put("bank_minor",next.bank);state.put("receivable_minor",next.receivable);state.put("revenue_minor",next.revenue);state.put("updated_at",System.currentTimeMillis());
        db.insertWithOnConflict("bakery_sales_posting_state",null,state,SQLiteDatabase.CONFLICT_REPLACE);
    }
    private static String baseCurrency(SQLiteDatabase db){Cursor c=db.rawQuery("SELECT base_currency FROM company_settings WHERE id=1",null);try{if(!c.moveToFirst()||c.getString(0)==null||c.getString(0).trim().isEmpty())throw new IllegalStateException("عملة المنشأة الأساسية غير معرفة");return c.getString(0);}finally{c.close();}}
    private static int currencyMinorUnits(SQLiteDatabase db,String currency){
        Cursor c=db.rawQuery("SELECT minor_units FROM currencies WHERE code=? AND active=1",new String[]{currency});
        try{if(!c.moveToFirst())throw new IllegalStateException("العملة الأساسية غير مفعلة: "+currency);return c.getInt(0);}finally{c.close();}
    }
    static long toMinorUnits(long amount,int minorUnits){
        if(amount<0||minorUnits<0||minorUnits>4)throw new IllegalArgumentException("مبلغ أو دقة عملة غير صحيحة");
        try{java.math.BigInteger scaled=java.math.BigInteger.valueOf(amount).multiply(java.math.BigInteger.TEN.pow(minorUnits));
            if(scaled.compareTo(java.math.BigInteger.valueOf(Long.MAX_VALUE))>0)throw new ArithmeticException("overflow");
            return scaled.longValue();}
        catch(ArithmeticException ex){throw new ArithmeticException("تجاوز المبلغ الحد المسموح بعد تحويله إلى الوحدة الصغرى");}
    }
    private static long nonNegative(String raw,String label){if(raw==null||raw.trim().isEmpty())return 0;try{long n=LocalizedNumberParser.parseWhole(raw);if(n<0)throw new IllegalArgumentException(label+" لا يقبل قيمة سالبة");return n;}catch(NumberFormatException|ArithmeticException ex){throw new IllegalArgumentException(label+" يجب أن يكون عددًا صحيحًا",ex);}}
    private static long add(long a,long b){if((b>0&&a>Long.MAX_VALUE-b)||(b<0&&a<Long.MIN_VALUE-b))throw new ArithmeticException("تجاوز المبلغ الحد الرقمي");return a+b;}
    private static boolean validDate(String d){if(d==null||!d.matches("\\d{4}-\\d{2}-\\d{2}"))return false;java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US);f.setLenient(false);java.text.ParsePosition p=new java.text.ParsePosition(0);return f.parse(d,p)!=null&&p.getIndex()==d.length();}
}
