package com.pratyush.roadbrowse.car

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.view.Display
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CarProbeLaunchRecord(
    val launchedOnCarDisplay: Boolean = false,
    val lastDisplayId: Int? = null,
    val lastDisplayName: String? = null,
    val lastEvent: String = "Not launched by Android Auto host",
    val timestampMs: Long = 0L
)

data class AndroidAutoPackageDetails(
    val installed: Boolean,
    val enabled: Boolean,
    val versionName: String,
    val versionCode: Long,
    val installerPackage: String
)

/**
 * Handles legitimate PackageManager discovery queries and records
 * isolated CarLauncherProbeActivity launch events if triggered by a car host.
 */
class CarLaunchManager(private val context: Context) {

    companion object {
        const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
        const val CATEGORY_CAR_LAUNCHER = "android.intent.category.CAR_LAUNCHER"
        const val CATEGORY_APP_BROWSER = Intent.CATEGORY_APP_BROWSER
    }

    private val _probeLaunchRecord = MutableStateFlow(CarProbeLaunchRecord())
    val probeLaunchRecord: StateFlow<CarProbeLaunchRecord> = _probeLaunchRecord.asStateFlow()

    fun getAndroidAutoPackageDetails(): AndroidAutoPackageDetails {
        val pm = context.packageManager
        return try {
            val info: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    ANDROID_AUTO_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(ANDROID_AUTO_PACKAGE, 0)
            }
            val appInfo = info.applicationInfo
            val enabled = appInfo?.enabled ?: false
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            val installer = getInstallerPackageName(ANDROID_AUTO_PACKAGE)
            AndroidAutoPackageDetails(
                installed = true,
                enabled = enabled,
                versionName = info.versionName ?: "unknown",
                versionCode = versionCode,
                installerPackage = installer
            )
        } catch (_: PackageManager.NameNotFoundException) {
            AndroidAutoPackageDetails(
                installed = false,
                enabled = false,
                versionName = "Not installed",
                versionCode = 0L,
                installerPackage = "N/A"
            )
        }
    }

    fun getInstallerPackageName(packageName: String): String {
        val pm = context.packageManager
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName ?: "Unknown / Sideloaded"
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName) ?: "Unknown / Sideloaded"
            }
        } catch (_: Throwable) {
            "Unavailable"
        }
    }

    fun queryCategoryActivities(category: String): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(category)
        }
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
    }

    fun isOwnCarProbeComponentResolved(): Boolean {
        val probeComponent = ComponentName(context, CarLauncherProbeActivity::class.java)
        return queryCategoryActivities(CATEGORY_CAR_LAUNCHER).any { resolveInfo ->
            resolveInfo.activityInfo.packageName == probeComponent.packageName &&
                resolveInfo.activityInfo.name == probeComponent.className
        }
    }

    fun recordProbeActivityLifecycle(event: String, displayId: Int, displayName: String?) {
        val isNonDefaultDisplay = displayId != Display.DEFAULT_DISPLAY
        _probeLaunchRecord.value = CarProbeLaunchRecord(
            launchedOnCarDisplay = _probeLaunchRecord.value.launchedOnCarDisplay || isNonDefaultDisplay,
            lastDisplayId = displayId,
            lastDisplayName = displayName,
            lastEvent = event,
            timestampMs = System.currentTimeMillis()
        )
        DiagnosticLogger.log(
            level = if (isNonDefaultDisplay) LogLevel.INFO else LogLevel.DEBUG,
            testName = "CarLauncherProbeActivity",
            message = "Lifecycle $event on displayId=$displayId (${displayName ?: "unknown"}), nonDefault=$isNonDefaultDisplay"
        )
    }
}
