package com.mohammedmustafa.almizan.bakery;

import android.app.Activity;
import android.database.Cursor;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import net.zetetic.database.sqlcipher.SQLiteDatabase;

/** Factory-local employee provisioning. Credentials and roles are written only to the factory database. */
final class FactoryEmployeeAccounts {
    private static final String[] ROLE_CODES={"MANAGER","ACCOUNTANT","STOREKEEPER","CASHIER","AUDITOR"};
    private static final String[] ROLE_LABELS={"مدير","محاسب","أمين مخزن","كاشير","مراجع"};
    private FactoryEmployeeAccounts() {}

    static void authenticate(Activity activity,SQLiteDatabase factoryDb,String username,Runnable onSuccess) {
        EditText pin=new EditText(activity);pin.setSingleLine(true);
        pin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("الرقم السري الخاص بحساب المصنع");
        android.app.AlertDialog dialog=new LocalizedAlertDialogBuilder(activity).setTitle("التحقق من حساب المصنع")
            .setMessage("أدخل الرقم السري المحفوظ في حسابات المصنع. لا تُستخدم كلمة مرور المخبز للتحقق هنا.")
            .setView(pin).setCancelable(false).setNegativeButton("إلغاء",(d,w)->activity.finish())
            .setPositiveButton("دخول",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(EnterpriseUserService.authenticate(factoryDb,username,pin.getText().toString())) {
                dialog.dismiss();onSuccess.run();
            } else {
                pin.setError("رقم المصنع السري غير صحيح أو الحساب معطل");
                pin.setText("");
            }
        }));
        dialog.show();
    }

    static void show(Activity activity,SQLiteDatabase factoryDb,String actor) {
        try { PermissionService.requirePermission(factoryDb,actor,"MAIN","USERS_MANAGE"); }
        catch(Exception ex) {
            android.widget.Toast.makeText(activity,"لا تملك صلاحية إدارة مستخدمي المصنع.",android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        LinearLayout form=new LinearLayout(activity);form.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(12*activity.getResources().getDisplayMetrics().density);
        form.setPadding(pad,pad,pad,pad);
        EditText username=field(activity,"اسم المستخدم (إنجليزي)",form);
        EditText display=field(activity,"اسم الموظف",form);
        EditText pin=field(activity,"رقم سري من 6 إلى 32 رقماً",form);
        pin.setInputType( android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD );
        TextView roleLabel=new TextView(activity);roleLabel.setText("صلاحية الموظف داخل المصنع");form.addView(roleLabel);
        Spinner role=new Spinner(activity);
        role.setAdapter(new ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,ROLE_LABELS));
        form.addView(role,new LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT));
        Cursor c=factoryDb.rawQuery("SELECT username,display_name,active FROM users WHERE username<>'owner' ORDER BY username",null);
        StringBuilder list=new StringBuilder();
        try {while(c.moveToNext())list.append(c.getString(0)).append(" — ").append(c.getString(1))
            .append(c.getInt(2)==1?" (نشط)":" (معطل)").append("\\n");}
        finally {c.close();}
        new LocalizedAlertDialogBuilder(activity).setTitle("مستخدمو المصنع")
            .setMessage(list.length()==0?"لا توجد حسابات موظفين مسجلة في قاعدة المصنع.":list.toString())
            .setView(form).setNegativeButton("إغلاق",null)
            .setPositiveButton("إنشاء حساب المصنع", (dialog,which)->{
                try {
                    EnterpriseUserService.saveEmployee(factoryDb,actor,username.getText().toString().trim(),
                        display.getText().toString().trim(),pin.getText().toString(),ROLE_CODES[role.getSelectedItemPosition()]);
                    android.widget.Toast.makeText(activity,"تم إنشاء حساب مستقل في قاعدة المصنع.",android.widget.Toast.LENGTH_LONG).show();
                } catch(Exception ex) {
                    android.widget.Toast.makeText(activity,"تعذر إنشاء حساب المصنع: "+ex.getMessage(),android.widget.Toast.LENGTH_LONG).show();
                }
            }).show();
    }

    private static EditText field(Activity activity,String hint,LinearLayout parent) {
        EditText input=new EditText(activity);input.setSingleLine(true);input.setHint(hint);
        parent.addView(input,new LinearLayout.LayoutParams(-1,ViewGroup.LayoutParams.WRAP_CONTENT));return input;
    }
}
