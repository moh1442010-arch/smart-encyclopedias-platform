package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class BakeryOperatingLedgerTest {
    @Test public void materialsPayrollExpensesAndSpoilagePostBalancedAndRevisionsReverse() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SecureDatabase.initialize(context);
        File file=new File(context.getDatabasePath("bakery-operating-ledger-test.db").getParentFile(),
            "bakery-operating-ledger-"+System.nanoTime()+".db");
        SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,"bakery-operating-ledger-test-key".getBytes(StandardCharsets.UTF_8),null,null);
        try {
            db.execSQL("PRAGMA foreign_keys=ON");
            db.execSQL("CREATE TABLE records (day TEXT NOT NULL,module TEXT NOT NULL,payload TEXT NOT NULL,updated_at INTEGER NOT NULL,PRIMARY KEY(day,module))");
            db.execSQL("CREATE TABLE inventory_usage (day TEXT PRIMARY KEY NOT NULL,flour_bags INTEGER NOT NULL DEFAULT 0,material_usage TEXT NOT NULL DEFAULT '{}')");
            EnterpriseSchema.ensure(db);
            ContentValues owner=new ContentValues();owner.put("username","owner");owner.put("display_name","Owner");
            owner.put("pin_salt",new byte[16]);owner.put("pin_hash",new byte[32]);owner.put("active",1);
            owner.put("created_at",System.currentTimeMillis());db.insertOrThrow("users",null,owner);
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='owner' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
            FinancialPeriodService.open(db,"FY-OPS","2026-01-01","2026-12-31");
            EnterpriseSession.start("owner","MAIN");

            putRecord(db,"stock","{\"items_rows\":\"دقيق | 100 جوال | 1 | 500\"}");
            putRecord(db,"cuts","{\"production_rows\":\"1 | 100\",\"total_loaves\":\"100\"}");
            putRecord(db,"workers","{\"rows\":\"أحمد | خباز | 2 | 300\"}");
            putRecord(db,"expenses","{\"meals\":\"100\",\"maintenance\":\"200\",\"purchases\":\"0\",\"rows\":\"ماء | 50\"}");
            putRecord(db,"spoilage","{\"loaves\":\"10\"}");
            ContentValues usage=new ContentValues();usage.put("day","2026-04-15");usage.put("flour_bags",4);
            usage.put("material_usage","{\"دقيق\":4}");db.insertOrThrow("inventory_usage",null,usage);

            putRecord(db,"stock","{\"items_rows\":\"دقيق | 100 جوال | 1 | 0\"}");
            boolean missingCostRejected=false;
            try { BakeryOperatingLedger.syncDaily(db,"2026-04-15","cuts","owner","MAIN"); }
            catch(IllegalStateException expected) { missingCostRejected=true; }
            assertTrue("Material usage without a recorded unit cost must not post as zero-value consumption",missingCostRejected);
            assertEquals(0,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries"));
            putRecord(db,"stock","{\"items_rows\":\"دقيق | 100 جوال | 1 | 500\"}");

            for(String module:new String[]{"cuts","workers","expenses","spoilage"})
                BakeryOperatingLedger.syncDaily(db,"2026-04-15",module,"owner","MAIN");
            assertEquals(4,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE status='POSTED'"));
            assertEquals(0,scalar(db,"SELECT COUNT(*) FROM (SELECT e.id FROM gl_journal_entries e JOIN gl_journal_lines l ON l.entry_id=e.id WHERE e.status='POSTED' GROUP BY e.id HAVING COUNT(l.id)<2 OR SUM(l.base_debit_minor)<>SUM(l.base_credit_minor))"));
            assertEquals(2000,scalar(db,"SELECT amount_minor FROM bakery_operational_posting_state WHERE module='cuts'"));
            assertEquals(600,scalar(db,"SELECT amount_minor FROM bakery_operational_posting_state WHERE module='workers'"));
            assertEquals(350,scalar(db,"SELECT amount_minor FROM bakery_operational_posting_state WHERE module='expenses'"));
            assertEquals(200,scalar(db,"SELECT amount_minor FROM bakery_operational_posting_state WHERE module='spoilage'"));

            putRecord(db,"workers","{\"rows\":\"أحمد | خباز | 3 | 300\"}");
            BakeryOperatingLedger.syncDaily(db,"2026-04-15","workers","owner","MAIN");
            long count=scalar(db,"SELECT COUNT(*) FROM gl_journal_entries");
            BakeryOperatingLedger.syncDaily(db,"2026-04-15","workers","owner","MAIN");
            assertEquals(count,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='GL_REVERSAL' AND status='POSTED'"));
            assertEquals(900,scalar(db,"SELECT amount_minor FROM bakery_operational_posting_state WHERE module='workers'"));

            FinancialPeriodService.closeAuthorized(db,"FY-OPS","owner","MAIN");
            putRecord(db,"expenses","{\"meals\":\"150\",\"maintenance\":\"200\",\"purchases\":\"0\",\"rows\":\"ماء | 50\"}");
            boolean closedBlocked=false;
            try { BakeryOperatingLedger.syncDaily(db,"2026-04-15","expenses","owner","MAIN"); }
            catch(IllegalStateException expected) { closedBlocked=true; }
            assertTrue("Changing a posted operating record in a closed period must be rejected",closedBlocked);
        } finally {
            EnterpriseSession.end();db.close();
            new File(file.getAbsolutePath()+"-wal").delete();
            new File(file.getAbsolutePath()+"-shm").delete();file.delete();
        }
    }

    private static void putRecord(SQLiteDatabase db,String module,String payload) {
        ContentValues v=new ContentValues();v.put("day","2026-04-15");v.put("module",module);
        v.put("payload",payload);v.put("updated_at",System.currentTimeMillis());
        db.insertWithOnConflict("records",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    private static long scalar(SQLiteDatabase db,String sql) {
        Cursor c=db.rawQuery(sql,null);try{assertTrue(c.moveToFirst());return c.getLong(0);}finally{c.close();}
    }
}
