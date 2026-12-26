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
public class EnterpriseBackupCoverageTest {
    @Test public void backupRestorePreservesPayrollAssetsTaxesAndCompanySettings() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SecureDatabase.initialize(context);
        File file=new File(context.getDatabasePath("enterprise-backup-test.db").getParentFile(),
            "enterprise-backup-"+System.nanoTime()+".db");
        SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,"enterprise-backup-test-key".getBytes(StandardCharsets.UTF_8),null,null);
        try {
            db.execSQL("PRAGMA foreign_keys=ON");
            EnterpriseSchema.ensure(db);
            long mainBranch=scalar(db,"SELECT id FROM branches WHERE branch_code='MAIN'");
            long cashierRole=scalar(db,"SELECT id FROM roles WHERE role_code='CASHIER'");
            ContentValues user=new ContentValues();user.put("username","backup-user");user.put("display_name","Backup User");
            user.put("pin_salt",new byte[16]);user.put("pin_hash",new byte[32]);user.put("active",1);
            user.put("created_at",System.currentTimeMillis());
            long userId=db.insertOrThrow("users",null,user);
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) VALUES(?,?,?)",new Object[]{userId,cashierRole,mainBranch});
            db.execSQL("INSERT OR IGNORE INTO role_permissions(role_id,permission_code) VALUES(?,?)",new Object[]{cashierRole,"SALES_CREATE"});
            ContentValues outbox=new ContentValues();outbox.put("event_uuid","backup-event-1");outbox.put("entity_type","customer");
            outbox.put("entity_id","customer-1");outbox.put("operation","UPSERT");outbox.put("payload","{}");
            outbox.put("created_at",System.currentTimeMillis());outbox.put("attempt_count",0);outbox.put("last_error","");
            db.insertOrThrow("sync_outbox",null,outbox);
            ContentValues settings=new ContentValues();settings.put("business_name","مخبز الاختبار");
            db.update("company_settings",settings,"id=1",null);

            ContentValues tax=new ContentValues();
            tax.put("country_code","SD");tax.put("tax_code","TEST");tax.put("name","Test tax");
            tax.put("rate_num",5);tax.put("rate_den",100);tax.put("inclusive",0);
            tax.put("exempt_category","");tax.put("effective_from","2026-01-01");tax.put("active",1);
            db.insertOrThrow("tax_rules",null,tax);

            ContentValues employee=new ContentValues();
            employee.put("employee_code","EMP-BACKUP");employee.put("full_name","موظف الاختبار");
            employee.put("phone","");employee.put("job_title","عامل");employee.put("hire_date","2026-01-01");
            employee.put("base_salary_minor",100000);employee.put("currency_code","SDG");
            employee.put("branch_id",scalar(db,"SELECT id FROM branches WHERE branch_code='MAIN'"));
            employee.put("active",1);employee.put("notes","");employee.put("created_at",System.currentTimeMillis());
            long employeeId=db.insertOrThrow("employees",null,employee);

            ContentValues payroll=new ContentValues();
            payroll.put("period_code","PAY-BACKUP");payroll.put("start_date","2026-04-01");
            payroll.put("end_date","2026-04-30");payroll.put("status","APPROVED");
            payroll.put("currency_code","SDG");payroll.put("branch_id",scalar(db,"SELECT id FROM branches WHERE branch_code='MAIN'"));
            payroll.put("created_at",System.currentTimeMillis());
            long payrollId=db.insertOrThrow("payroll_periods",null,payroll);
            ContentValues item=new ContentValues();item.put("period_id",payrollId);item.put("employee_id",employeeId);
            item.put("basic_minor",100000);item.put("additions_minor",5000);item.put("deductions_minor",0);
            item.put("net_minor",105000);item.put("paid_minor",0);db.insertOrThrow("payroll_items",null,item);

            ContentValues asset=new ContentValues();asset.put("asset_code","AST-BACKUP");asset.put("name","فرن اختبار");
            asset.put("acquisition_date","2026-01-01");asset.put("cost_minor",1200000);asset.put("residual_minor",0);
            asset.put("useful_life_months",60);asset.put("depreciation_method","STRAIGHT_LINE");asset.put("currency_code","SDG");
            asset.put("branch_id",scalar(db,"SELECT id FROM branches WHERE branch_code='MAIN'"));
            asset.put("status","ACTIVE");asset.put("accumulated_depreciation_minor",20000);asset.put("created_at",System.currentTimeMillis());
            long assetId=db.insertOrThrow("fixed_assets",null,asset);
            ContentValues depreciation=new ContentValues();depreciation.put("asset_id",assetId);
            depreciation.put("period_code","2026-04");depreciation.put("amount_minor",20000);
            depreciation.put("accumulated_minor",20000);depreciation.put("journal_ref","DEP-BACKUP");
            depreciation.put("posted_at",System.currentTimeMillis());db.insertOrThrow("depreciation_entries",null,depreciation);

            ContentValues posting=new ContentValues();posting.put("day","2026-04-15");posting.put("module","workers");
            posting.put("revision",2);posting.put("entry_ref","BAK-OPS-WORKERS-20260415-R2");
            posting.put("amount_minor",105000);posting.put("updated_at",System.currentTimeMillis());
            db.insertOrThrow("bakery_operational_posting_state",null,posting);

            JSONObject snapshot=PartyDirectoryBackup.export(db);
            PartyDirectoryBackup.validate(snapshot);
            String[] tableNames={"customers","suppliers","company_bank_accounts","party_payments","party_opening_payments",
                "supplier_quick_invoices","purchase_invoices","purchase_lines","supplier_payments","exchange_rates","currencies",
                "branches","financial_periods","chart_of_accounts","gl_journal_entries","gl_journal_lines","idempotency_keys",
                "bakery_sales_posting_state","enterprise_audit_log","company_settings","countries","tax_rules","employees",
                "payroll_periods","payroll_items","fixed_assets","depreciation_entries","bakery_operational_posting_state",
                "roles","permissions","users","user_roles","role_permissions","sync_outbox","bakery_inventory_receipts"};
            int[] legacyEnds={10,19,27,28,34};
            for(int version=1;version<=4;version++) {
                JSONObject legacy=new JSONObject(snapshot.toString());
                legacy.put("schema_version",version);
                JSONObject legacyTables=legacy.getJSONObject("tables");
                for(int index=legacyEnds[version-1];index<tableNames.length;index++)legacyTables.remove(tableNames[index]);
                PartyDirectoryBackup.validate(legacy);
            }

            assertTrue(snapshot.getJSONObject("tables").has("payroll_items"));
            assertTrue(snapshot.getJSONObject("tables").has("fixed_assets"));
            assertTrue(snapshot.getJSONObject("tables").has("tax_rules"));
            assertTrue(snapshot.getJSONObject("tables").has("countries"));
            assertTrue(snapshot.getJSONObject("tables").has("bakery_operational_posting_state"));
            assertTrue(snapshot.getJSONObject("tables").has("users"));
            assertTrue(snapshot.getJSONObject("tables").has("roles"));
            assertTrue(snapshot.getJSONObject("tables").has("permissions"));
            assertTrue(snapshot.getJSONObject("tables").has("user_roles"));
            assertTrue(snapshot.getJSONObject("tables").has("role_permissions"));
            assertTrue(snapshot.getJSONObject("tables").has("sync_outbox"));
            ContentValues receipt=new ContentValues();receipt.put("source_type","SUPPLIER_PURCHASE");receipt.put("source_id","1");
            receipt.put("source_line_id","1");receipt.put("stock_date","2026-04-15");receipt.put("item_name","دقيق");
            receipt.put("unit","جوال");receipt.put("quantity_milli",1000);receipt.put("total_minor",1000);
            receipt.put("transaction_currency_code","SAR");receipt.put("fx_rate_num",600);receipt.put("fx_rate_den",1);
            receipt.put("base_total_minor",6000);receipt.put("base_unit_cost_minor",600);
            receipt.put("created_at",System.currentTimeMillis());db.insertOrThrow("bakery_inventory_receipts",null,receipt);
            snapshot=PartyDirectoryBackup.export(db);
            PartyDirectoryBackup.validate(snapshot);
            JSONObject legacyFxSnapshot=new JSONObject(snapshot.toString());
            legacyFxSnapshot.put("schema_version",6);
            org.json.JSONArray legacyReceipts=legacyFxSnapshot.getJSONObject("tables").getJSONArray("bakery_inventory_receipts");
            JSONObject legacyReceipt=legacyReceipts.getJSONObject(0);
            legacyReceipt.remove("transaction_currency_code");legacyReceipt.remove("fx_rate_num");legacyReceipt.remove("fx_rate_den");
            legacyReceipt.remove("base_total_minor");legacyReceipt.remove("base_unit_cost_minor");
            PartyDirectoryBackup.validate(legacyFxSnapshot);


            ContentValues changed=new ContentValues();changed.put("business_name","Changed");
            db.update("company_settings",changed,"id=1",null);
            db.delete("depreciation_entries",null,null);
            db.delete("fixed_assets",null,null);
            db.delete("payroll_items",null,null);
            db.delete("payroll_periods",null,null);
            db.delete("employees",null,null);
            db.delete("tax_rules",null,null);
            db.delete("bakery_operational_posting_state",null,null);
            db.delete("sync_outbox",null,null);
            db.delete("bakery_inventory_receipts",null,null);
            db.delete("role_permissions",null,null);
            db.delete("user_roles",null,null);
            db.delete("users",null,null);
            db.delete("permissions",null,null);
            db.delete("roles",null,null);

            PartyDirectoryBackup.restore(db,snapshot);
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM company_settings WHERE business_name='مخبز الاختبار'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM tax_rules WHERE tax_code='TEST'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM employees WHERE employee_code='EMP-BACKUP'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM payroll_items WHERE net_minor=105000"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM fixed_assets WHERE asset_code='AST-BACKUP'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM depreciation_entries WHERE journal_ref='DEP-BACKUP'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM bakery_operational_posting_state WHERE entry_ref='BAK-OPS-WORKERS-20260415-R2'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM users WHERE username='backup-user' AND length(pin_salt)=16 AND length(pin_hash)=32"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM user_roles ur JOIN users u ON u.id=ur.user_id JOIN roles r ON r.id=ur.role_id WHERE u.username='backup-user' AND r.role_code='CASHIER'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM role_permissions rp JOIN roles r ON r.id=rp.role_id WHERE r.role_code='CASHIER' AND rp.permission_code='SALES_CREATE'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM sync_outbox WHERE event_uuid='backup-event-1'"));
            assertEquals(1,scalar(db,"SELECT COUNT(*) FROM bakery_inventory_receipts WHERE source_id='1' AND item_name='دقيق' AND transaction_currency_code='SAR' AND fx_rate_num=600 AND base_total_minor=6000 AND base_unit_cost_minor=600"));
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
