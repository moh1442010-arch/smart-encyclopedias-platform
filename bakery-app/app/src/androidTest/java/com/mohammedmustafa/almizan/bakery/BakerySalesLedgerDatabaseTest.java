package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class BakerySalesLedgerDatabaseTest {
    private SQLiteDatabase db;
    private File file;

    @Before public void setUp() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SecureDatabase.initialize(context);
        file=new File(context.getDatabasePath("bakery-ledger-test.db").getParentFile(),"bakery-ledger-test-"+System.nanoTime()+".db");
        db=SQLiteDatabase.openOrCreateDatabase(file,"ledger-test-key".getBytes(StandardCharsets.UTF_8),null,null);
        db.execSQL("PRAGMA foreign_keys=ON");
        // Match the operational table created by MainActivity.Store.onCreate().
        db.execSQL("CREATE TABLE records (day TEXT NOT NULL, module TEXT NOT NULL, payload TEXT NOT NULL, updated_at INTEGER NOT NULL, PRIMARY KEY(day,module))");
        db.execSQL("CREATE TABLE inventory_usage (day TEXT PRIMARY KEY NOT NULL, flour_bags INTEGER NOT NULL DEFAULT 0, material_usage TEXT NOT NULL DEFAULT '{}')");
        EnterpriseSchema.ensure(db);
        ContentValues owner=new ContentValues();
        owner.put("username","owner");owner.put("display_name","Owner");owner.put("pin_salt",new byte[16]);
        owner.put("pin_hash",new byte[32]);owner.put("active",1);owner.put("created_at",System.currentTimeMillis());
        db.insertOrThrow("users",null,owner);
        db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='owner' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
        FinancialPeriodService.open(db,"FY-2026","2026-01-01","2026-12-31");
    }

    @After public void tearDown() {
        if(db!=null&&db.isOpen())db.close();
        if(file!=null){new File(file.getAbsolutePath()+"-wal").delete();new File(file.getAbsolutePath()+"-shm").delete();file.delete();}
    }

    @Test public void nonZeroMinorUnitCurrencyIsScaledBeforePosting() throws Exception {
        db.execSQL("UPDATE company_settings SET base_currency='EGP' WHERE id=1");
        JSONObject window=new JSONObject();window.put("cash","1500");
        BakerySalesLedger.save(db,"2026-04-09","window",window,"owner","MAIN");
        assertEquals(150000L,scalar("SELECT SUM(base_debit_minor) FROM gl_journal_lines"));
        assertEquals(150000L,scalar("SELECT revenue_minor FROM bakery_sales_posting_state WHERE day='2026-04-09'"));
    }

    @Test public void retryingSameDailySaleDoesNotDuplicateJournal() throws Exception {
        JSONObject window=new JSONObject();window.put("cash","1200");window.put("debt","300");
        BakerySalesLedger.save(db,"2026-04-10","window",window,"owner","MAIN");
        BakerySalesLedger.save(db,"2026-04-10","window",window,"owner","MAIN");
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='BAKERY_DAILY_SALES' AND status='POSTED'"));
        assertEquals(1L,scalar("SELECT COUNT(*) FROM idempotency_keys WHERE operation='GL_POST'"));
        assertEquals(1500L,scalar("SELECT SUM(base_debit_minor) FROM gl_journal_lines"));
        assertEquals(1500L,scalar("SELECT SUM(base_credit_minor) FROM gl_journal_lines"));
    }

    @Test public void changedDailySaleReversesAndRepostsInSameTransaction() throws Exception {
        JSONObject window=new JSONObject();window.put("cash","1000");
        BakerySalesLedger.save(db,"2026-04-11","window",window,"owner","MAIN");
        JSONObject distribution=new JSONObject();distribution.put("rows","عميل | 10 | 500 | 0 |  | 0 | 0 | 9");
        BakerySalesLedger.save(db,"2026-04-11","distribution",distribution,"owner","MAIN");
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='BAKERY_DAILY_SALES' AND status='REVERSED'"));
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='BAKERY_DAILY_SALES' AND status='POSTED'"));
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='GL_REVERSAL' AND status='POSTED'"));
        assertEquals(1500L,scalar("SELECT revenue_minor FROM bakery_sales_posting_state WHERE day='2026-04-11'"));
    }

    @Test public void closedPeriodRejectsSaleAndRollsBackOperationalRecord() throws Exception {
        FinancialPeriodService.close(db,"FY-2026","owner");
        JSONObject window=new JSONObject();window.put("cash","800");
        try {BakerySalesLedger.save(db,"2026-04-12","window",window,"owner","MAIN");fail("Closed period must reject posting");}
        catch(IllegalStateException expected) {}
        assertEquals(0L,scalar("SELECT COUNT(*) FROM records WHERE day='2026-04-12' AND module='window'"));
        assertEquals(0L,scalar("SELECT COUNT(*) FROM gl_journal_entries"));
    }

    @Test public void editingSaleInClosedPeriodRollsBackRecordAndJournal() throws Exception {
        JSONObject window=new JSONObject();window.put("cash","1000");
        BakerySalesLedger.save(db,"2026-04-13","window",window,"owner","MAIN");
        FinancialPeriodService.close(db,"FY-2026","owner");
        JSONObject changed=new JSONObject();changed.put("cash","1500");
        try {BakerySalesLedger.save(db,"2026-04-13","window",changed,"owner","MAIN");fail("Closed period must reject reversal and repost");}
        catch(IllegalStateException expected) {}
        android.database.Cursor record=db.rawQuery("SELECT payload FROM records WHERE day='2026-04-13' AND module='window'",null);
        try {assertTrue(record.moveToFirst());assertEquals("1000",new JSONObject(record.getString(0)).getString("cash"));}
        finally {record.close();}
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='BAKERY_DAILY_SALES' AND status='POSTED'"));
        assertEquals(0L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='GL_REVERSAL'"));
    }

    @Test public void deletingPostedSaleCreatesReversalWithoutErasingJournalHistory() throws Exception {
        JSONObject window=new JSONObject();window.put("cash","700");
        BakerySalesLedger.save(db,"2026-04-14","window",window,"owner","MAIN");
        BakerySalesLedger.delete(db,"2026-04-14","window","owner","MAIN");
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='BAKERY_DAILY_SALES' AND status='REVERSED'"));
        assertEquals(1L,scalar("SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='GL_REVERSAL' AND status='POSTED'"));
        assertEquals(0L,scalar("SELECT COUNT(*) FROM records WHERE day='2026-04-14' AND module='window'"));
        assertEquals(0L,scalar("SELECT revenue_minor FROM bakery_sales_posting_state WHERE day='2026-04-14'"));
    }

    private long scalar(String sql) {
        android.database.Cursor c=db.rawQuery(sql,null);
        try{assertTrue(c.moveToFirst());return c.getLong(0);}finally{c.close();}
    }
}
