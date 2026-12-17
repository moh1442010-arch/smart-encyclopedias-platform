package com.mohammedmustafa.almizan.bakery;

import android.content.ContentValues;
import android.database.Cursor;
import android.util.Base64;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;

/** Portable snapshot for offline party master records and company receiving accounts. */
final class PartyDirectoryBackup {
    static final String TYPE="almizan_party_directory_backup";
    private static final String[] TABLES={"customers","suppliers","company_bank_accounts","party_payments","party_opening_payments","supplier_quick_invoices","purchase_invoices","purchase_lines","supplier_payments","exchange_rates","currencies","branches","financial_periods","chart_of_accounts","gl_journal_entries","gl_journal_lines","idempotency_keys","bakery_sales_posting_state","enterprise_audit_log","company_settings","countries","tax_rules","employees","payroll_periods","payroll_items","fixed_assets","depreciation_entries","bakery_operational_posting_state","roles","permissions","users","user_roles","role_permissions","sync_outbox","bakery_inventory_receipts"};
    private static final String[][] COLUMNS={
        {"id","customer_code","name","phone","address","opening_balance_minor","currency_code","credit_limit_minor","active","notes","created_at"},
        {"id","supplier_code","name","phone","address","opening_balance_minor","currency_code","active","notes","created_at","default_item","default_unit"},
        {"id","account_name","bank_name","currency_code","iban","swift_bic","account_number","is_default","active","created_at"},
        {"id","party_type","party_id","direction","payment_date","amount_minor","method","currency_code","reference","created_at"},
        {"id","party_type","party_id","payment_date","amount_minor","method","currency_code","reference","created_at"},
        {"id","supplier_id","item_name","quantity_milli","invoice_total_minor","paid_cash_minor","paid_bank_minor","bank_reference","debt_minor","currency_code","invoice_date","created_at"},
        {"id","invoice_no","supplier_id","branch_id","invoice_date","due_date","currency_code","fx_rate_num","fx_rate_den","subtotal_minor","tax_minor","total_minor","paid_minor","status","notes","created_at"},
        {"id","invoice_id","item_name","unit","quantity_milli","unit_cost_minor","line_total_minor","inventory_item_id","created_at"},
        {"id","supplier_id","invoice_id","payment_date","amount_minor","currency_code","method","reference","branch_id","journal_ref","created_at"},
        {"id","base_code","quote_code","rate_num","rate_den","effective_at","source","created_at"},
        {"code","name_ar","name_en","minor_units","active"},
        {"id","branch_code","name","address","active","created_at"},
        {"id","period_code","start_date","end_date","status","closed_at"},
        {"id","account_code","name_ar","name_en","account_type","normal_side","parent_id","active"},
        {"id","entry_ref","description","transaction_date","period_id","source_type","source_id","status","reversal_of","created_at"},
        {"id","entry_id","account_id","branch_id","base_currency_code","base_debit_minor","base_credit_minor","transaction_currency_code","transaction_debit_minor","transaction_credit_minor","fx_rate_num","fx_rate_den"},
        {"key","operation","result_ref","created_at"},
        {"day","revision","entry_ref","cash_minor","bank_minor","receivable_minor","revenue_minor","updated_at"},
        {"id","actor","action","entity_type","entity_ref","details","created_at"},
        {"id","country_code","base_currency","timezone","language","fiscal_year_start","tax_profile","business_name"},
        {"code","name_ar","name_en","tax_profile","active"},
        {"id","country_code","tax_code","name","rate_num","rate_den","inclusive","exempt_category","effective_from","effective_to","active"},
        {"id","employee_code","full_name","phone","job_title","hire_date","base_salary_minor","currency_code","branch_id","active","notes","created_at"},
        {"id","period_code","start_date","end_date","status","currency_code","branch_id","journal_ref","created_at"},
        {"id","period_id","employee_id","basic_minor","additions_minor","deductions_minor","net_minor","paid_minor"},
        {"id","asset_code","name","acquisition_date","cost_minor","residual_minor","useful_life_months","depreciation_method","currency_code","branch_id","status","accumulated_depreciation_minor","created_at"},
        {"id","asset_id","period_code","amount_minor","accumulated_minor","journal_ref","posted_at"},
        {"day","module","revision","entry_ref","amount_minor","updated_at"},
        {"id","role_code","name_ar","name_en"},
        {"permission_code","description"},
        {"id","username","display_name","pin_salt","pin_hash","active","created_at","last_login"},
        {"user_id","role_id","branch_id"},
        {"role_id","permission_code"},
        {"id","event_uuid","entity_type","entity_id","operation","payload","created_at","attempt_count","last_error","synced_at"},
        {"id","source_type","source_id","source_line_id","stock_date","item_name","unit","quantity_milli","total_minor","transaction_currency_code","fx_rate_num","fx_rate_den","base_total_minor","base_unit_cost_minor","created_at"}
    };
    private PartyDirectoryBackup(){}

