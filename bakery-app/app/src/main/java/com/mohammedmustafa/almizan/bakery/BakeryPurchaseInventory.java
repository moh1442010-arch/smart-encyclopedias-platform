package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Locale;

final class BakeryPurchaseInventory {
    private BakeryPurchaseInventory() {}

    static void receive(SQLiteDatabase db,String sourceType,String sourceId,String sourceLineId,
                        String date,String item,String unit,long quantityMilli,long totalMinor,
                        long unitCostMinor,String actor) {
        receive(db,sourceType,sourceId,sourceLineId,date,item,unit,quantityMilli,totalMinor,
            unitCostMinor,BakeryStockCost.baseCurrency(db),actor);
    }

    /** transactionCurrency is the supplier invoice currency; costs are converted at the dated rate into base minor units. */
    static void receive(SQLiteDatabase db,String sourceType,String sourceId,String sourceLineId,
                        String date,String item,String unit,long quantityMilli,long totalMinor,
                        long unitCostMinor,String transactionCurrency,String actor) {
        if(db==null||sourceType==null||sourceId==null||sourceLineId==null||date==null||
           !date.matches("\\d{4}-\\d{2}-\\d{2}")||item==null||item.trim().isEmpty()||
           unit==null||unit.trim().isEmpty()||quantityMilli<=0||totalMinor<0||unitCostMinor<0)
            throw new IllegalArgumentException("بيانات استلام المخزون غير صحيحة");
        if(quantityMilli%1000L!=0)throw new IllegalArgumentException("وحدة المخزون اليومية لا تدعم الكسور حاليًا؛ أدخل كمية صحيحة أو استخدم وحدة أصغر معتمدة");
        if(transactionCurrency==null||!transactionCurrency.matches("[A-Z]{3}"))throw new IllegalArgumentException("عملة فاتورة المورد غير صحيحة");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try {
            String baseCurrency=BakeryStockCost.baseCurrency(db);
            int baseScale=BakeryStockCost.minorUnits(db,baseCurrency);
            long[] fx=BakeryStockCost.purchaseRate(db,date,transactionCurrency);
            long baseUnitCostMinor=EnterpriseMath.convertMinorUnits(unitCostMinor,fx[0],fx[1],
                BakeryStockCost.minorUnits(db,transactionCurrency),baseScale);
            long baseTotalMinor=EnterpriseMath.convertMinorUnits(totalMinor,fx[0],fx[1],
                BakeryStockCost.minorUnits(db,transactionCurrency),baseScale);
            Cursor duplicate=db.rawQuery("SELECT 1 FROM bakery_inventory_receipts WHERE source_type=? AND source_id=? AND source_line_id=?",
                new String[]{sourceType,sourceId,sourceLineId});
            try{if(duplicate.moveToFirst())throw new IllegalStateException("تم استلام هذه الفاتورة في المخزون من قبل");}finally{duplicate.close();}
            Cursor future=db.rawQuery("SELECT 1 FROM records WHERE module='stock' AND day>? LIMIT 1",new String[]{date});
            try{if(future.moveToFirst())throw new IllegalStateException("لا يمكن ترحيل فاتورة شراء بتاريخ سابق بعد تسجيل أرصدة مخزون لاحقة");}finally{future.close();}
            Cursor stock=db.rawQuery("SELECT payload FROM records WHERE module='stock' AND day<=? ORDER BY day DESC LIMIT 1",new String[]{date});
            String payload;
            try{if(!stock.moveToFirst())throw new IllegalStateException("سجّل الرصيد الافتتاحي للمخزون قبل استلام مشتريات الموردين");payload=stock.getString(0);}
            finally{stock.close();}
            JSONObject record=parse(payload);
            String rows=record.optString("items_rows","").trim();
            if(rows.isEmpty())throw new IllegalStateException("سجل أصناف المخزون ووحداتها قبل استلام فاتورة المورد");
            StringBuilder out=new StringBuilder();int matches=0;
            String normalizedItem=item.trim().toLowerCase(Locale.ROOT);
            String normalizedUnit=unit.trim().toLowerCase(Locale.ROOT);
            long received=quantityMilli/1000L;
            for(String line:rows.replace("\r\n","\n").replace('\r','\n').split("\n")) {
                if(line.trim().isEmpty())continue;
                String[] parts=line.split("\\|",-1);
                if(parts.length<4)throw new IllegalStateException("صيغة صنف المخزون غير مكتملة");
                String name=parts[0].trim();String[] q=parts[1].trim().split("\\s+",2);
                if(q.length<2)throw new IllegalStateException("وحدة صنف المخزون غير محددة: "+name);
                if(name.toLowerCase(Locale.ROOT).equals(normalizedItem)) {
                    matches++;
                    if(!q[1].trim().toLowerCase(Locale.ROOT).equals(normalizedUnit))
                        throw new IllegalStateException("وحدة فاتورة المورد لا تطابق وحدة المخزون للصنف "+name);
                    long oldQty=parseWhole(q[0]);
                    long oldCostMinor=BakeryStockCost.unitCostMinor(db,record,name,parts[3].trim());
                    if(oldQty<0||oldCostMinor<0)throw new IllegalStateException("رصيد أو تكلفة مخزون سالبة للصنف "+name);
                    if(oldQty>0&&oldCostMinor<=0)throw new IllegalStateException("سعر تكلفة الرصيد الحالي غير مسجل للصنف "+name);
                    long next=checkedAdd(oldQty,received);
                    long weightedMinor=BakeryStockCost.weightedAverage(oldQty,oldCostMinor,received,baseUnitCostMinor);
                    JSONObject costs=record.optJSONObject("unit_cost_minor");
                    if(costs==null)costs=new JSONObject();
                    try{costs.put(name,weightedMinor);record.put("unit_cost_minor",costs);}
                    catch(org.json.JSONException ex){throw new IllegalStateException("تعذر حفظ تكلفة الوحدة الدقيقة",ex);}
                    long displayMajor=new BigDecimal(weightedMinor).divide(new BigDecimal(BigInteger.TEN.pow(baseScale)),0,RoundingMode.HALF_UP).longValueExact();
                    parts[1]=next+" "+q[1].trim();parts[3]=String.valueOf(displayMajor);
                    if(name.contains("دقيق")||"flour".equalsIgnoreCase(name))put(record,"flour",String.valueOf(next));
                }
                if(out.length()>0)out.append("\n");
                out.append(String.join(" | ",trim(parts)));
            }
            if(matches!=1)throw new IllegalStateException(matches==0?"الصنف غير موجود في سجل المخزون: "+item:"اسم الصنف مكرر في المخزون؛ وحّد سجل الصنف قبل الشراء");
            put(record,"items_rows",out.toString());
            ContentValues stockUpdate=new ContentValues();stockUpdate.put("day",date);stockUpdate.put("module","stock");
            stockUpdate.put("payload",record.toString());stockUpdate.put("updated_at",System.currentTimeMillis());
            db.insertWithOnConflict("records",null,stockUpdate,SQLiteDatabase.CONFLICT_REPLACE);
            ContentValues receipt=new ContentValues();receipt.put("source_type",sourceType);receipt.put("source_id",sourceId);
            receipt.put("source_line_id",sourceLineId);receipt.put("stock_date",date);receipt.put("item_name",item.trim());
            receipt.put("unit",unit.trim());receipt.put("quantity_milli",quantityMilli);receipt.put("total_minor",totalMinor);
            receipt.put("transaction_currency_code",transactionCurrency);receipt.put("fx_rate_num",fx[0]);receipt.put("fx_rate_den",fx[1]);
            receipt.put("base_total_minor",baseTotalMinor);receipt.put("base_unit_cost_minor",baseUnitCostMinor);
            receipt.put("created_at",System.currentTimeMillis());db.insertOrThrow("bakery_inventory_receipts",null,receipt);
            ContentValues audit=new ContentValues();audit.put("actor",actor==null?"":actor);audit.put("action","PURCHASE_STOCK_RECEIPT");
            audit.put("entity_type","SUPPLIER_INVOICE");audit.put("entity_ref",sourceType+":"+sourceId+":"+sourceLineId);
            audit.put("details","item="+item+";unit="+unit+";quantity_milli="+quantityMilli+";date="+date+";currency="+transactionCurrency+";fx="+fx[0]+"/"+fx[1]+";base_total_minor="+baseTotalMinor);
            audit.put("created_at",System.currentTimeMillis());db.insertOrThrow("enterprise_audit_log",null,audit);
            if(own)db.setTransactionSuccessful();
        }finally{if(own)db.endTransaction();}
    }

