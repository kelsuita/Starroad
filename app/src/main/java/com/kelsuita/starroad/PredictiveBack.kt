package com.kelsuita.starroad

import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass

internal object PredictiveBack {
    private const val TAG = "PredictiveBack"
    private const val SETTER = "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"

    @Volatile
    var isAvailable = false
        private set

    fun apply(appInfo: ApplicationInfo, enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 34) {
            isAvailable = false
            return false
        }
        val result = runCatching {
            HiddenApiBypass.addHiddenApiExemptions(SETTER)
            ApplicationInfo::class.java
                .getDeclaredMethod("setEnableOnBackInvokedCallback", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(appInfo, enabled)
        }
        result.onFailure { Log.w(TAG, "Unable to set predictive back=$enabled", it) }
        isAvailable = result.isSuccess
        return isAvailable
    }
}
