package com.mohammedmustafa.almizan.bakery;

import android.database.Cursor;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import java.util.ArrayList;
import java.util.List;

/** Atomic GL adapters for supplier invoices and customer/supplier settlement receipts. */
final class BakeryPartyLedger {
    private BakeryPartyLedger() {}

    static void postSupplierInvoice(SQLiteDatabase db,long invoiceId,String date,long total,
                                    long cash,long bank,long debt,String currency,
                                    String actor,String branch) {
        if(db==null||invoiceId<=0||total<=0||cash<0||bank<0||debt<0||
           cash>total||bank>total-cash||debt!=total-cash-bank)
            throw new IllegalArgumentException("بيانات فاتورة المورد غير متوازنة");
        long[] fx=rateToBase(db,currency,date);
        List<GeneralLedger.Line> lines=new ArrayList<>();
        lines.add(new GeneralLedger.Line("1210",branch,currency,total,0,fx[0],fx[1]));
        if(cash>0)lines.add(new GeneralLedger.Line("1000",branch,currency,0,cash,fx[0],fx[1]));
        if(bank>0)lines.add(new GeneralLedger.Line("1010",branch,currency,0,bank,fx[0],fx[1]));
        if(debt>0)lines.add(new GeneralLedger.Line("2000",branch,currency,0,debt,fx[0],fx[1]));
        String id=String.valueOf(invoiceId);
        GeneralLedger.postAuthorized(db,new GeneralLedger.Entry(
            "SUP-QINV-"+invoiceId,"شراء مواد من مورد — فاتورة "+invoiceId,date,
            "SUPPLIER_QUICK_INVOICE",id,"supplier-quick-invoice:"+id,actor,lines),actor);
    }

    static void postPartyPayment(SQLiteDatabase db,long paymentId,String partyType,String direction,
                                 long amount,String method,String currency,String date,
                                 String actor,String branch) {
        if(db==null||paymentId<=0||amount<=0||
           !("CUSTOMER".equals(partyType)||"SUPPLIER".equals(partyType))||
           !("RECEIPT".equals(direction)||"PAYMENT".equals(direction)))
            throw new IllegalArgumentException("بيانات تسوية الطرف غير صحيحة");
        boolean bank="BANK".equals(method)||"BANKAK".equals(method);
        if(!bank&&!"CASH".equals(method))throw new IllegalArgumentException("وسيلة السداد غير معروفة");
        String cashAccount=bank?"1010":"1000";
        long[] fx=rateToBase(db,currency,date);
        List<GeneralLedger.Line> lines=new ArrayList<>();
        if("CUSTOMER".equals(partyType)&&"RECEIPT".equals(direction)) {
            lines.add(new GeneralLedger.Line(cashAccount,branch,currency,amount,0,fx[0],fx[1]));
            lines.add(new GeneralLedger.Line("1100",branch,currency,0,amount,fx[0],fx[1]));
        } else if("SUPPLIER".equals(partyType)&&"PAYMENT".equals(direction)) {
            lines.add(new GeneralLedger.Line("2000",branch,currency,amount,0,fx[0],fx[1]));
            lines.add(new GeneralLedger.Line(cashAccount,branch,currency,0,amount,fx[0],fx[1]));
        } else {
            throw new IllegalArgumentException("اتجاه التسوية لا يتوافق مع نوع الطرف");
        }
        String id=String.valueOf(paymentId);
        GeneralLedger.postAuthorized(db,new GeneralLedger.Entry(
            "PARTY-PAY-"+paymentId,"تسوية "+("CUSTOMER".equals(partyType)?"تحصيل عميل":"سداد مورد"),
            date,"PARTY_SETTLEMENT",id,"party-settlement:"+id,actor,lines),actor);
    }

    private static long[] rateToBase(SQLiteDatabase db,String currency,String date) {
        if(currency==null||currency.trim().isEmpty()||date==null||!date.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new IllegalArgumentException("عملة أو تاريخ العملية غير صحيح");
        Cursor base=db.rawQuery("SELECT base_currency FROM company_settings WHERE id=1",null);
        String baseCurrency;
        try {if(!base.moveToFirst())throw new IllegalStateException("عملة المنشأة الأساسية غير معرفة");baseCurrency=base.getString(0);}
        finally {base.close();}
        if(currency.equals(baseCurrency))return new long[]{1,1};
        Cursor direct=db.rawQuery("SELECT rate_num,rate_den FROM exchange_rates WHERE base_code=? AND quote_code=? AND effective_at<=? ORDER BY effective_at DESC,id DESC LIMIT 1",
            new String[]{currency,baseCurrency,date});
        try {if(direct.moveToFirst())return new long[]{direct.getLong(0),direct.getLong(1)};}
        finally {direct.close();}
        Cursor inverse=db.rawQuery("SELECT rate_num,rate_den FROM exchange_rates WHERE base_code=? AND quote_code=? AND effective_at<=? ORDER BY effective_at DESC,id DESC LIMIT 1",
            new String[]{baseCurrency,currency,date});
        try {if(inverse.moveToFirst())return new long[]{inverse.getLong(1),inverse.getLong(0)};}
        finally {inverse.close();}
        throw new IllegalStateException("لا يوجد سعر صرف معتمد بتاريخ العملية من "+currency+" إلى "+baseCurrency);
    }
}
