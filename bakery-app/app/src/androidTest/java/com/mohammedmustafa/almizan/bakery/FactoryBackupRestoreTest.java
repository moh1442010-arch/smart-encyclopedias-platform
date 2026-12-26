package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import android.database.Cursor;
import android.content.ContentValues;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FactoryBackupRestoreTest {
    @Test public void restoresFactoryDataAndIdentityWithoutChangingBakeryIdentity() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String database="factory_backup_test_"+System.currentTimeMillis()+".db";
        // Never delete or overwrite the user's live almizan_factory_1.db during tests.
        android.content.SharedPreferences factory=context.getSharedPreferences("factory_profile",Context.MODE_PRIVATE);
        android.content.SharedPreferences bakery=context.getSharedPreferences("bakery_profile",Context.MODE_PRIVATE);
        factory.edit().putString("business_name","مصنع الاختبار").commit();
        bakery.edit().putString("business_name","مخبز الاختبار").commit();

        SQLiteDatabase db=SecureDatabase.open(context,database);
        String factoryPin=String.valueOf(System.currentTimeMillis());
        try {
            EnterpriseSchema.ensure(db);
            ContentValues owner=new ContentValues();owner.put("username","owner");owner.put("display_name","Factory Owner");
            owner.put("pin_salt",new byte[16]);owner.put("pin_hash",new byte[32]);owner.put("active",1);owner.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("users",null,owner);
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='owner' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
            EnterpriseUserService.saveEmployee(db,"owner","factory_mgr","مدير المصنع",factoryPin,"MANAGER");
            db.execSQL("CREATE TABLE IF NOT EXISTS materials(id INTEGER PRIMARY KEY,name TEXT UNIQUE,unit TEXT,qty INTEGER NOT NULL DEFAULT 0,value INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("INSERT INTO materials(name,unit,qty,value) VALUES('backup-test-material','kg',17,8500)");
            db.execSQL("CREATE TABLE IF NOT EXISTS factory_customers(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE,phone TEXT NOT NULL DEFAULT '',iban TEXT NOT NULL DEFAULT '',created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            db.execSQL("INSERT INTO factory_customers(name,phone,iban) VALUES('Factory Test Customer','249900000010','SD00000000000000000001')");
        } finally { db.close(); }

        JSONObject snapshot=FactoryBackup.export(context,database);
        FactoryBackup.validate(snapshot);
        assertEquals("مصنع الاختبار",snapshot.getJSONObject("profile").getString("business_name"));
        assertTrue(snapshot.getJSONObject("enterprise_snapshot").getJSONObject("tables").has("users"));

        db=SecureDatabase.open(context,database);
        try {
            db.execSQL("UPDATE materials SET qty=99,value=99000 WHERE name='backup-test-material'");
            db.execSQL("DELETE FROM factory_customers");
        } finally { db.close(); }
        factory.edit().putString("business_name","اسم معدل بعد النسخة").commit();

        FactoryBackup.restore(context,snapshot,database);
        db=SecureDatabase.open(context,database);
        try {
            Cursor material=db.rawQuery("SELECT qty,value FROM materials WHERE name='backup-test-material'",null);
            try { assertTrue(material.moveToFirst());assertEquals(17,material.getLong(0));assertEquals(8500,material.getLong(1)); }
            finally { material.close(); }
            Cursor party=db.rawQuery("SELECT phone,iban FROM factory_customers WHERE name='Factory Test Customer'",null);
            try { assertTrue(party.moveToFirst());assertEquals("249900000010",party.getString(0));assertEquals("SD00000000000000000001",party.getString(1)); }
            finally { party.close(); }
            assertTrue(EnterpriseUserService.authenticate(db,"factory_mgr",factoryPin));
            assertTrue(PermissionService.hasPermission(db,"factory_mgr","MAIN","USERS_MANAGE"));
        } finally { db.close(); }

        assertEquals("مصنع الاختبار",factory.getString("business_name",""));
        assertEquals("مخبز الاختبار",bakery.getString("business_name",""));
        context.deleteDatabase(database);
        context.deleteDatabase(database+"-wal");
        context.deleteDatabase(database+"-shm");
        factory.edit().clear().commit();
        bakery.edit().clear().commit();
    }
}