    static JSONObject export(SQLiteDatabase db)throws Exception{
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try{
            EnterpriseSchema.ensure(db);
            JSONObject root=new JSONObject();root.put("_type",TYPE);root.put("schema_version",7);
            JSONObject tables=new JSONObject();
            for(int i=0;i<TABLES.length;i++){
                JSONArray rows=new JSONArray();Cursor c=db.rawQuery("SELECT * FROM "+TABLES[i],null);
                try{while(c.moveToNext()){
                    JSONObject row=new JSONObject();
                    for(int j=0;j<c.getColumnCount();j++){
                        int type=c.getType(j);String name=c.getColumnName(j);
                        if(type==Cursor.FIELD_TYPE_NULL)row.put(name,JSONObject.NULL);
                        else if(type==Cursor.FIELD_TYPE_INTEGER)row.put(name,c.getLong(j));
                        else if(type==Cursor.FIELD_TYPE_FLOAT)row.put(name,c.getDouble(j));
                        else if(type==Cursor.FIELD_TYPE_BLOB){
                            if("users".equals(TABLES[i])&&("pin_salt".equals(name)||"pin_hash".equals(name)))
                                row.put(name,Base64.encodeToString(c.getBlob(j),Base64.NO_WRAP));
                            else throw new IllegalStateException("Unsupported BLOB in party backup: "+TABLES[i]+"."+name);
                        }
                        else row.put(name,c.getString(j));
                    }
                    rows.put(row);
                }}finally{c.close();}
                tables.put(TABLES[i],rows);
            }
            root.put("tables",tables);
            if(own)db.setTransactionSuccessful();
            return root;
        }finally{if(own)db.endTransaction();}
    }
    static void validate(JSONObject root)throws Exception{
        if(root==null||!TYPE.equals(root.optString("_type"))||(root.optInt("schema_version")<1||root.optInt("schema_version")>7))throw new IllegalArgumentException("Unsupported party directory backup");
        JSONObject tables=root.optJSONObject("tables");if(tables==null)throw new IllegalArgumentException("Party backup tables missing");
        for(int i=0;i<TABLES.length;i++){
            JSONArray rows=tables.optJSONArray(TABLES[i]);if(rows==null&&((root.optInt("schema_version")==1&&i>=10)||(root.optInt("schema_version")<3&&i>=19)||(root.optInt("schema_version")<4&&i>=27)||(root.optInt("schema_version")<5&&i>=28)||(root.optInt("schema_version")<6&&i>=34)))continue;if(rows==null)throw new IllegalArgumentException("Missing party or ledger table "+TABLES[i]);
            for(int n=0;n<rows.length();n++){
                JSONObject row=rows.getJSONObject(n);
                for(String col:COLUMNS[i])if(!row.has(col)&&!(i==34&&root.optInt("schema_version")<7&&
                    Arrays.asList("transaction_currency_code","fx_rate_num","fx_rate_den","base_total_minor","base_unit_cost_minor").contains(col)))
                    throw new IllegalArgumentException("Missing party field "+TABLES[i]+"."+col);
                for(java.util.Iterator<String> it=row.keys();it.hasNext();)if(!Arrays.asList(COLUMNS[i]).contains(it.next()))throw new IllegalArgumentException("Unknown party backup field");
                if(i==10){if(row.optString("code").length()!=3||row.getInt("minor_units")<0||row.getInt("minor_units")>4)throw new IllegalArgumentException("Invalid currency metadata");}
                else if(i==16){if(row.optString("key").trim().isEmpty()||row.optString("operation").trim().isEmpty())throw new IllegalArgumentException("Invalid idempotency key");}
                else if(i==17){if(row.optString("day").trim().isEmpty()||row.getLong("revision")<0||row.getLong("revenue_minor")<0)throw new IllegalArgumentException("Invalid bakery posting state");}
                else if(i==20){if(row.optString("code").trim().isEmpty()||row.optString("code").length()!=2)throw new IllegalArgumentException("Invalid country metadata");}
                else if(i==27){if(row.optString("day").trim().isEmpty()||!Arrays.asList("cuts","workers","expenses","spoilage").contains(row.optString("module"))||row.getLong("revision")<0||row.getLong("amount_minor")<0)throw new IllegalArgumentException("Invalid bakery operational posting state");}
                else if(i==28){if(row.getLong("id")<=0||row.optString("role_code").trim().isEmpty())throw new IllegalArgumentException("Invalid role");}
                else if(i==29){if(row.optString("permission_code").trim().isEmpty())throw new IllegalArgumentException("Invalid permission");}
                else if(i==30){
                    if(row.getLong("id")<=0||row.optString("username").trim().isEmpty())throw new IllegalArgumentException("Invalid user");
                    byte[] salt=Base64.decode(row.getString("pin_salt"),Base64.NO_WRAP);
                    byte[] hash=Base64.decode(row.getString("pin_hash"),Base64.NO_WRAP);
                    if(salt.length==0||hash.length==0)throw new IllegalArgumentException("Invalid user credential material");
                }
                else if(i==31){if(row.getLong("user_id")<=0||row.getLong("role_id")<=0||row.getLong("branch_id")<=0)throw new IllegalArgumentException("Invalid user role mapping");}
                else if(i==32){if(row.getLong("role_id")<=0||row.optString("permission_code").trim().isEmpty())throw new IllegalArgumentException("Invalid role permission mapping");}
                else if(i==33){if(row.getLong("id")<=0||row.optString("event_uuid").trim().isEmpty()||row.optString("entity_type").trim().isEmpty()||row.optString("entity_id").trim().isEmpty()||!Arrays.asList("UPSERT","DELETE").contains(row.optString("operation")))throw new IllegalArgumentException("Invalid sync outbox event");}
                else if(i==34){if(row.getLong("id")<=0||row.optString("source_type").trim().isEmpty()||row.optString("source_id").trim().isEmpty()||row.optString("source_line_id").trim().isEmpty()||row.optString("stock_date").trim().isEmpty()||row.optString("item_name").trim().isEmpty()||row.optString("unit").trim().isEmpty()||row.getLong("quantity_milli")<=0||row.getLong("total_minor")<0)throw new IllegalArgumentException("Invalid bakery inventory receipt");}
                else {long id=row.getLong("id");if(id<=0)throw new IllegalArgumentException("Invalid party or ledger record ID");}
                if("branches".equals(TABLES[i])&&row.optString("branch_code").trim().isEmpty())throw new IllegalArgumentException("Invalid branch");
                if("financial_periods".equals(TABLES[i])&&!Arrays.asList("OPEN","CLOSING","CLOSED").contains(row.optString("status")))throw new IllegalArgumentException("Invalid financial period status");
                if("gl_journal_entries".equals(TABLES[i])&&!Arrays.asList("DRAFT","POSTED","REVERSED").contains(row.optString("status")))throw new IllegalArgumentException("Invalid journal status");
                if("customers".equals(TABLES[i])||"suppliers".equals(TABLES[i])){
                    if(row.optString("name").trim().isEmpty()||row.optString("currency_code").length()!=3||row.getLong("opening_balance_minor")<0)throw new IllegalArgumentException("Invalid party master record");
                }
                if("company_bank_accounts".equals(TABLES[i])){
                    if(row.optString("account_name").trim().isEmpty()||row.optString("bank_name").trim().isEmpty()||row.optString("currency_code").length()!=3)throw new IllegalArgumentException("Invalid company bank account");
                }
                if("party_payments".equals(TABLES[i])||"party_opening_payments".equals(TABLES[i])){
                    if(row.getLong("party_id")<=0||row.getLong("amount_minor")<=0)throw new IllegalArgumentException("Invalid party payment");
                }
            }
        }
    }


