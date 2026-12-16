package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class BakeryPartyLedgerTest {
    @Test public void supplierInvoicesAndPartySettlementsPostBalancedAndIdempotentEntries() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SecureDatabase.initialize(context);
        File file=new File(context.getDatabasePath("bakery-party-ledger-test.db").getParentFile(),
            "bakery-party-ledger-"+System.nanoTime()+".db");
        SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,"bakery-party-ledger-test-key".getBytes(StandardCharsets.UTF_8),null,null);
        try {
            db.execSQL("PRAGMA foreign_keys=ON");
            db.execSQL("CREATE TABLE records (day TEXT NOT NULL,module TEXT NOT NULL,payload TEXT NOT NULL,updated_at INTEGER NOT NULL,PRIMARY KEY(day,module))");
            db.execSQL("CREATE TABLE inventory_usage (day TEXT PRIMARY KEY NOT NULL,flour_bags INTEGER NOT NULL DEFAULT 0,material_usage TEXT NOT NULL DEFAULT '{}')");
            EnterpriseSchema.ensure(db);
            ContentValues owner=new ContentValues();
            owner.put("username","owner");owner.put("display_name","Owner");owner.put("pin_salt",new byte[16]);
            owner.put("pin_hash",new byte[32]);owner.put("active",1);owner.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("users",null,owner);
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='owner' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
            FinancialPeriodService.open(db,"FY-PARTY","2026-01-01","2026-12-31");
            EnterpriseSession.start("owner","MAIN");
            ContentValues supplierRow=new ContentValues();supplierRow.put("supplier_code","SUP-SETTLE");
            supplierRow.put("name","مورد تسوية");supplierRow.put("phone","");supplierRow.put("opening_balance_minor",5000);
            supplierRow.put("currency_code","SDG");supplierRow.put("active",1);supplierRow.put("created_at",System.currentTimeMillis());
            supplierRow.put("default_item","دقيق");supplierRow.put("default_unit","جوال");
            long supplierId=db.insertOrThrow("suppliers",null,supplierRow);
            ContentValues stockRecord=new ContentValues();stockRecord.put("day","2026-04-15");stockRecord.put("module","stock");
            stockRecord.put("payload","{\\\"items_rows\\\":\\\"دقيق | 10 جوال | 1 | 1000\\\",\\\"flour\\\":\\\"10\\\"}");
            stockRecord.put("updated_at",System.currentTimeMillis());db.insertOrThrow("records",null,stockRecord);

            BakeryPartyLedger.postSupplierInvoice(db,101,"2026-04-15",10000,2000,3000,5000,"SDG","owner","MAIN");
            BakeryPartyLedger.postSupplierInvoice(db,101,"2026-04-15",10000,2000,3000,5000,"SDG","owner","MAIN");
            BakeryPartyLedger.postPartyPayment(db,201,"CUSTOMER","RECEIPT",3000,"CASH","SDG","2026-04-15","owner","MAIN");
            long purchaseId=BakeryPartyLedger.recordSupplierPurchaseInvoice(db,supplierId,"INV-2026-02","دقيق","جوال",2000,5000,1000,0,"","SDG","2026-04-15","owner","MAIN");
            BakeryPartyLedger.recordSettlement(db,supplierId,"SUPPLIER","PAYMENT",4000,"BANKAK","SDG","BK-SETTLE-1","2026-04-15","owner","MAIN");
            boolean duplicateInvoiceRejected=false;
            try { BakeryPartyLedger.recordSupplierPurchaseInvoice(db,supplierId,"INV-2026-02","دقيق","جوال",2000,5000,1000,0,"","SDG","2026-04-15","owner","MAIN"); }
            catch(RuntimeException expected) { duplicateInvoiceRejected=true; }
            assertTrue("Duplicate supplier invoice number must be rejected",duplicateInvoiceRejected);
            assertEquals(5000,scalar(db,"SELECT opening_balance_minor FROM suppliers WHERE id="+supplierId));

            assertEquals(4,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE status='POSTED'"));
            assertEquals(4,scalar(db,"SELECT COUNT(*) FROM idempotency_keys WHERE operation='GL_POST'"));
            assertEquals(10000,scalar(db,"SELECT SUM(base_debit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.entry_ref='SUP-QINV-101'"));
            assertEquals(10000,scalar(db,"SELECT SUM(base_credit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.entry_ref='SUP-QINV-101'"));
            assertEquals(3000,scalar(db,"SELECT SUM(base_debit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.entry_ref='PARTY-PAY-201'"));
            assertEquals(3000,scalar(db,"SELECT SUM(base_credit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.entry_ref='PARTY-PAY-201'"));
            assertEquals(4000,scalar(db,"SELECT SUM(base_credit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.source_type='PARTY_SETTLEMENT' AND e.source_id=(SELECT CAST(id AS TEXT) FROM party_payments WHERE party_id="+supplierId+" LIMIT 1)"));
            assertEquals(5000,scalar(db,"SELECT opening_balance_minor FROM suppliers WHERE id="+supplierId));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM purchase_invoices WHERE id="+purchaseId+" AND invoice_no='INV-2026-02' AND paid_minor=5000 AND status='PAID'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM purchase_lines WHERE invoice_id="+purchaseId+" AND quantity_milli=2000"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM bakery_inventory_receipts WHERE source_type='SUPPLIER_PURCHASE' AND source_id='"+purchaseId+"'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM records WHERE module='stock' AND day='2026-04-15' AND payload LIKE '%12 جوال | 1 | 1250%'"));

            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM supplier_payments WHERE invoice_id="+purchaseId+" AND amount_minor=4000 AND method='BANKAK' AND reference='BK-SETTLE-1'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM supplier_payments WHERE invoice_id="+purchaseId+" AND amount_minor=1000 AND method='CASH'"));
            assertEquals(5000,scalar(db,"SELECT SUM(base_debit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.entry_ref='SUP-PUR-"+purchaseId+"'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM party_payments WHERE party_id="+supplierId+" AND reference='BK-SETTLE-1'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id JOIN chart_of_accounts a ON a.id=l.account_id WHERE e.entry_ref='SUP-QINV-101' AND a.account_code='1210'"));
            long openingSupplier=PartyDirectory.saveSupplier(db,"مورد رصيد افتتاحي","249900000102","","",0,7000,0,0,"","SDG");
            assertEquals(7000,scalar(db,"SELECT opening_balance_minor FROM suppliers WHERE id="+openingSupplier));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='SUPPLIER_OPENING_BALANCE' AND source_id='"+openingSupplier+"' AND status='POSTED'"));
            assertEquals(7000,scalar(db,"SELECT SUM(base_debit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.source_type='SUPPLIER_OPENING_BALANCE' AND e.source_id='"+openingSupplier+"'"));
            assertEquals(7000,scalar(db,"SELECT SUM(base_credit_minor) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.source_type='SUPPLIER_OPENING_BALANCE' AND e.source_id='"+openingSupplier+"'"));

        } finally {
            EnterpriseSession.end();
            db.close();
            new File(file.getAbsolutePath()+"-wal").delete();
            new File(file.getAbsolutePath()+"-shm").delete();
            file.delete();
        }
    }

    private long scalar(SQLiteDatabase db,String sql) {
        Cursor c=db.rawQuery(sql,null);
        try { assertTrue(c.moveToFirst());return c.getLong(0); }
        finally { c.close(); }
    }
}
