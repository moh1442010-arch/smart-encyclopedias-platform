package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Revision-safe, atomic GL posting for bakery material usage, payroll, expenses and spoilage. */
final class BakeryOperatingLedger {
    private BakeryOperatingLedger() {}

    static void syncDaily(SQLiteDatabase db,String date,String module,String actor,String branch) {
        if(db==null||date==null||!date.matches("\\d{4}-\\d{2}-\\d{2}")||
           !("cuts".equals(module)||"workers".equals(module)||"expenses".equals(module)||"spoilage".equals(module)))
            throw new IllegalArgumentException("مصدر الترحيل التشغيلي غير صحيح");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try {
            long amount=amountFor(db,date,module);
            long revision=0;String oldRef=null;long oldAmount=0;
            Cursor state=db.rawQuery("SELECT revision,entry_ref,amount_minor FROM bakery_operational_posting_state WHERE day=? AND module=?",
                new String[]{date,module});
            try {if(state.moveToFirst()){revision=state.getLong(0);oldRef=state.isNull(1)?null:state.getString(1);oldAmount=state.getLong(2);}}
            finally {state.close();}
            if(oldAmount==amount){if(own)db.setTransactionSuccessful();return;}
            String requiredPermission="cuts".equals(module)||"spoilage".equals(module)?"INVENTORY_WRITE":
                "workers".equals(module)?"PAYROLL_POST":"EXPENSE_CREATE";
            PermissionService.requirePermission(db,actor,branch,requiredPermission);
            if(oldRef!=null&&!oldRef.trim().isEmpty()) {
                PermissionService.requirePermission(db,actor,branch,"JOURNAL_REVERSE");
                GeneralLedger.reverseAuthorized(db,oldRef,
                    "BAK-OPS-REV-"+module.toUpperCase(java.util.Locale.US)+"-"+date.replace("-","")+"-R"+revision,date,actor);
            }
            long nextRevision=revision;String nextRef=null;
            if(amount>0) {
                nextRevision=revision+1;
                nextRef="BAK-OPS-"+module.toUpperCase(java.util.Locale.US)+"-"+date.replace("-","")+"-R"+nextRevision;
                String currency=baseCurrency(db);List<GeneralLedger.Line> lines=new ArrayList<>();
                if("cuts".equals(module)) {
                    lines.add(line("5000",branch,currency,amount,0));
                    lines.add(line("1210",branch,currency,0,amount));
                } else if("workers".equals(module)) {
                    lines.add(line("5100",branch,currency,amount,0));
                    lines.add(line("2110",branch,currency,0,amount));
                } else if("expenses".equals(module)) {
                    lines.add(line("5200",branch,currency,amount,0));
                    lines.add(line("2130",branch,currency,0,amount));
                } else {
                    lines.add(line("5400",branch,currency,amount,0));
                    lines.add(line("5000",branch,currency,0,amount));
                }
                GeneralLedger.postAuthorized(db,new GeneralLedger.Entry(nextRef,
                    description(module,date),date,"BAKERY_OPERATIONS_"+module.toUpperCase(java.util.Locale.US),
                    date+":R"+nextRevision,"bakery-ops:"+module+":"+date+":R"+nextRevision,actor,lines),actor);
            }
            ContentValues row=new ContentValues();row.put("day",date);row.put("module",module);
            row.put("revision",nextRevision);if(nextRef==null)row.putNull("entry_ref");else row.put("entry_ref",nextRef);
            row.put("amount_minor",amount);row.put("updated_at",System.currentTimeMillis());
            db.insertWithOnConflict("bakery_operational_posting_state",null,row,SQLiteDatabase.CONFLICT_REPLACE);
            ContentValues audit=new ContentValues();audit.put("actor",actor);audit.put("action","BAKERY_OPERATION_POSTED");
            audit.put("entity_type","BAKERY_"+module.toUpperCase(java.util.Locale.US));audit.put("entity_ref",date);
            audit.put("details","amount_minor="+amount+", revision="+nextRevision);audit.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("enterprise_audit_log",null,audit);
            if(own)db.setTransactionSuccessful();
        } finally {if(own)db.endTransaction();}
    }

