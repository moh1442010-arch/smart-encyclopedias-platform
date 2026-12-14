package com.mohammedmustafa.almizan.bakery;

/** In-process identity established only after the device owner PIN is verified. */
final class EnterpriseSession {
    private static volatile String username;
    private static volatile String branchCode;

    private EnterpriseSession() {}

    static void start(String user,String branch) {
        if(user==null||user.trim().isEmpty()||branch==null||branch.trim().isEmpty())
            throw new IllegalArgumentException("بيانات جلسة المستخدم غير مكتملة");
        username=user.trim();
        branchCode=branch.trim();
    }

    static String requireUsername() {
        String current=username;
        if(current==null||current.trim().isEmpty())
            throw new SecurityException("يجب تسجيل الدخول قبل تنفيذ العملية");
        return current;
    }

    static String requireBranchCode() {
        String current=branchCode;
        if(current==null||current.trim().isEmpty())
            throw new SecurityException("لا يوجد فرع نشط للجلسة");
        return current;
    }

    static void end() {
        username=null;
        branchCode=null;
    }
}
