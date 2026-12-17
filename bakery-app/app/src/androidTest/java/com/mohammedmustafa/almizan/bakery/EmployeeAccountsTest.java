package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import static org.junit.Assert.*;

/** Exercises the employee account boundary against an isolated encrypted test database. */
@RunWith(AndroidJUnit4.class)
public class EmployeeAccountsTest {
    @Test public void employeeLoginRoleAuthorizationAndDeactivationAreEnforced() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String databaseName="employee_accounts_test_"+System.nanoTime()+".db";
        SQLiteDatabase db=null;
        try {
            db=SecureDatabase.open(context,databaseName);
            EnterpriseSchema.ensure(db);
            byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
            byte[] ownerHash=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(new PBEKeySpec("123456".toCharArray(),salt,120000,256)).getEncoded();
            SharedPreferences prefs=context.getSharedPreferences(MainActivity.class.getSimpleName(),Context.MODE_PRIVATE);
            prefs.edit().putString("pin_salt",Base64.getEncoder().encodeToString(salt))
                .putString("pin_hash",Base64.getEncoder().encodeToString(ownerHash)).commit();
            EnterpriseUserService.ensureOwner(context,db);
            assertTrue("legacy owner PIN remains valid",EnterpriseUserService.authenticate(db,"owner","123456"));
            EnterpriseUserService.saveEmployee(db,"owner","manager01","مدير التشغيل","111111","MANAGER");
            assertTrue(PermissionService.hasPermission(db,"manager01","MAIN","USERS_MANAGE"));
            assertFalse(PermissionService.hasPermission(db,"manager01","MAIN","BACKUP_RESTORE"));
            EnterpriseUserService.saveEmployee(db,"manager01","cashier01","موظف الصندوق","654321","CASHIER");
            try {
                EnterpriseUserService.setActive(db,"manager01","manager01",false);
                fail("a manager cannot deactivate their own active session");
            } catch(SecurityException expected) { }
            assertTrue(EnterpriseUserService.authenticate(db,"cashier01","654321"));
            assertTrue(PermissionService.hasPermission(db,"cashier01","MAIN","SALES_CREATE"));
            assertFalse(PermissionService.hasPermission(db,"cashier01","MAIN","USERS_MANAGE"));
            try {
                PermissionService.requirePermission(db,"cashier01","MAIN","USERS_MANAGE");
                fail("cashier must not manage employee accounts");
            } catch(SecurityException expected) { }
            EnterpriseUserService.setActive(db,"owner","cashier01",false);
            assertFalse("disabled employee cannot authenticate",EnterpriseUserService.authenticate(db,"cashier01","654321"));
            assertTrue("owner remains active",EnterpriseUserService.authenticate(db,"owner","123456"));
        } finally {
            if(db!=null)db.close();
            context.deleteDatabase(databaseName);
        }
    }
    @Test public void factoryCopiesCurrentRoleAndRejectsDisabledBakeryAccount() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String suffix=String.valueOf(System.nanoTime());
        String sourceName="employee_source_"+suffix+".db",targetName="employee_target_"+suffix+".db";
        SQLiteDatabase source=null,target=null;
        try {
            source=SecureDatabase.open(context,sourceName);
            target=SecureDatabase.open(context,targetName);
            EnterpriseSchema.ensure(source);EnterpriseSchema.ensure(target);
            byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
            byte[] ownerHash=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(new PBEKeySpec("123456".toCharArray(),salt,120000,256)).getEncoded();
            SharedPreferences prefs=context.getSharedPreferences(MainActivity.class.getSimpleName(),Context.MODE_PRIVATE);
            String oldSalt=prefs.getString("pin_salt",null),oldHash=prefs.getString("pin_hash",null);
            prefs.edit().putString("pin_salt",Base64.getEncoder().encodeToString(salt))
                .putString("pin_hash",Base64.getEncoder().encodeToString(ownerHash)).commit();
            try {
                EnterpriseUserService.ensureOwner(context,source);
                EnterpriseUserService.saveEmployee(source,"owner","syncmanager","مدير النقل","777777","MANAGER");
                EnterpriseUserService.syncUserFromBakery(source,target,"syncmanager");
                assertTrue(EnterpriseUserService.authenticate(target,"syncmanager","777777"));
                assertTrue(PermissionService.hasPermission(target,"syncmanager","MAIN","USERS_MANAGE"));
                EnterpriseUserService.saveEmployee(source,"owner","syncmanager","مدير النقل","777777","ACCOUNTANT");
                EnterpriseUserService.syncUserFromBakery(source,target,"syncmanager");
                assertTrue("role changes must replace stale factory grants",PermissionService.hasPermission(target,"syncmanager","MAIN","JOURNAL_POST"));
                assertFalse("old manager-only grant must be removed",PermissionService.hasPermission(target,"syncmanager","MAIN","USERS_MANAGE"));
                EnterpriseUserService.setActive(source,"owner","syncmanager",false);
                try {
                    EnterpriseUserService.syncUserFromBakery(source,target,"syncmanager");
                    fail("disabled bakery identity must not open factory");
                } catch(SecurityException expected) { }
            } finally {
                if(oldSalt==null)prefs.edit().remove("pin_salt").commit();else prefs.edit().putString("pin_salt",oldSalt).commit();
                if(oldHash==null)prefs.edit().remove("pin_hash").commit();else prefs.edit().putString("pin_hash",oldHash).commit();
            }
        } finally {
            if(source!=null)source.close();if(target!=null)target.close();
            context.deleteDatabase(sourceName);context.deleteDatabase(sourceName+"-wal");context.deleteDatabase(sourceName+"-shm");
            context.deleteDatabase(targetName);context.deleteDatabase(targetName+"-wal");context.deleteDatabase(targetName+"-shm");
        }
    }

    @Test public void factoryAuthorizationUsesOnlyFactoryLocalAccounts() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String databaseName="factory_local_users_"+System.nanoTime()+".db";
        SQLiteDatabase factory=null;
        SharedPreferences prefs=context.getSharedPreferences(MainActivity.class.getSimpleName(),Context.MODE_PRIVATE);
        String oldSalt=prefs.getString("pin_salt",null),oldHash=prefs.getString("pin_hash",null);
        try {
            factory=SecureDatabase.open(context,databaseName);
            EnterpriseSchema.ensure(factory);
            byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
            byte[] ownerHash=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(new PBEKeySpec("123456".toCharArray(),salt,120000,256)).getEncoded();
            prefs.edit().putString("pin_salt",Base64.getEncoder().encodeToString(salt))
                .putString("pin_hash",Base64.getEncoder().encodeToString(ownerHash)).commit();
            EnterpriseUserService.ensureOwner(context,factory);
            EnterpriseUserService.saveEmployee(factory,"owner","factoryclerk","موظف المصنع","777777","STOREKEEPER");
            EnterpriseUserService.requireLocalFactoryUser(factory,"factoryclerk");
            try {
                EnterpriseUserService.requireLocalFactoryUser(factory,"bakery_only_user");
                fail("a bakery-only account must not be authorized in the factory");
            } catch(SecurityException expected) { }
            EnterpriseUserService.setActive(factory,"owner","factoryclerk",false);
            try {
                EnterpriseUserService.requireLocalFactoryUser(factory,"factoryclerk");
                fail("a disabled factory account must not open the factory");
            } catch(SecurityException expected) { }
        } finally {
            if(oldSalt==null)prefs.edit().remove("pin_salt").commit();else prefs.edit().putString("pin_salt",oldSalt).commit();
            if(oldHash==null)prefs.edit().remove("pin_hash").commit();else prefs.edit().putString("pin_hash",oldHash).commit();
            if(factory!=null)factory.close();
            context.deleteDatabase(databaseName);context.deleteDatabase(databaseName+"-wal");context.deleteDatabase(databaseName+"-shm");
        }
    }

}
