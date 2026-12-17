package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.util.Base64;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Local employee identity, PIN verification and branch-scoped role assignment. */
final class EnterpriseUserService {
    private static final int PIN_ITERATIONS=160000;
    private EnterpriseUserService() {}

    static void ensureOwner(Context context,SQLiteDatabase db) {
        SharedPreferences prefs=context.getSharedPreferences(MainActivity.class.getSimpleName(),Context.MODE_PRIVATE);
        String encodedSalt=prefs.getString("pin_salt","");
        String encodedHash=prefs.getString("pin_hash","");
        if(encodedSalt==null||encodedSalt.isEmpty()||encodedHash==null||encodedHash.isEmpty())
            throw new SecurityException("تعذر ربط كلمة مرور المالك بحساب الدفاتر");
        byte[] salt=Base64.decode(encodedSalt,Base64.NO_WRAP),hash=Base64.decode(encodedHash,Base64.NO_WRAP);
        if(salt.length<16||hash.length<32)throw new SecurityException("بيانات اعتماد المالك غير صالحة");
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try {
            ContentValues owner=new ContentValues();owner.put("username","owner");owner.put("display_name","مالك المنشأة");
            owner.put("pin_salt",salt);owner.put("pin_hash",hash);owner.put("active",1);owner.put("created_at",System.currentTimeMillis());
            db.insertWithOnConflict("users",null,owner,SQLiteDatabase.CONFLICT_IGNORE);
            ContentValues credentials=new ContentValues();credentials.put("pin_salt",salt);credentials.put("pin_hash",hash);credentials.put("active",1);
            db.update("users",credentials,"username='owner'",null);
            db.execSQL("INSERT OR IGNORE INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username='owner' AND r.role_code='OWNER' AND b.branch_code='MAIN'");
            if(own)db.setTransactionSuccessful();
        } finally {if(own)db.endTransaction();}
        Cursor periods=db.rawQuery("SELECT COUNT(*) FROM financial_periods",null);boolean init;
        try{periods.moveToFirst();init=periods.getLong(0)==0;}finally{periods.close();}
        if(init){java.util.Calendar c=java.util.Calendar.getInstance();int y=c.get(java.util.Calendar.YEAR);
            FinancialPeriodService.openAuthorized(db,"FY-"+y,y+"-01-01",y+"-12-31","owner","MAIN");}
    }

    static boolean authenticate(SQLiteDatabase db,String username,String pin) {
        if(db==null||blank(username)||blank(pin)||!pin.matches("[0-9]{6,32}"))return false;
        Cursor c=db.rawQuery("SELECT pin_salt,pin_hash FROM users WHERE username=? AND active=1",new String[]{username.trim()});
        try {
            if(!c.moveToFirst())return false;
            byte[] salt=c.getBlob(0),expected=c.getBlob(1);
            if(salt==null||salt.length<16||expected==null||expected.length<32)return false;
            if(MessageDigest.isEqual(expected,derive(pin,salt)))return true;
            // Backward compatibility: the original owner PIN used PBKDF2-HMAC-SHA1/120k.
            PBEKeySpec legacy=new PBEKeySpec(pin.toCharArray(),salt,120000,256);
            try{return MessageDigest.isEqual(expected,SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(legacy).getEncoded());}
            finally{legacy.clearPassword();}
        } catch(Exception e){return false;} finally{c.close();}
    }

