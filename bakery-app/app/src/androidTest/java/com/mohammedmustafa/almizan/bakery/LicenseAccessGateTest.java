package com.mohammedmustafa.almizan.bakery;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Map;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LicenseAccessGateTest {
    private Context context;
    private SharedPreferences canonical;
    private SharedPreferences legacy;
    private Map<String,?> canonicalBefore;
    private Map<String,?> legacyBefore;

    @Before public void setUp() {
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        canonical=context.getSharedPreferences("MainActivity_preferences",Context.MODE_PRIVATE);
        legacy=context.getSharedPreferences("MainActivity",Context.MODE_PRIVATE);
        canonicalBefore=canonical.getAll();
        legacyBefore=legacy.getAll();
        canonical.edit().clear().commit();
        legacy.edit().clear().commit();
    }

    @After public void restorePreferences() {
        restore(canonical,canonicalBefore);
        restore(legacy,legacyBefore);
    }

    private static void restore(SharedPreferences prefs,Map<String,?> values) {
        SharedPreferences.Editor e=prefs.edit().clear();
        for(Map.Entry<String,?> item:values.entrySet()) {
            Object v=item.getValue(); String k=item.getKey();
            if(v instanceof String)e.putString(k,(String)v);
            else if(v instanceof Long)e.putLong(k,(Long)v);
            else if(v instanceof Integer)e.putInt(k,(Integer)v);
            else if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
            else if(v instanceof Float)e.putFloat(k,(Float)v);
            else if(v instanceof java.util.Set)e.putStringSet(k,(java.util.Set<String>)v);
        }
        assertTrue(e.commit());
    }

    @Test public void expiredSevenDayTrialDoesNotLockApplicationAccess() {
        long now=System.currentTimeMillis();
        canonical.edit().putLong("trial_start",now-8L*24L*60L*60L*1000L)
            .putLong("trial_last_seen",now).remove("license_token")
            .remove("trial_clock_rollback_detected").commit();
        assertTrue("Expired trial must not lock the local accounting workspace",LicenseAccessGate.isAccessAllowed(context));
    }

    @Test public void localWorkspaceAccessDoesNotDependOnTrialState() {
        long now=System.currentTimeMillis();
        canonical.edit().putLong("trial_start",now-6L*24L*60L*60L*1000L)
            .putLong("trial_last_seen",now).remove("license_token")
            .remove("trial_clock_rollback_detected").commit();
        assertTrue("Valid trial must remain available before the seven-day limit",LicenseAccessGate.isAccessAllowed(context));
    }

    @Test public void ignoresExpiredLegacyGateState() {
        long started=System.currentTimeMillis()-9L*24L*60L*60L*1000L;
        long seen=System.currentTimeMillis();
        legacy.edit().putLong("trial_start",started).putLong("trial_last_seen",seen).commit();
        assertTrue("Legacy expired trial state must not lock the local workspace",LicenseAccessGate.isAccessAllowed(context));
        assertEquals("Legacy metadata is not rewritten",0L,canonical.getLong("trial_start",0L));
    }

    @Test public void historicalTrialTimestampsDoNotAffectAccess() {
        long now=System.currentTimeMillis();
        long earlier=now-9L*24L*60L*60L*1000L;
        long later=now-2L*24L*60L*60L*1000L;
        canonical.edit().putLong("trial_start",later).putLong("trial_last_seen",now).commit();
        legacy.edit().putLong("trial_start",earlier).putLong("trial_last_seen",now).commit();
        assertTrue("Historical trial timestamps must not lock the local workspace",LicenseAccessGate.isAccessAllowed(context));
        assertEquals("Canonical historical timestamp remains unchanged",later,canonical.getLong("trial_start",0L));
    }
    @Test public void expiredOrMalformedLicenseTokenCannotStartFreshTrial() {
        canonical.edit().clear().putString("license_token","invalid.expired.token").commit();
        assertTrue("Invalid or expired token must not lock local accounting data",LicenseAccessGate.isAccessAllowed(context));
        assertEquals("Trial metadata remains untouched",0L,canonical.getLong("trial_start",0L));
    }

}