    private static void clearSelfReferencingTable(SQLiteDatabase db,String table,String idColumn,String parentColumn){
        long remaining;
        do{
            int removed=db.delete(table,idColumn+" NOT IN (SELECT "+parentColumn+" FROM "+table+" WHERE "+parentColumn+" IS NOT NULL)",null);
            Cursor c=db.rawQuery("SELECT COUNT(*) FROM "+table,null);
            try{remaining=c.moveToFirst()?c.getLong(0):0;}finally{c.close();}
            if(remaining>0&&removed==0)throw new IllegalStateException("Cannot safely clear referenced rows from "+table);
        }while(remaining>0);
    }

    private static void restoreLookupRows(SQLiteDatabase db,JSONObject tables,String table)throws Exception{
        JSONArray rows=tables.optJSONArray(table);if(rows==null)return;
        String key=("currencies".equals(table)||"countries".equals(table))?"code":"id";
        for(int n=0;n<rows.length();n++){
            JSONObject row=rows.getJSONObject(n);ContentValues v=new ContentValues();
            java.util.Iterator<String> it=row.keys();while(it.hasNext()){String col=it.next();Object value=row.get(col);
                if(value==JSONObject.NULL)v.putNull(col);else if(value instanceof Number)v.put(col,((Number)value).longValue());else v.put(col,String.valueOf(value));}
            String value=row.getString(key);
            int updated=db.update(table,v,key+"=?",new String[]{value});
            if(updated==0)db.insertOrThrow(table,null,v);
        }
    }