    static void saveEmployee(SQLiteDatabase db,String actor,String username,String displayName,String pin,String roleCode) {
        PermissionService.requirePermission(db,actor,"MAIN","USERS_MANAGE");
        if(blank(username)||!username.matches("[A-Za-z0-9_.-]{3,32}")||"owner".equalsIgnoreCase(username.trim()))
            throw new IllegalArgumentException("اسم المستخدم يجب أن يكون 3 إلى 32 حرفًا إنجليزيًا أو رقمًا، ولا يجوز استخدام owner");
        if(blank(displayName)||displayName.trim().length()<2)throw new IllegalArgumentException("أدخل اسم الموظف");
        if(!allowedRole(roleCode))throw new IllegalArgumentException("الدور الوظيفي غير مسموح");
        boolean exists=false;Cursor check=db.rawQuery("SELECT id FROM users WHERE username=?",new String[]{username.trim()});
        try{exists=check.moveToFirst();}finally{check.close();}
        if(!exists&&(pin==null||!pin.matches("[0-9]{6,32}")))throw new IllegalArgumentException("أنشئ رقمًا سريًا من 6 إلى 32 رقمًا");
        if(pin!=null&&!pin.isEmpty()&&!pin.matches("[0-9]{6,32}"))throw new IllegalArgumentException("الرقم السري يجب أن يتكون من 6 إلى 32 رقمًا");
        byte[] salt=null,hash=null;
        if(pin!=null&&!pin.isEmpty()){salt=new byte[16];new SecureRandom().nextBytes(salt);hash=derive(pin,salt);}
        db.beginTransaction();
        try {
            ContentValues user=new ContentValues();user.put("display_name",displayName.trim());user.put("active",1);
            if(salt!=null){user.put("pin_salt",salt);user.put("pin_hash",hash);}
            if(exists)db.update("users",user,"username=?",new String[]{username.trim()});
            else{user.put("username",username.trim());user.put("created_at",System.currentTimeMillis());db.insertOrThrow("users",null,user);}
            db.delete("user_roles","user_id=(SELECT id FROM users WHERE username=?)",new String[]{username.trim()});
            db.execSQL("INSERT INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username=? AND r.role_code=? AND b.branch_code='MAIN'",
                new Object[]{username.trim(),roleCode});
            ContentValues audit=new ContentValues();audit.put("actor",actor);audit.put("action",exists?"EMPLOYEE_UPDATED":"EMPLOYEE_CREATED");
            audit.put("entity_type","USER");audit.put("entity_ref",username.trim());audit.put("details","role="+roleCode);audit.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("enterprise_audit_log",null,audit);
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }

    static void setActive(SQLiteDatabase db,String actor,String username,boolean active) {
        PermissionService.requirePermission(db,actor,"MAIN","USERS_MANAGE");
        if(blank(username)||"owner".equalsIgnoreCase(username.trim())||username.trim().equalsIgnoreCase(actor))throw new SecurityException("لا يمكن تعطيل حساب المالك أو حساب الجلسة الحالية");
        db.beginTransaction();
        try {
            ContentValues v=new ContentValues();v.put("active",active?1:0);
            if(db.update("users",v,"username=?",new String[]{username.trim()})!=1)throw new IllegalArgumentException("الموظف غير موجود");
            ContentValues audit=new ContentValues();audit.put("actor",actor);audit.put("action",active?"EMPLOYEE_ENABLED":"EMPLOYEE_DISABLED");
            audit.put("entity_type","USER");audit.put("entity_ref",username.trim());audit.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("enterprise_audit_log",null,audit);db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }


    /** Factory authorization is resolved only against the factory database; no bakery database is opened or queried. */
    static void requireLocalFactoryUser(SQLiteDatabase factoryDb,String username) {
        if(factoryDb==null||blank(username))throw new SecurityException("جلسة المصنع غير صالحة");
        Cursor user=factoryDb.rawQuery("SELECT active FROM users WHERE username=?",new String[]{username.trim()});
        try {
            if(!user.moveToFirst())throw new SecurityException("حساب الموظف غير موجود في حسابات المصنع. اطلب من مالك المصنع إنشاء حساب مستقل.");
            if(user.getInt(0)!=1)throw new SecurityException("حساب الموظف معطل في المصنع");
        } finally {user.close();}
        Cursor roles=factoryDb.rawQuery("SELECT COUNT(*) FROM user_roles ur JOIN branches b ON b.id=ur.branch_id WHERE ur.user_id=(SELECT id FROM users WHERE username=?) AND b.branch_code='MAIN'",new String[]{username.trim()});
        try {roles.moveToFirst();if(roles.getLong(0)==0)throw new SecurityException("لا توجد صلاحية فرع للمستخدم داخل المصنع");}
        finally {roles.close();}
    }

    /** Opens the production bakery database and copies the authenticated employee into the isolated factory ledger. */
    static void syncUserFromBakery(Context context,SQLiteDatabase target,String username) {
        SQLiteDatabase source=SecureDatabase.open(context,"almizan_bakery_250.db");
        try { syncUserFromBakery(source,target,username); }
        finally { source.close(); }
    }

    /** Testable source/target boundary; only active identity and MAIN role assignments are copied. */
    static void syncUserFromBakery(SQLiteDatabase source,SQLiteDatabase target,String username) {
        if(source==null||target==null||blank(username))throw new SecurityException("جلسة الموظف غير صالحة");
        if("owner".equals(username))return;
        Cursor user=source.rawQuery("SELECT display_name,pin_salt,pin_hash,active FROM users WHERE username=?",new String[]{username});
        String display;byte[] salt,hash;int active;
        try {
            if(!user.moveToFirst())throw new SecurityException("حساب الموظف غير موجود في سجل المخبز");
            display=user.getString(0);salt=user.getBlob(1);hash=user.getBlob(2);active=user.getInt(3);
        } finally {user.close();}
        if(active!=1)throw new SecurityException("حساب الموظف معطل");
        boolean own=!target.inTransaction();if(own)target.beginTransaction();
        try {
            ContentValues values=new ContentValues();values.put("display_name",display);values.put("pin_salt",salt);values.put("pin_hash",hash);
            values.put("active",1);values.put("created_at",System.currentTimeMillis());
            target.insertWithOnConflict("users",null,withUsername(values,username),SQLiteDatabase.CONFLICT_IGNORE);
            target.update("users",values,"username=?",new String[]{username});
            target.delete("user_roles","user_id=(SELECT id FROM users WHERE username=?)",new String[]{username});
            Cursor roles=source.rawQuery("SELECT r.role_code FROM user_roles ur JOIN roles r ON r.id=ur.role_id JOIN branches b ON b.id=ur.branch_id WHERE ur.user_id=(SELECT id FROM users WHERE username=?) AND b.branch_code='MAIN'",new String[]{username});
            try {
                while(roles.moveToNext())target.execSQL("INSERT OR IGNORE INTO user_roles(user_id,role_id,branch_id) SELECT u.id,r.id,b.id FROM users u,roles r,branches b WHERE u.username=? AND r.role_code=? AND b.branch_code='MAIN'",new Object[]{username,roles.getString(0)});
            } finally {roles.close();}
            if(own)target.setTransactionSuccessful();
        } finally {if(own)target.endTransaction();}
    }

    private static ContentValues withUsername(ContentValues source,String username) {
        ContentValues values=new ContentValues(source);values.put("username",username);return values;
    }

    private static boolean allowedRole(String role){return "MANAGER".equals(role)||"ACCOUNTANT".equals(role)||"STOREKEEPER".equals(role)||"CASHIER".equals(role)||"AUDITOR".equals(role);}
    private static byte[] derive(String pin,byte[] salt){
        try{PBEKeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,PIN_ITERATIONS,256);
            try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
            finally{spec.clearPassword();}
        }catch(Exception e){throw new IllegalStateException("تعذر إنشاء بيانات الرقم السري",e);}
    }
    private static boolean blank(String s){return s==null||s.trim().isEmpty();}
}
