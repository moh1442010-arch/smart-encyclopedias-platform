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
public class BakeryLedgerBackupTest {
    @Test public void backupRestorePreservesCustomersAndPostedLedgerState() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SecureDatabase.initialize(context);
        File file=new File(context.getDatabasePath("bakery-ledger-backup-test.db").getParentFile(),
            "bakery-ledger-backup-"+System.nanoTime()+".db");
        SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,"bakery-backup-test-key".getBytes(StandardCharsets.UTF_8),null,null);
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
            FinancialPeriodService.open(db,"FY-BACKUP","2026-01-01","2026-12-31");
            ContentValues customer=new ContentValues();
            customer.put("customer_code","C-BACKUP");customer.put("name","Backup Customer");
            customer.put("phone","249900000001");customer.put("address","Test");customer.put("opening_balance_minor",2500);
            customer.put("currency_code","SDG");customer.put("credit_limit_minor",9000);customer.put("active",1);
            customer.put("notes","keep");customer.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("customers",null,customer);
            JSONObject sale=new JSONObject();sale.put("cash","1200");sale.put("debt","300");
            BakerySalesLedger.save(db,"2026-04-15","window",sale,"owner","MAIN");

            JSONObject snapshot=PartyDirectoryBackup.export(db);
            PartyDirectoryBackup.validate(snapshot);
            assertEquals(2,snapshot.getInt("schema_version"));

            ContentValues changed=new ContentValues();changed.put("name","Changed Customer");
            db.update("customers",changed,"customer_code=?",new String[]{"C-BACKUP"});
            db.delete("gl_journal_lines",null,null);
            db.delete("gl_journal_entries",null,null);
            db.delete("idempotency_keys",null,null);
            db.delete("bakery_sales_posting_state",null,null);

            PartyDirectoryBackup.restore(db,snapshot);
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM customers WHERE customer_code='C-BACKUP' AND name='Backup Customer' AND opening_balance_minor=2500"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='BAKERY_DAILY_SALES' AND status='POSTED'"));
            assertEquals(3,scalar(db,"SELECT COUNT(*) FROM gl_journal_lines"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM idempotency_keys WHERE operation='GL_POST'"));
            assertEquals(1500,scalar(db,"SELECT revenue_minor FROM bakery_sales_posting_state WHERE day='2026-04-15'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM financial_periods WHERE period_code='FY-BACKUP' AND status='OPEN'"));
        } finally {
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
