package com.mohammedmustafa.almizan.bakery;

import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import java.math.BigInteger;
import java.math.RoundingMode;

/** Stock unit costs are stored as integer minor units in the establishment base currency. */
final class BakeryStockCost {
    private BakeryStockCost() {}

    static String baseCurrency(SQLiteDatabase db) {
        Cursor c=db.rawQuery("SELECT base_currency FROM company_settings WHERE id=1",null);
        try {
            if(!c.moveToFirst()||c.getString(0)==null||c.getString(0).trim().isEmpty())
                throw new IllegalStateException("عملة المنشأة الأساسية غير معرفة");
            return c.getString(0).trim();
        } finally { c.close(); }
    }

    static int minorUnits(SQLiteDatabase db,String currency) {
        Cursor c=db.rawQuery("SELECT minor_units FROM currencies WHERE code=? AND active=1",new String[]{currency});
        try { if(!c.moveToFirst())throw new IllegalStateException("العملة غير مفعلة أو دقتها غير معرفة: "+currency);return c.getInt(0); }
        finally { c.close(); }
    }

    static long majorToMinor(long major,int scale) {
        if(major<0||scale<0||scale>4)throw new IllegalArgumentException("تكلفة المخزون غير صحيحة");
        return EnterpriseMath.toLongExact(BigInteger.valueOf(major).multiply(BigInteger.TEN.pow(scale)));
    }

    static String formatMajor(long amountMinor,int scale) {
        if(amountMinor<0||scale<0||scale>4)throw new IllegalArgumentException("تكلفة المخزون غير صحيحة");
        return new java.math.BigDecimal(amountMinor).movePointLeft(scale).stripTrailingZeros().toPlainString();
    }

    static long legacyUnitCostMinor(SQLiteDatabase db,String legacyMajor) {
        long major=LocalizedNumberParser.parseWhole(legacyMajor==null||legacyMajor.trim().isEmpty()?"0":legacyMajor.trim());
        return majorToMinor(major,minorUnits(db,baseCurrency(db)));
    }

    static long weightedAverage(long oldQty,long oldUnitCostMinor,long newQty,long newUnitCostMinor) {
        if(oldQty<0||newQty<=0||oldUnitCostMinor<0||newUnitCostMinor<0)
            throw new IllegalArgumentException("مدخلات متوسط تكلفة المخزون غير صحيحة");
        if(oldQty>Long.MAX_VALUE-newQty)throw new ArithmeticException("stock quantity overflow");
        long totalQty=oldQty+newQty;
        BigInteger numerator=BigInteger.valueOf(oldQty).multiply(BigInteger.valueOf(oldUnitCostMinor))
            .add(BigInteger.valueOf(newQty).multiply(BigInteger.valueOf(newUnitCostMinor)));
        BigInteger rounded=numerator.add(BigInteger.valueOf(totalQty/2)).divide(BigInteger.valueOf(totalQty));
        return EnterpriseMath.toLongExact(rounded);
    }

    static long[] purchaseRate(SQLiteDatabase db,String date,String transactionCurrency) {
        String base=baseCurrency(db);
        minorUnits(db,transactionCurrency);
        if(base.equals(transactionCurrency))return new long[]{1,1};
        Cursor rate=db.rawQuery("SELECT rate_num,rate_den FROM exchange_rates WHERE base_code=? AND quote_code=? AND effective_at<=? ORDER BY effective_at DESC,id DESC LIMIT 1",
            new String[]{transactionCurrency,base,date});
        try { if(rate.moveToFirst())return new long[]{rate.getLong(0),rate.getLong(1)}; }
        finally { rate.close(); }
        Cursor inverse=db.rawQuery("SELECT rate_num,rate_den FROM exchange_rates WHERE base_code=? AND quote_code=? AND effective_at<=? ORDER BY effective_at DESC,id DESC LIMIT 1",
            new String[]{base,transactionCurrency,date});
        try {
            if(inverse.moveToFirst())return new long[]{inverse.getLong(1),inverse.getLong(0)};
        } finally { inverse.close(); }
        throw new IllegalStateException("لا يوجد سعر صرف معتمد من "+transactionCurrency+" إلى "+base+" بتاريخ "+date);
    }

    static long purchaseUnitCostInBaseMinor(SQLiteDatabase db,String date,String transactionCurrency,long unitCostMinor) {
        String base=baseCurrency(db);
        long[] rate=purchaseRate(db,date,transactionCurrency);
        return EnterpriseMath.convertMinorUnits(unitCostMinor,rate[0],rate[1],
            minorUnits(db,transactionCurrency),minorUnits(db,base));
    }

    static long unitCostMinor(SQLiteDatabase db,JSONObject stock,String item,String legacyMajor) {
        JSONObject costs=stock.optJSONObject("unit_cost_minor");
        if(costs!=null&&costs.has(item)) {
            long value=costs.optLong(item,-1);
            if(value<0)throw new IllegalStateException("تكلفة وحدة المخزون المخزنة غير صالحة للصنف "+item);
            return value;
        }
        return legacyUnitCostMinor(db,legacyMajor);
    }

    static JSONObject reconcileEditedPrices(JSONObject previous,String editedRows,int scale) {
        JSONObject result=new JSONObject();
        JSONObject oldCosts=previous.optJSONObject("unit_cost_minor");
        if(oldCosts!=null) {
            java.util.Iterator<String> keys=oldCosts.keys();
            while(keys.hasNext()){String key=keys.next();try{result.put(key,oldCosts.getLong(key));}catch(Exception e){throw new IllegalStateException("تعذر قراءة تكلفة المخزون المحفوظة",e);}}
        }
        java.util.Map<String,String> oldPrices=new java.util.HashMap<>();
        String oldRows=previous.optString("items_rows","");
        for(String line:oldRows.replace("\\r","").split("\\n")) {
            String[] p=line.split("\\|",-1);
            if(p.length>=4)oldPrices.put(p[0].trim(),p[3].trim());
        }
        for(String line:(editedRows==null?"":editedRows).replace("\\r","").split("\\n")) {
            if(line.trim().isEmpty())continue;
            String[] p=line.split("\\|",-1);
            if(p.length<4)throw new IllegalArgumentException("صيغة صنف المخزون غير مكتملة");
            String name=p[0].trim(),price=p[3].trim();
            String old=oldPrices.get(name);
            if(old==null||!old.equals(price)) {
                long minor=LocalizedNumberParser.parseScaled(price,scale);
                try{result.put(name,minor);}
                catch(Exception e){throw new IllegalArgumentException("سعر وحدة غير صالح للصنف "+name,e);}
            } else if(!result.has(name)) {
                long major=LocalizedNumberParser.parseWhole(price);
                try{result.put(name,majorToMinor(major,scale));}
                catch(Exception e){throw new IllegalArgumentException("سعر وحدة غير صالح للصنف "+name,e);}
            }
        }
        return result;
    }
}
