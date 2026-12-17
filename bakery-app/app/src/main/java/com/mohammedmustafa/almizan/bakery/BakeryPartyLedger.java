package com.mohammedmustafa.almizan.bakery;

import android.database.Cursor;
import android.content.ContentValues;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Atomic GL adapters for supplier invoices and customer/supplier settlement receipts. */
final class BakeryPartyLedger {
    private BakeryPartyLedger() {}

    static long recordSupplierInvoice(SQLiteDatabase db,long supplierId,String item,String unit,
                                        long quantityMilli,long total,long cash,long bank,String bankReference,
                                        String currency,String date,String actor,String branch) {
        if(db==null||supplierId<=0||item==null||item.trim().isEmpty()||unit==null||unit.trim().isEmpty()||
           quantityMilli<=0||total<=0||cash<0||bank<0||cash>total||bank>total-cash||
           currency==null||currency.trim().isEmpty()||date==null||!date.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new IllegalArgumentException("بيانات فاتورة الشراء غير مكتملة أو غير متوازنة");
        if((bank>0&&(bankReference==null||bankReference.trim().isEmpty()))||(bank==0&&bankReference!=null&&!bankReference.trim().isEmpty()))
            throw new IllegalArgumentException("راجع رقم عملية بنكك مع وسيلة السداد");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try {
            long balance;String supplierCurrency;
            Cursor c=db.rawQuery("SELECT opening_balance_minor,currency_code FROM suppliers WHERE id=? AND active=1",
                new String[]{String.valueOf(supplierId)});
            try{if(!c.moveToFirst())throw new IllegalArgumentException("المورد غير موجود أو غير نشط");balance=c.getLong(0);supplierCurrency=c.getString(1);}
            finally{c.close();}
            if(!currency.equals(supplierCurrency))throw new IllegalArgumentException("عملة الفاتورة يجب أن تطابق عملة المورد");
            long debt=total-cash-bank;
            if(debt>Long.MAX_VALUE-balance)throw new ArithmeticException("تجاوز رصيد المورد الحد الرقمي");
            PermissionService.requirePermission(db,actor,branch,"PURCHASE_CREATE");
            ContentValues supplierUpdate=new ContentValues();supplierUpdate.put("opening_balance_minor",balance+debt);
            if(db.update("suppliers",supplierUpdate,"id=? AND opening_balance_minor=?",
                new String[]{String.valueOf(supplierId),String.valueOf(balance)})!=1)
                throw new IllegalStateException("تغير رصيد المورد أثناء حفظ الفاتورة؛ أعد المحاولة");
            ContentValues invoice=new ContentValues();invoice.put("supplier_id",supplierId);invoice.put("item_name",item.trim());
            invoice.put("quantity_milli",quantityMilli);invoice.put("invoice_total_minor",total);
            invoice.put("paid_cash_minor",cash);invoice.put("paid_bank_minor",bank);
            invoice.put("bank_reference",bankReference==null?"":bankReference.trim());invoice.put("debt_minor",debt);
            invoice.put("currency_code",currency);invoice.put("invoice_date",date);invoice.put("created_at",System.currentTimeMillis());
            long invoiceId=db.insertOrThrow("supplier_quick_invoices",null,invoice);
            postSupplierInvoice(db,invoiceId,date,total,cash,bank,debt,currency,actor,branch);
            if(own)db.setTransactionSuccessful();
            return invoiceId;
        } finally {if(own)db.endTransaction();}
    }

    static long recordSupplierPurchaseInvoice(SQLiteDatabase db,long supplierId,String invoiceNo,String item,
                                               String unit,long quantityMilli,long total,long cash,long bank,
                                               String bankReference,String currency,String date,String actor,String branch) {
        if(db==null||supplierId<=0||invoiceNo==null||invoiceNo.trim().isEmpty()||item==null||item.trim().isEmpty()||
           unit==null||unit.trim().isEmpty()||quantityMilli<=0||total<=0||cash<0||bank<0||cash>total||bank>total-cash||
           currency==null||currency.trim().isEmpty()||date==null||!date.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new IllegalArgumentException("بيانات فاتورة الشراء غير مكتملة أو غير متوازنة");
        if((bank>0&&(bankReference==null||bankReference.trim().isEmpty()))||(bank==0&&bankReference!=null&&!bankReference.trim().isEmpty()))
            throw new IllegalArgumentException("راجع رقم عملية بنكك مع وسيلة السداد");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try {
            long balance;String supplierCurrency;
            Cursor c=db.rawQuery("SELECT opening_balance_minor,currency_code FROM suppliers WHERE id=? AND active=1",
                new String[]{String.valueOf(supplierId)});
            try{if(!c.moveToFirst())throw new IllegalArgumentException("المورد غير موجود أو غير نشط");balance=c.getLong(0);supplierCurrency=c.getString(1);}
            finally{c.close();}
            if(!currency.equals(supplierCurrency))throw new IllegalArgumentException("عملة الفاتورة يجب أن تطابق عملة المورد");
            long debt=total-cash-bank;
            if(balance<0||debt>Long.MAX_VALUE-balance)throw new ArithmeticException("تجاوز رصيد المورد الحد الرقمي");
            PermissionService.requirePermission(db,actor,branch,"PURCHASE_CREATE");
            Cursor branchCursor=db.rawQuery("SELECT id FROM branches WHERE branch_code=? AND active=1",new String[]{branch});
            long branchId;try{if(!branchCursor.moveToFirst())throw new IllegalStateException("فرع العملية غير موجود");branchId=branchCursor.getLong(0);}finally{branchCursor.close();}
            long[] fx=rateToBase(db,currency,date);
            long paid=cash+bank;
            String status=paid==0?"POSTED":paid==total?"PAID":"PART_PAID";
            ContentValues invoice=new ContentValues();invoice.put("invoice_no",invoiceNo.trim());invoice.put("supplier_id",supplierId);
            invoice.put("branch_id",branchId);invoice.put("invoice_date",date);invoice.putNull("due_date");
            invoice.put("currency_code",currency);invoice.put("fx_rate_num",fx[0]);invoice.put("fx_rate_den",fx[1]);
            invoice.put("subtotal_minor",total);invoice.put("tax_minor",0);invoice.put("total_minor",total);
            invoice.put("paid_minor",paid);invoice.put("status",status);invoice.put("notes","");invoice.put("created_at",System.currentTimeMillis());
            long invoiceId=db.insertOrThrow("purchase_invoices",null,invoice);
            long unitCost=exact(BigInteger.valueOf(total).multiply(BigInteger.valueOf(1000))
                .add(BigInteger.valueOf(quantityMilli/2)).divide(BigInteger.valueOf(quantityMilli)));
            ContentValues line=new ContentValues();line.put("invoice_id",invoiceId);line.put("item_name",item.trim());
            line.put("unit",unit.trim());line.put("quantity_milli",quantityMilli);line.put("unit_cost_minor",unitCost);
            line.put("line_total_minor",total);line.putNull("inventory_item_id");line.put("created_at",System.currentTimeMillis());
            long lineId=db.insertOrThrow("purchase_lines",null,line);
            BakeryPurchaseInventory.receive(db,"SUPPLIER_PURCHASE",String.valueOf(invoiceId),String.valueOf(lineId),
                date,item,unit,quantityMilli,total,unitCost,actor);
            ContentValues supplierUpdate=new ContentValues();supplierUpdate.put("opening_balance_minor",balance+debt);
            if(db.update("suppliers",supplierUpdate,"id=? AND opening_balance_minor=?",
                new String[]{String.valueOf(supplierId),String.valueOf(balance)})!=1)
                throw new IllegalStateException("تغير رصيد المورد أثناء حفظ الفاتورة؛ أعد المحاولة");
            postPurchaseInvoice(db,invoiceId,invoiceNo.trim(),date,total,cash,bank,debt,currency,actor,branch);
            if(cash>0)insertSupplierPaymentRecord(db,supplierId,invoiceId,date,cash,currency,"CASH","",
                branchId,"SUP-PUR-"+invoiceId+"-CASH");
            if(bank>0)insertSupplierPaymentRecord(db,supplierId,invoiceId,date,bank,currency,"BANKAK",bankReference.trim(),
                branchId,"SUP-PUR-"+invoiceId+"-BANK");
            if(own)db.setTransactionSuccessful();
            return invoiceId;
        } finally {if(own)db.endTransaction();}
    }

    private static void postPurchaseInvoice(SQLiteDatabase db,long invoiceId,String invoiceNo,String date,long total,
                                            long cash,long bank,long debt,String currency,String actor,String branch) {
        if(total<=0||cash<0||bank<0||debt<0||cash>total||bank>total-cash||debt!=total-cash-bank)
            throw new IllegalArgumentException("مبالغ فاتورة الشراء غير متوازنة");
        long[] fx=rateToBase(db,currency,date);List<GeneralLedger.Line> lines=new ArrayList<>();
        lines.add(new GeneralLedger.Line("1210",branch,currency,total,0,fx[0],fx[1]));
        if(cash>0)lines.add(new GeneralLedger.Line("1000",branch,currency,0,cash,fx[0],fx[1]));
        if(bank>0)lines.add(new GeneralLedger.Line("1010",branch,currency,0,bank,fx[0],fx[1]));
        if(debt>0)lines.add(new GeneralLedger.Line("2000",branch,currency,0,debt,fx[0],fx[1]));
        String id=String.valueOf(invoiceId);
        GeneralLedger.postAuthorized(db,new GeneralLedger.Entry("SUP-PUR-"+invoiceId,
            "فاتورة شراء "+invoiceNo+" من مورد",date,"SUPPLIER_PURCHASE_INVOICE",id,
            "supplier-purchase-invoice:"+id,actor,lines),actor);
    }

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

    static void postSupplierOpeningBalance(SQLiteDatabase db,long supplierId,long amount,String currency,
                                           String date,String actor,String branch) {
        if(db==null||supplierId<=0||amount<=0||currency==null||currency.trim().isEmpty()||
           date==null||!date.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new IllegalArgumentException("بيانات الرصيد الافتتاحي للمورد غير صحيحة");
        Cursor supplier=db.rawQuery("SELECT currency_code FROM suppliers WHERE id=? AND active=1",
            new String[]{String.valueOf(supplierId)});
        try {
            if(!supplier.moveToFirst())throw new IllegalArgumentException("المورد غير موجود أو غير نشط");
            if(!currency.equals(supplier.getString(0)))throw new IllegalArgumentException("عملة الرصيد الافتتاحي يجب أن تطابق عملة المورد");
        } finally {supplier.close();}
        PermissionService.requirePermission(db,actor,branch,"PURCHASE_CREATE");
        long[] fx=rateToBase(db,currency,date);
        List<GeneralLedger.Line> lines=new ArrayList<>();
        // Opening supplier liability is offset against opening equity; it is not a new-period expense.
        lines.add(new GeneralLedger.Line("3000",branch,currency,amount,0,fx[0],fx[1]));
        lines.add(new GeneralLedger.Line("2000",branch,currency,0,amount,fx[0],fx[1]));
        String id=String.valueOf(supplierId);
        GeneralLedger.postAuthorized(db,new GeneralLedger.Entry("SUP-OPEN-"+id,
            "الرصيد الافتتاحي للمورد "+id,date,"SUPPLIER_OPENING_BALANCE",id,
            "supplier-opening-balance:"+id,actor,lines),actor);
    }

    static long recordSettlement(SQLiteDatabase db,long partyId,String partyType,String direction,
                                  long amount,String method,String currency,String reference,String date,
                                  String actor,String branch) {
        if(db==null||partyId<=0||amount<=0||currency==null||currency.trim().isEmpty()||date==null||!date.matches("\\d{4}-\\d{2}-\\d{2}"))
            throw new IllegalArgumentException("بيانات التسوية غير مكتملة");
        if(!("CUSTOMER".equals(partyType)&&"RECEIPT".equals(direction))&&
           !("SUPPLIER".equals(partyType)&&"PAYMENT".equals(direction)))
            throw new IllegalArgumentException("نوع التسوية واتجاهها غير متوافقين");
        boolean bank="BANK".equals(method)||"BANKAK".equals(method);
        if(bank&&(reference==null||reference.trim().isEmpty()))
            throw new IllegalArgumentException("رقم عملية بنكك مطلوب للتحصيل أو السداد البنكي");
        if(!bank&&!"CASH".equals(method))throw new IllegalArgumentException("وسيلة السداد غير معروفة");
        String table="CUSTOMER".equals(partyType)?"customers":"suppliers";
        PermissionService.requirePermission(db,actor,branch,"CUSTOMER".equals(partyType)?"SALES_CREATE":"PURCHASE_CREATE");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try {
            long balance;String partyCurrency;
            Cursor c=db.rawQuery("SELECT opening_balance_minor,currency_code FROM "+table+" WHERE id=? AND active=1",
                new String[]{String.valueOf(partyId)});
            try {
                if(!c.moveToFirst())throw new IllegalArgumentException("العميل أو المورد غير موجود أو غير نشط");
                balance=c.getLong(0);partyCurrency=c.getString(1);
            } finally {c.close();}
            if(!currency.equals(partyCurrency))throw new IllegalArgumentException("عملة التسوية يجب أن تطابق عملة حساب الطرف");
            if(amount>balance)throw new IllegalArgumentException("مبلغ التسوية أكبر من الرصيد المستحق");
            ContentValues balanceUpdate=new ContentValues();balanceUpdate.put("opening_balance_minor",balance-amount);
            int changed=db.update(table,balanceUpdate,"id=? AND opening_balance_minor=?",
                new String[]{String.valueOf(partyId),String.valueOf(balance)});
            if(changed!=1)throw new IllegalStateException("تغير رصيد الطرف أثناء التسوية؛ أعد المحاولة");
            ContentValues payment=new ContentValues();payment.put("party_type",partyType);payment.put("party_id",partyId);
            payment.put("direction",direction);payment.put("payment_date",date);payment.put("amount_minor",amount);
            payment.put("method",bank?"BANKAK":"CASH");payment.put("currency_code",currency);
            payment.put("reference",reference==null?"":reference.trim());payment.put("created_at",System.currentTimeMillis());
            long paymentId=db.insertOrThrow("party_payments",null,payment);
            if("SUPPLIER".equals(partyType))allocateSupplierPayment(db,paymentId,partyId,amount,bank?"BANKAK":"CASH",currency,
                reference==null?"":reference.trim(),date,branch);
            postPartyPayment(db,paymentId,partyType,direction,amount,bank?"BANKAK":"CASH",currency,date,actor,branch);
            if(own)db.setTransactionSuccessful();
            return paymentId;
        } finally {if(own)db.endTransaction();}
    }

    private static void insertSupplierPaymentRecord(SQLiteDatabase db,long supplierId,long invoiceId,String date,
                                                     long amount,String currency,String method,String reference,
                                                     long branchId,String journalRef) {
        ContentValues payment=new ContentValues();payment.put("supplier_id",supplierId);payment.put("invoice_id",invoiceId);
        payment.put("payment_date",date);payment.put("amount_minor",amount);payment.put("currency_code",currency);
        payment.put("method",method);payment.put("reference",reference);payment.put("branch_id",branchId);
        payment.put("journal_ref",journalRef);payment.put("created_at",System.currentTimeMillis());
        db.insertOrThrow("supplier_payments",null,payment);
    }

    private static void allocateSupplierPayment(SQLiteDatabase db,long paymentId,long supplierId,long amount,
                                                 String method,String currency,String reference,String date,String branch) {
        Cursor b=db.rawQuery("SELECT id FROM branches WHERE branch_code=? AND active=1",new String[]{branch});
        long branchId;try{if(!b.moveToFirst())throw new IllegalStateException("فرع السداد غير موجود");branchId=b.getLong(0);}finally{b.close();}
        long remaining=amount;
        Cursor invoices=db.rawQuery("SELECT id,total_minor,paid_minor FROM purchase_invoices WHERE supplier_id=? AND currency_code=? AND status IN ('POSTED','PART_PAID') AND paid_minor<total_minor ORDER BY invoice_date,id",
            new String[]{String.valueOf(supplierId),currency});
        try {
            while(remaining>0&&invoices.moveToNext()) {
                long invoiceId=invoices.getLong(0),total=invoices.getLong(1),paid=invoices.getLong(2);
                long allocation=Math.min(remaining,total-paid);if(allocation<=0)continue;
                long nextPaid=paid+allocation;String status=nextPaid==total?"PAID":"PART_PAID";
                ContentValues update=new ContentValues();update.put("paid_minor",nextPaid);update.put("status",status);
                if(db.update("purchase_invoices",update,"id=? AND paid_minor=?",
                    new String[]{String.valueOf(invoiceId),String.valueOf(paid)})!=1)
                    throw new IllegalStateException("تغير رصيد فاتورة المورد أثناء توزيع السداد");
                ContentValues row=new ContentValues();row.put("supplier_id",supplierId);row.put("invoice_id",invoiceId);
                row.put("payment_date",date);row.put("amount_minor",allocation);row.put("currency_code",currency);
                row.put("method",method);row.put("reference",reference);row.put("branch_id",branchId);
                row.put("journal_ref","PARTY-PAY-"+paymentId+"-INV-"+invoiceId);row.put("created_at",System.currentTimeMillis());
                db.insertOrThrow("supplier_payments",null,row);remaining-=allocation;
            }
        } finally {invoices.close();}
        if(remaining>0) {
            ContentValues row=new ContentValues();row.put("supplier_id",supplierId);row.putNull("invoice_id");
            row.put("payment_date",date);row.put("amount_minor",remaining);row.put("currency_code",currency);
            row.put("method",method);row.put("reference",reference);row.put("branch_id",branchId);
            row.put("journal_ref","PARTY-PAY-"+paymentId+"-OPEN");row.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("supplier_payments",null,row);
        }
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

    private static long exact(BigInteger value) {
        if(value==null||value.signum()<0||value.compareTo(BigInteger.valueOf(Long.MAX_VALUE))>0)
            throw new ArithmeticException("تجاوز مبلغ تكلفة الوحدة الحد الرقمي");
        return value.longValue();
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