    private static JSONObject parse(String payload) {
        try{return new JSONObject(payload);}
        catch(org.json.JSONException e){throw new IllegalStateException("بيانات سجل المخزون غير صالحة",e);}
    }
    private static void put(JSONObject object,String key,String value) {
        try{object.put(key,value);}
        catch(org.json.JSONException e){throw new IllegalStateException("تعذر تحديث سجل المخزون",e);}
    }

    private static long checkedAdd(long a,long b) {
        if(a<0||b<0||a>Long.MAX_VALUE-b)throw new ArithmeticException("stock quantity overflow");
        return a+b;
    }

    private static long weightedAverage(long oldQty,long oldCost,long newQty,long newCost) {
        long totalQty=checkedAdd(oldQty,newQty);
        BigInteger total=BigInteger.valueOf(oldQty).multiply(BigInteger.valueOf(oldCost))
            .add(BigInteger.valueOf(newQty).multiply(BigInteger.valueOf(newCost)));
        BigInteger rounded=total.add(BigInteger.valueOf(totalQty/2)).divide(BigInteger.valueOf(totalQty));
        if(rounded.signum()<0||rounded.compareTo(BigInteger.valueOf(Long.MAX_VALUE))>0)
            throw new ArithmeticException("weighted stock cost overflow");
        return rounded.longValue();
    }
    private static long parseWhole(String value) {
        return new BigDecimal(value.trim()).setScale(0,RoundingMode.UNNECESSARY).longValueExact();
    }
    private static String[] trim(String[] values) {
        String[] out=new String[values.length];for(int i=0;i<values.length;i++)out[i]=values[i].trim();return out;
    }
}