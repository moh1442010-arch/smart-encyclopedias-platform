package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.util.Base64;
import net.zetetic.database.sqlcipher.SQLiteDatabase;

/** Maps the existing device-owner PIN to a least-surprise OWNER account in each isolated ledger. */
final class EnterpriseUserService {
    private EnterpriseUserService() {}

    static void ensureOwner(Context context,SQLiteDatabase db) {
        SharedPreferences prefs=context.getSharedPreferences(MainActivity.class.getSimpleName(),Context.MODE_PRIVATE);
        String encodedSalt=prefs.getString("pin_salt","");
        String encodedHash=prefs.getString("pin_hash","");
        if(encodedSalt==null||encodedSalt.isEmpty()||encodedHash==null||encodedHash.isEmpty())
            throw new SecurityException("تعذر ربط كلمة مرور المالك بحساب الدفاتر");
        byte[] salt=Base64.decode(encodedSalt,Base64.NO_WRAP);
        byte[] hash=Base64.decode(encodedHash,Base64.NO_WRAP);
        if(salt.length<16||hash.length<32)throw new SecurityException("بيانات اعتماد المالك غير صالحة");

        boolean ownTransaction=!db.inTransaction();
        if(ownTransaction)db.beginTransaction();
        try {
            ContentValues owner=new ContentValues();
            owner.put("username","owner");
            owner.put("display_name","مالك المنشأة");
            owner.put("pin_salt",salt);
            owner.put("pin_hash",hash);
            owner.put("active",1);
            owner.put("created_at",System.currentTimeMillis());
            db.insertWithOnConflict("users",null,owner,SQLiteDatabase.CONFLICT_IGNORE);

            ContentValues credentials=new ContentValues();
            credentials.put("pin_salt",salt);
            credentials.put("pin_hash",hash);
            credentials.put("active",1);
            db.update("users",credentials,"username='owner'",null);
            db.execSQL("INSERT OR IGNORE INTO user_roles(user_id,role_id,branch_id) "+
                "SELECT u.id,r.id,b.id FROM users u,roles r,branches b "+
                "WHERE u.username='owner' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
            if(ownTransaction)db.setTransactionSuccessful();
        } finally {
            if(ownTransaction)db.endTransaction();
        }

        Cursor periods=db.rawQuery("SELECT COUNT(*) FROM financial_periods",null);
        boolean initializePeriod;
        try { periods.moveToFirst();initializePeriod=periods.getLong(0)==0; }
        finally { periods.close(); }
        if(initializePeriod) {
            java.util.Calendar calendar=java.util.Calendar.getInstance();
            int year=calendar.get(java.util.Calendar.YEAR);
            FinancialPeriodService.openAuthorized(db,"FY-"+year,year+"-01-01",year+"-12-31","owner","MAIN");
        }
    }
}
