package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import android.content.ContentValues;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Verifies base-currency weighted stock valuation and receipt idempotency. */
@RunWith(AndroidJUnit4.class)
public class BakeryPurchaseInventoryTest {
    @Test public void foreignCurrencyReceiptConvertsAndWeightsInBaseMinorUnits() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="bakery_purchase_cost_"+System.nanoTime()+".db";
        SQLiteDatabase db=null;
        try {
            db=SecureDatabase.open(context,name);
            EnterpriseSchema.ensure(db);
            db.execSQL("INSERT INTO exchange_rates(base_code,quote_code,rate_num,rate_den,effective_at,source,created_at) VALUES('SAR','SDG',600,1,'2026-12-01','test',1)");
            db.execSQL("CREATE TABLE records(day TEXT NOT NULL,module TEXT NOT NULL,payload TEXT NOT NULL,updated_at INTEGER NOT NULL,PRIMARY KEY(day,module))");
            JSONObject stock=new JSONObject();stock.put("items_rows","دقيق | 10 جوال | 1 | 500");
            ContentValues row=new ContentValues();row.put("day","2026-12-10");row.put("module","stock");row.put("payload",stock.toString());row.put("updated_at",1);
            db.insertOrThrow("records",null,row);

            // 10 units at 500 SDG each; receive 10 units at SAR 1 each (600 SDG).
            BakeryPurchaseInventory.receive(db,"SUPPLIER_INVOICE","77","1","2026-12-17",
                "دقيق","جوال",10000,1000,100,"SAR","owner");

            android.database.Cursor c=db.rawQuery("SELECT payload FROM records WHERE day='2026-12-17' AND module='stock'",null);
            JSONObject updated;try{assertTrue(c.moveToFirst());updated=new JSONObject(c.getString(0));}finally{c.close();}
            assertEquals(550L,updated.getJSONObject("unit_cost_minor").getLong("دقيق"));
            assertTrue(updated.getString("items_rows").contains("20 جوال"));
            assertTrue(updated.getString("items_rows").endsWith("| 550"));

            c=db.rawQuery("SELECT transaction_currency_code,fx_rate_num,fx_rate_den,base_total_minor,base_unit_cost_minor FROM bakery_inventory_receipts WHERE source_type='SUPPLIER_INVOICE' AND source_id='77' AND source_line_id='1'",null);
            try{assertTrue(c.moveToFirst());assertEquals("SAR",c.getString(0));assertEquals(600L,c.getLong(1));assertEquals(1L,c.getLong(2));assertEquals(6000L,c.getLong(3));assertEquals(600L,c.getLong(4));}finally{c.close();}

            try {
                BakeryPurchaseInventory.receive(db,"SUPPLIER_INVOICE","77","1","2026-12-17",
                    "دقيق","جوال",10000,1000,100,"SAR","owner");
                fail("duplicate receipt must be rejected");
            } catch(IllegalStateException expected) { }
        } finally {
            if(db!=null)db.close();
            context.deleteDatabase(name);context.deleteDatabase(name+"-wal");context.deleteDatabase(name+"-shm");
        }
    }

    @Test public void foreignCurrencyPurchaseWithoutDatedRateIsRejected() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="bakery_purchase_no_fx_"+System.nanoTime()+".db";
        SQLiteDatabase db=null;
        try {
            db=SecureDatabase.open(context,name);EnterpriseSchema.ensure(db);
            db.execSQL("UPDATE currencies SET active=1 WHERE code='SAR'");
            try {
                BakeryStockCost.purchaseUnitCostInBaseMinor(db,"2026-12-17","SAR",100);
                fail("missing dated FX rate must be rejected");
            } catch(IllegalStateException expected) { }
        } finally {if(db!=null)db.close();context.deleteDatabase(name);context.deleteDatabase(name+"-wal");context.deleteDatabase(name+"-shm");}
    }
    @Test public void inverseDatedExchangeRateIsAcceptedForStockValuation() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="bakery_purchase_inverse_fx_"+System.nanoTime()+".db";
        SQLiteDatabase db=null;
        try {
            db=SecureDatabase.open(context,name);EnterpriseSchema.ensure(db);
            db.execSQL("INSERT INTO exchange_rates(base_code,quote_code,rate_num,rate_den,effective_at,source,created_at) VALUES('SDG','SAR',1,600,'2026-12-01','test-inverse',1)");
            assertEquals(600L,BakeryStockCost.purchaseUnitCostInBaseMinor(db,"2026-12-17","SAR",100));
        } finally {if(db!=null)db.close();context.deleteDatabase(name);context.deleteDatabase(name+"-wal");context.deleteDatabase(name+"-shm");}
    }

}