    private static long amountFor(SQLiteDatabase db,String date,String module) {
        JSONObject record=record(db,date,module);
        if("workers".equals(module)) {
            long total=0;
            for(String row:lines(record.optString("rows",""))) {
                String[] p=row.split("\\|",-1);if(p.length<4)throw new IllegalArgumentException("سطر أجور غير مكتمل");
                long count=whole(p[2],"عدد الشغل"),rate=whole(p[3],"أجرة الوحدة");
                total=add(total,multiply(count,rate));
            }
            return toMinor(db,total);
        }
        if("expenses".equals(module)) {
            long total=add(add(whole(record.optString("meals","0"),"وجبات العمال"),
                whole(record.optString("maintenance","0"),"الصيانة")),
                whole(record.optString("purchases","0"),"المشتريات"));
            for(String row:lines(record.optString("rows",""))) {
                String[] p=row.split("\\|",-1);if(p.length<2)throw new IllegalArgumentException("سطر منصرفات غير مكتمل");
                total=add(total,whole(p[1],"قيمة المنصرف"));
            }
            return toMinor(db,total);
        }
        if("cuts".equals(module)) return materialConsumptionCost(db,date);
        long spoiled=whole(record.optString("loaves","0"),"عدد التالف");
        if(spoiled==0)return 0;
        long produced=productionLoaves(record(db,date,"cuts"));
        if(produced<=0||spoiled>produced)throw new IllegalArgumentException("عدد التالف يجب ألا يتجاوز إنتاج اليوم");
        long costMinor=materialConsumptionCost(db,date);
        return divideRounded(BigInteger.valueOf(costMinor).multiply(BigInteger.valueOf(spoiled)),BigInteger.valueOf(produced));
    }

    private static long materialConsumptionCost(SQLiteDatabase db,String date) {
        JSONObject usage=new JSONObject();long legacyFlour=0;
        Cursor c=db.rawQuery("SELECT flour_bags,material_usage FROM inventory_usage WHERE day=?",new String[]{date});
        try {if(c.moveToFirst()){legacyFlour=c.getLong(0);usage=new JSONObject(c.getString(1));}}
        catch(Exception ex){throw new IllegalStateException("تعذر قراءة استهلاك المواد",ex);}finally{c.close();}
        if(usage.length()==0&&legacyFlour>0)try{usage.put("دقيق",legacyFlour);}catch(Exception ex){throw new IllegalStateException(ex);}
        if(usage.length()==0)return 0;
        JSONObject stock=record(db,date,"stock");String raw=stock.optString("items_rows","");
        if(raw.trim().isEmpty())throw new IllegalStateException("لا يمكن تقييم استهلاك المواد دون سجل مخزون وأسعار وحدات");
        long totalMinor=0;java.util.HashSet<String> found=new java.util.HashSet<>();
        for(String row:lines(raw)) {
            String[] p=row.split("\\|",-1);if(p.length<4)throw new IllegalArgumentException("سطر مخزون غير مكتمل لتقييم التكلفة");
            String name=p[0].trim();long used=usage.optLong(name,0);
            if(used<0)throw new IllegalArgumentException("كمية استهلاك سالبة");
            long unitCostMinor=BakeryStockCost.unitCostMinor(db,stock,name,p[3]);
            if(used>0&&unitCostMinor==0)throw new IllegalStateException("لا يمكن ترحيل استهلاك مادة دون تكلفة وحدة مسجلة: "+name);
            totalMinor=add(totalMinor,multiply(used,unitCostMinor));found.add(name);
        }
        java.util.Iterator<String> keys=usage.keys();
        while(keys.hasNext()){String name=keys.next();if(usage.optLong(name,0)>0&&!found.contains(name))
            throw new IllegalStateException("صنف مستهلك غير موجود في سجل المخزون: "+name);}
        return totalMinor;
    }

