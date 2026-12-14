package com.mohammedmustafa.almizan.bakery;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import net.zetetic.database.sqlcipher.SQLiteDatabase;
import android.database.Cursor;

/** Owner/manager-only employee account administration for the bakery ledger. */
public final class EmployeeAccountsActivity extends LocalizedActivity {
    private SQLiteDatabase db;
    private LinearLayout body,usersList;
    private EditText username,displayName,pin;
    private Spinner role;
    private final String[] roleCodes={"MANAGER","ACCOUNTANT","STOREKEEPER","CASHIER","AUDITOR"};
    private final String[] roleNames={"مدير","محاسب","أمين مخزن","كاشير","مراجع"};

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            String actor=EnterpriseSession.requireUsername();
            db=SecureDatabase.open(this,"almizan_bakery_250.db");
            EnterpriseSchema.ensure(db);
            PermissionService.requirePermission(db,actor,"MAIN","USERS_MANAGE");
            render();
        } catch(Exception e) {
            Toast.makeText(this,UiText.translate(this,"لا تملك صلاحية إدارة الموظفين أو تعذر فتح الدفاتر: ")+e.getMessage(),Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void render() {
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(16,12,16,16);
        TextView title=new TextView(this);title.setText("إدارة حسابات الموظفين");title.setTextSize(22);title.setPadding(4,8,4,12);root.addView(title);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        usersList=new LinearLayout(this);usersList.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll=new ScrollView(this);LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.addView(body);content.addView(usersList);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button home=new Button(this);home.setText("العودة إلى الرئيسية");home.setOnClickListener(v->finish());root.addView(home);
        setContentView(root);
        addLanguageButton(root);
        form();
        listUsers();
    }

    private void form() {
        body.addView(label("إنشاء موظف أو تحديث حسابه"));
        username=field("اسم الدخول بالإنجليزية");body.addView(username);
        displayName=field("اسم الموظف الكامل");body.addView(displayName);
        pin=field("رقم سري جديد (اتركه فارغًا للإبقاء على الحالي)");pin.setInputType( android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);body.addView(pin);
        role=new Spinner(this);role.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{UiText.translate(this,roleNames[0]),UiText.translate(this,roleNames[1]),UiText.translate(this,roleNames[2]),UiText.translate(this,roleNames[3]),UiText.translate(this,roleNames[4])}));body.addView(role);
        Button save=new Button(this);save.setText("حفظ الموظف والدور");save.setOnClickListener(v->save());body.addView(save);
        TextView rules=label("سياسة الحسابات: رقم سري من 6 إلى 32 رقمًا، لكل موظف اسم دخول مستقل، ولا يمكن تعطيل حساب المالك. الصلاحيات تطبق من طبقة البيانات.");body.addView(rules);
    }

    private void save() {
        try {
            EnterpriseUserService.saveEmployee(db,EnterpriseSession.requireUsername(),username.getText().toString(),
                displayName.getText().toString(),pin.getText().toString(),roleCodes[role.getSelectedItemPosition()]);
            pin.setText("");Toast.makeText(this,UiText.translate(this,"تم حفظ حساب الموظف وتعيين دوره."),Toast.LENGTH_LONG).show();listUsers();
        } catch(Exception e) {Toast.makeText(this,UiText.translate(this,e.getMessage()),Toast.LENGTH_LONG).show();}
    }

    private void listUsers() {
        usersList.removeAllViews();
        usersList.addView(label("الحسابات المسجلة"));
        Cursor c=db.rawQuery("SELECT u.username,u.display_name,u.active,COALESCE(r.name_ar,'بلا دور') FROM users u LEFT JOIN user_roles ur ON ur.user_id=u.id LEFT JOIN roles r ON r.id=ur.role_id ORDER BY CASE u.username WHEN 'owner' THEN 0 ELSE 1 END,u.display_name",null);
        try {
            while(c.moveToNext()) {
                String user=c.getString(0),name=c.getString(1);boolean active=c.getInt(2)==1;String roleName=c.getString(3);
                LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);row.setPadding(8,8,8,8);
                row.addView(label(name+" ("+user+") — "+roleName+" — "+(active?"نشط":"معطل")));
                if(!"owner".equals(user)) {
                    Button toggle=new Button(this);toggle.setText(active?"تعطيل الحساب":"إعادة تفعيل الحساب");
                    toggle.setOnClickListener(v->new LocalizedAlertDialogBuilder(this).setMessage((active?"تعطيل":"تفعيل")+" حساب "+user+"؟")
                        .setNegativeButton("إلغاء",null).setPositiveButton("تأكيد",(d,w)->{
                            try{EnterpriseUserService.setActive(db,EnterpriseSession.requireUsername(),user,!active);listUsers();}
                            catch(Exception e){Toast.makeText(this,UiText.translate(this,e.getMessage()),Toast.LENGTH_LONG).show();}
                        }).show());
                    row.addView(toggle);
                }
                usersList.addView(row);
            }
        } finally {c.close();}
    }

    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(UiText.translate(this,hint));return e;}
    private TextView label(String value){TextView t=new TextView(this);t.setText(UiText.translate(this,value));t.setTextSize(15);t.setPadding(4,8,4,8);return t;}
    @Override protected void onDestroy(){if(db!=null){db.close();db=null;}super.onDestroy();}
}
