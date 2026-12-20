package com.flash.prayer;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.security.MessageDigest;

/**
 * حارس النسخة: يتأكّد أن التطبيق يعمل من حزمة موقّعة بمفتاح المالك فقط.
 *
 * البصمة المتوقّعة (SHA-256 لشهادة التوقيع) مخزّنة **مشفّرة** (XOR بمفتاح داخلي)
 * ولا تظهر نصًّا صريحًا في الـAPK، فلا تكفي إزالة سطر مقارنة واحد لتعطيل الحماية:
 * أي تعديل على الشيفرة أو الموارد ثم إعادة توقيع بمفتاح آخر يجعل البصمة مختلفة
 * فيُرفض التشغيل. (لا توجد حماية مطلقة في البرمجيات، لكن هذا يمنع النسخ المعدّلة
 * من العمل ويحمي حقوق المالك.)
 */
public final class Guard {

    private static final byte[] K = {
            (byte) 0x5B, (byte) 0xE7, (byte) 0x13, (byte) 0x9C,
            (byte) 0x2A, (byte) 0x74, (byte) 0xC1, (byte) 0x08,
            (byte) 0x6D, (byte) 0xF2, (byte) 0x35, (byte) 0x8B,
            (byte) 0x40, (byte) 0x9E, (byte) 0x27, (byte) 0xD5
    };

    private static final byte[] E = {
            (byte) 0xF7, (byte) 0x23, (byte) 0x30, (byte) 0x56,
            (byte) 0xBE, (byte) 0x81, (byte) 0x37, (byte) 0x44,
            (byte) 0x60, (byte) 0x36, (byte) 0xA4, (byte) 0xFF,
            (byte) 0xF2, (byte) 0x5A, (byte) 0x28, (byte) 0xF9,
            (byte) 0x0B, (byte) 0xB5, (byte) 0x12, (byte) 0xB3,
            (byte) 0xB8, (byte) 0x29, (byte) 0x8C, (byte) 0xEF,
            (byte) 0xED, (byte) 0x85, (byte) 0xBC, (byte) 0x38,
            (byte) 0x75, (byte) 0xB9, (byte) 0x8F, (byte) 0xAE
    };

    private static Boolean cached;

    private Guard() {
    }

    /** هل النسخة موقّعة بمفتاح المالك؟ (يُحسب مرة واحدة في الجلسة). */
    public static boolean licensed(Context c) {
        if (cached != null) return cached;
        boolean good = true;              // لا نُعطّل التطبيق إن تعذّر القراءة
        try {
            byte[] sha = signerDigest(c);
            if (sha != null) good = matches(sha);
        } catch (Throwable ignored) {
        }
        cached = good;
        return good;
    }

    private static boolean matches(byte[] sha) {
        if (sha == null || sha.length != E.length) return false;
        int diff = 0;
        for (int i = 0; i < E.length; i++) {
            diff |= (sha[i] ^ K[i % K.length]) ^ E[i];
        }
        return diff == 0;
    }

    private static byte[] signerDigest(Context c) throws Exception {
        PackageManager pm = c.getPackageManager();
        String pkg = c.getPackageName();
        Signature[] sigs;
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
            if (pi == null || pi.signingInfo == null) return null;
            sigs = pi.signingInfo.hasMultipleSigners()
                    ? pi.signingInfo.getApkContentsSigners()
                    : pi.signingInfo.getSigningCertificateHistory();
        } else {
            PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES);
            sigs = pi == null ? null : pi.signatures;
        }
        if (sigs == null || sigs.length == 0) return null;
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return md.digest(sigs[0].toByteArray());
    }
}