    static void restore(SQLiteDatabase db,JSONObject root)throws Exception{
        validate(root);EnterpriseSchema.ensure(db);
        boolean own=!db.inTransaction();if(own)db.beginTransaction();
        try{
            JSONObject tables=root.getJSONObject("tables");
            for(int i=TABLES.length-1;i>=0;i--){
                if((root.optInt("schema_version")==1&&i>=10)||(root.optInt("schema_version")==2&&i>=19)||(root.optInt("schema_version")<5&&i>=28)||(root.optInt("schema_version")<6&&i>=34))continue;
                if("currencies".equals(TABLES[i])||"branches".equals(TABLES[i])||"countries".equals(TABLES[i])||"company_settings".equals(TABLES[i]))continue;
                if("chart_of_accounts".equals(TABLES[i]))clearSelfReferencingTable(db,"chart_of_accounts","id","parent_id");
                else if("gl_journal_entries".equals(TABLES[i]))clearSelfReferencingTable(db,"gl_journal_entries","id","reversal_of");
                else db.delete(TABLES[i],null,null);
            }
            for(String lookup:new String[]{"currencies","branches","countries","company_settings"})restoreLookupRows(db,tables,lookup);
            for(int i=0;i<TABLES.length;i++){
                if("currencies".equals(TABLES[i])||"branches".equals(TABLES[i])||"countries".equals(TABLES[i])||"company_settings".equals(TABLES[i]))continue;
                JSONArray rows=tables.optJSONArray(TABLES[i]);if(rows==null&&((root.optInt("schema_version")==1&&i>=12)||(root.optInt("schema_version")<3&&i>=19)||(root.optInt("schema_version")<4&&i>=27)||(root.optInt("schema_version")<5&&i>=28)||(root.optInt("schema_version")<6&&i>=34)))continue;if(rows==null)throw new IllegalArgumentException("Missing party or ledger table "+TABLES[i]);
                for(int n=0;n<rows.length();n++){
                    JSONObject row=rows.getJSONObject(n);ContentValues v=new ContentValues();
                    for(String col:COLUMNS[i]){
                        if(!row.has(col))continue; // Older backup versions use database defaults for newly added columns.
                        Object value=row.get(col);
                        if(value==JSONObject.NULL)v.putNull(col);
                        else if(value instanceof Number)v.put(col,((Number)value).longValue());
                        else if("users".equals(TABLES[i])&&("pin_salt".equals(col)||"pin_hash".equals(col)))
                            v.put(col,Base64.decode(String.valueOf(value),Base64.NO_WRAP));
                        else v.put(col,String.valueOf(value));
                    }
                    db.insertOrThrow(TABLES[i],null,v);
                }
            }
            if(own)db.setTransactionSuccessful();
        }finally{if(own)db.endTransaction();}
    }
}
