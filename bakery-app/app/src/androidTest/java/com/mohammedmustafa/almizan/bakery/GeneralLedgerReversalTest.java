package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import android.database.Cursor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Arrays;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GeneralLedgerReversalTest {
    @Test public void reversalIsAtomicAuthorizedIdempotentAndUsesAnOpenPeriod() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String database="gl_reversal_"+System.currentTimeMillis()+".db";
        SQLiteDatabase db=SecureDatabase.open(context,database);
        try {
            EnterpriseSchema.ensure(db);
            db.execSQL("INSERT INTO users(username,display_name,pin_salt,pin_hash,active,created_at) VALUES('owner_gl','Owner',X'01',X'02',1,1)");
            db.execSQL("INSERT INTO users(username,display_name,pin_salt,pin_hash,active,created_at) VALUES('auditor_gl','Auditor',X'01',X'02',1,1)");
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='owner_gl' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='auditor_gl' AND r.role_code='AUDITOR' AND b.branch_code='MAIN'");

            FinancialPeriodService.openAuthorized(db,"FY-2026","2026-01-01","2026-12-31","owner_gl","MAIN");
            GeneralLedger.Entry sale=new GeneralLedger.Entry("SALE-REV-1","Cash sale","2026-03-10","SALE","sale-1","sale:1","owner_gl",
                Arrays.asList(
                    new GeneralLedger.Line("1000","MAIN","SDG",2500,0,1,1),
                    new GeneralLedger.Line("4000","MAIN","SDG",0,2500,1,1)));
            GeneralLedger.postAuthorized(db,sale,"owner_gl");

            boolean denied=false;
            try { GeneralLedger.reverseAuthorized(db,"SALE-REV-1","REV-DENIED","2026-03-11","auditor_gl"); }
            catch(SecurityException expected) { denied=true; }
            assertTrue("Auditor must not reverse a posted journal",denied);
            assertEquals("POSTED",status(db,"SALE-REV-1"));

            FinancialPeriodService.closeAuthorized(db,"FY-2026","owner_gl","MAIN");
            boolean closedPeriodRejected=false;
            try {
                GeneralLedger.postAuthorized(db,new GeneralLedger.Entry("SALE-CLOSED","Closed period sale","2026-03-12","SALE","sale-closed","sale:closed","owner_gl",
                    Arrays.asList(new GeneralLedger.Line("1000","MAIN","SDG",100,0,1,1),new GeneralLedger.Line("4000","MAIN","SDG",0,100,1,1))),"owner_gl");
            } catch(IllegalStateException expected) { closedPeriodRejected=true; }
            assertTrue("Posting to a closed financial period must fail",closedPeriodRejected);

            FinancialPeriodService.openAuthorized(db,"FY-2027","2027-01-01","2027-12-31","owner_gl","MAIN");
            GeneralLedger.Result reversed=GeneralLedger.reverseAuthorized(db,"SALE-REV-1","REV-SALE-REV-1","2027-01-02","owner_gl");
            assertFalse(reversed.alreadyPosted);
            assertEquals("REVERSED",status(db,"SALE-REV-1"));
            assertEquals("POSTED",status(db,"REV-SALE-REV-1"));
            assertEquals(1L,scalar(db,"SELECT reversal_of FROM gl_journal_entries WHERE entry_ref='REV-SALE-REV-1'"));
            assertEquals(2L,scalar(db,"SELECT COUNT(*) FROM gl_journal_lines l JOIN gl_journal_entries e ON e.id=l.entry_id WHERE e.entry_ref='REV-SALE-REV-1' AND ((l.transaction_debit_minor=2500 AND l.transaction_credit_minor=0) OR (l.transaction_credit_minor=2500 AND l.transaction_debit_minor=0))"));

            GeneralLedger.Result retry=GeneralLedger.reverseAuthorized(db,"SALE-REV-1","REV-SALE-REV-1","2027-01-02","owner_gl");
            assertTrue("Retrying the same reversal must be idempotent",retry.alreadyPosted);
            boolean secondReversalRejected=false;
            try { GeneralLedger.reverseAuthorized(db,"SALE-REV-1","REV-SALE-REV-2","2027-01-03","owner_gl"); }
            catch(IllegalStateException expected) { secondReversalRejected=true; }
            assertTrue("A posted journal may only be reversed once",secondReversalRejected);
            assertEquals(1L,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE reversal_of=(SELECT id FROM gl_journal_entries WHERE entry_ref='SALE-REV-1')"));
        } finally {
            db.close();
            context.deleteDatabase(database);
            context.deleteDatabase(database+"-wal");
            context.deleteDatabase(database+"-shm");
        }
    }

    private static String status(SQLiteDatabase db,String reference) {
        Cursor c=db.rawQuery("SELECT status FROM gl_journal_entries WHERE entry_ref=?",new String[]{reference});
        try { assertTrue(c.moveToFirst());return c.getString(0); } finally { c.close(); }
    }
    private static long scalar(SQLiteDatabase db,String sql) {
        Cursor c=db.rawQuery(sql,null);
        try { assertTrue(c.moveToFirst());return c.getLong(0); } finally { c.close(); }
    }
}