    private static long productionLoaves(JSONObject cuts) {
        String raw=cuts.optString("production_rows","");
        if(raw.trim().isEmpty())return whole(cuts.optString("total_loaves","0"),"إجمالي الإنتاج");
        long total=0;for(String row:lines(raw)){String[] p=row.split("\\|",-1);if(p.length<2)throw new IllegalArgumentException("سطر إنتاج غير مكتمل");total=add(total,whole(p[1],"عدد الأرغفة"));}
        return total;
    }
    private static JSONObject record(SQLiteDatabase db,String date,String module) {
        Cursor c=db.rawQuery("SELECT payload FROM records WHERE day=? AND module=?",new String[]{date,module});
        try{return c.moveToFirst()?new JSONObject(c.getString(0)):new JSONObject();}
        catch(Exception ex){throw new IllegalStateException("تعذر قراءة سجل "+module,ex);}finally{c.close();}
    }
    private static String[] lines(String raw) {
        if(raw==null||raw.trim().isEmpty())return new String[0];
        return raw.replace("\r","").split("\n");
    }
    private static long whole(String value,String label) {
        try{long n=LocalizedNumberParser.parseWhole(value==null||value.trim().isEmpty()?"0":value.trim());if(n<0)throw new IllegalArgumentException(label+" لا يقبل قيمة سالبة");return n;}
        catch(NumberFormatException|ArithmeticException ex){throw new IllegalArgumentException(label+" يجب أن يكون عددًا صحيحًا",ex);}
    }
    private static long toMinor(SQLiteDatabase db,long amount) {
        String currency=baseCurrency(db);Cursor c=db.rawQuery("SELECT minor_units FROM currencies WHERE code=? AND active=1",new String[]{currency});
        try{if(!c.moveToFirst())throw new IllegalStateException("دقة العملة الأساسية غير معرفة");return exact(BigInteger.valueOf(amount).multiply(BigInteger.TEN.pow(c.getInt(0))));}
        finally{c.close();}
    }
    private static String baseCurrency(SQLiteDatabase db) {
        Cursor c=db.rawQuery("SELECT base_currency FROM company_settings WHERE id=1",null);
        try{if(!c.moveToFirst()||c.getString(0)==null||c.getString(0).trim().isEmpty())throw new IllegalStateException("عملة المنشأة الأساسية غير معرفة");return c.getString(0);}
        finally{c.close();}
    }
    private static GeneralLedger.Line line(String account,String branch,String currency,long debit,long credit) {
        return new GeneralLedger.Line(account,branch,currency,debit,credit,1,1);
    }
    private static String description(String module,String date) {
        if("cuts".equals(module))return "تكلفة المواد المستهلكة في إنتاج المخبز — "+date;
        if("workers".equals(module))return "أجور عمال المخبز المستحقة — "+date;
        if("expenses".equals(module))return "مصروفات تشغيل المخبز المستحقة — "+date;
        return "تكلفة التالف في إنتاج المخبز — "+date;
    }
    private static long divideRounded(BigInteger n,BigInteger d) {
        BigInteger[] qr=n.divideAndRemainder(d);if(qr[1].shiftLeft(1).compareTo(d)>=0)qr[0]=qr[0].add(BigInteger.ONE);return exact(qr[0]);
    }
    private static long exact(BigInteger n) {if(n.signum()<0||n.compareTo(BigInteger.valueOf(Long.MAX_VALUE))>0)throw new ArithmeticException("تجاوز المبلغ الحد الرقمي");return n.longValue();}
    private static long add(long a,long b){return exact(BigInteger.valueOf(a).add(BigInteger.valueOf(b)));}
    private static long multiply(long a,long b){return exact(BigInteger.valueOf(a).multiply(BigInteger.valueOf(b)));}
}
