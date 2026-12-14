package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.util.Base64;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FactoryOperationalPostingTest {
    @Test public void factoryOperationsPostBalancedJournalsAndRollbackWhenPeriodIsClosed() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String database="factory_posting_"+System.currentTimeMillis()+".db";
        SharedPreferences prefs=context.getSharedPreferences(MainActivity.class.getSimpleName(),Context.MODE_PRIVATE);
        String oldSalt=prefs.getString("pin_salt",null),oldHash=prefs.getString("pin_hash",null);
        prefs.edit().putString("pin_salt",Base64.encodeToString(new byte[16],Base64.NO_WRAP))
            .putString("pin_hash",Base64.encodeToString(new byte[32],Base64.NO_WRAP)).commit();

        FactoryActivity.DB helper=null;
        SQLiteDatabase db=null;
        try {
            helper=new FactoryActivity.DB(context,database);
            db=helper.getWritableDatabase();
            EnterpriseSchema.ensure(db);
            EnterpriseUserService.ensureOwner(context,db);
            EnterpriseSession.start("owner","MAIN");

            long supplier=helper.addFactoryParty("supplier","مورد اختبار","249900000101","");
            long customer=helper.addFactoryParty("customer","عميل اختبار","249900000102","");
            helper.createMaterial("سكر","كجم",1000,100);
            helper.receive("دقيق","كجم",1000,500,supplier,"مورد اختبار",100,100,"BK-PUR-1");
            helper.saveProduct("خبز اختبار","خبائز",1000,"قطعة");
            long product=helper.id("products","خبز اختبار");
            long material=helper.id("materials","دقيق");
            assertTrue(product>0&&material>0);
            helper.exec("INSERT INTO recipe(product_id,material_id,qty) VALUES(?,?,?)",
                new String[]{String.valueOf(product),String.valueOf(material),"500"});
            helper.finalizeProduction(product,"BATCH-GL-1",1,1000,100,50);
            helper.sell(product,customer,200,1000,300,200,"عميل اختبار","BK-SALE-1","نقطة البيع");
            helper.collect(customer,"عميل اختبار",100,400,"BK-COL-1");
            helper.paySupplier(supplier,"مورد اختبار",100,200,"BK-PAY-1");
            helper.addExpense("كهرباء",50,"اختبار مصروف",false,"");
            helper.consumeRaw("دقيق",100,"استهلاك يدوي للاختبار");
            helper.waste(product,50,"اختبار تلف");

            assertEquals("Expected purchase, production, sale, COGS, collection, supplier payment, expense, raw use and waste journals",
                10L,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE status='POSTED'"));
            assertEquals("Every posted factory journal must balance independently",0L,
                scalar(db,"SELECT COUNT(*) FROM (SELECT e.id FROM gl_journal_entries e JOIN gl_journal_lines l ON l.entry_id=e.id WHERE e.status='POSTED' GROUP BY e.id HAVING COUNT(l.id)<2 OR SUM(l.base_debit_minor)<>SUM(l.base_credit_minor))"));
            assertEquals(1L,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='FACTORY_SALE' AND source_id='1'"));
            assertEquals(1L,scalar(db,"SELECT COUNT(*) FROM gl_journal_entries WHERE source_type='FACTORY_PRODUCTION' AND source_id='BATCH-GL-1'"));

            int year=java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
            FinancialPeriodService.closeAuthorized(db,"FY-"+year,"owner","MAIN");
            long stockBefore=scalar(db,"SELECT qty FROM finished WHERE product_id="+product);
            long salesBefore=scalar(db,"SELECT COUNT(*) FROM sales");
            boolean closedPeriodBlocked=false;
            try { helper.sell(product,customer,50,250,250,0,"عميل اختبار","","نقطة البيع"); }
            catch(IllegalStateException expected) { closedPeriodBlocked=true; }
            assertTrue("A source operation must fail when its GL cannot post to a closed period",closedPeriodBlocked);
            assertEquals("Source inventory changes must roll back with failed journal posting",stockBefore,
                scalar(db,"SELECT qty FROM finished WHERE product_id="+product));
            assertEquals("Source sale document must roll back with failed journal posting",salesBefore,
                scalar(db,"SELECT COUNT(*) FROM sales"));
        } finally {
            EnterpriseSession.end();
            if(db!=null&&db.isOpen())db.close();
            if(helper!=null)helper.close();
            context.deleteDatabase(database);
            context.deleteDatabase(database+"-wal");
            context.deleteDatabase(database+"-shm");
            SharedPreferences.Editor restore=prefs.edit();
            if(oldSalt==null)restore.remove("pin_salt");else restore.putString("pin_salt",oldSalt);
            if(oldHash==null)restore.remove("pin_hash");else restore.putString("pin_hash",oldHash);
            restore.commit();
        }
    }

    private static long scalar(SQLiteDatabase db,String sql) {
        Cursor c=db.rawQuery(sql,null);
        try { assertTrue(c.moveToFirst());return c.getLong(0); }
        finally { c.close(); }
    }
}
