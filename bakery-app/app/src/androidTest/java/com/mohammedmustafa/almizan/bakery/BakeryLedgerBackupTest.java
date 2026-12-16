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

            long branchId=scalar(db,"SELECT id FROM branches WHERE branch_code='MAIN'");
            ContentValues employee=new ContentValues();
            employee.put("employee_code","EMP-BACKUP");employee.put("full_name","Backup Employee");
            employee.put("job_title","Baker");employee.put("hire_date","2026-01-01");
            employee.put("base_salary_minor",50000);employee.put("currency_code","SDG");
            employee.put("branch_id",branchId);employee.put("active",1);employee.put("created_at",System.currentTimeMillis());
            long employeeId=db.insertOrThrow("employees",null,employee);
            ContentValues payroll=new ContentValues();
            payroll.put("period_code","PAY-BACKUP");payroll.put("start_date","2026-04-01");payroll.put("end_date","2026-04-30");
            payroll.put("status","APPROVED");payroll.put("currency_code","SDG");payroll.put("branch_id",branchId);payroll.put("created_at",System.currentTimeMillis());
            long payrollId=db.insertOrThrow("payroll_periods",null,payroll);
            ContentValues payrollItem=new ContentValues();
            payrollItem.put("period_id",payrollId);payrollItem.put("employee_id",employeeId);payrollItem.put("basic_minor",50000);
            payrollItem.put("additions_minor",5000);payrollItem.put("deductions_minor",2000);payrollItem.put("net_minor",53000);payrollItem.put("paid_minor",10000);
            db.insertOrThrow("payroll_items",null,payrollItem);
            ContentValues asset=new ContentValues();
            asset.put("asset_code","ASSET-BACKUP");asset.put("name","Backup Oven");asset.put("acquisition_date","2026-01-01");
            asset.put("cost_minor",120000);asset.put("residual_minor",10000);asset.put("useful_life_months",60);
            asset.put("depreciation_method","STRAIGHT_LINE");asset.put("currency_code","SDG");asset.put("branch_id",branchId);
            asset.put("status","ACTIVE");asset.put("accumulated_depreciation_minor",2000);asset.put("created_at",System.currentTimeMillis());
            long assetId=db.insertOrThrow("fixed_assets",null,asset);
            ContentValues depreciation=new ContentValues();
            depreciation.put("asset_id",assetId);depreciation.put("period_code","2026-04");depreciation.put("amount_minor",2000);
            depreciation.put("accumulated_minor",2000);depreciation.put("journal_ref","DEP-BACKUP-202604");depreciation.put("posted_at",System.currentTimeMillis());
            db.insertOrThrow("depreciation_entries",null,depreciation);
            ContentValues tax=new ContentValues();
            tax.put("country_code","SD");tax.put("tax_code","TEST-VAT");tax.put("name","Test tax");
            tax.put("rate_num",15);tax.put("rate_den",100);tax.put("inclusive",0);tax.put("exempt_category","");
            tax.put("effective_from","2026-01-01");tax.put("active",1);
            db.insertOrThrow("tax_rules",null,tax);

            JSONObject snapshot=PartyDirectoryBackup.export(db);
            PartyDirectoryBackup.validate(snapshot);
            assertEquals(5,snapshot.getInt("schema_version"));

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
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM employees WHERE employee_code='EMP-BACKUP'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM payroll_items pi JOIN payroll_periods pp ON pp.id=pi.period_id WHERE pp.period_code='PAY-BACKUP' AND pi.net_minor=53000"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM fixed_assets WHERE asset_code='ASSET-BACKUP' AND accumulated_depreciation_minor=2000"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM depreciation_entries WHERE journal_ref='DEP-BACKUP-202604'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM tax_rules WHERE tax_code='TEST-VAT' AND rate_num=15"));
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
