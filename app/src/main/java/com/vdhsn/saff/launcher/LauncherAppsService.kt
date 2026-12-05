package com.vdhsn.saff.launcher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageInstaller
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntRect
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.math.roundToInt

class LauncherAppsService(private val context: Context) : AppsService {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val infos = ConcurrentHashMap<AppId, LauncherActivityInfo>()
    // Bounded, since the launcher lives as long as the phone is on: about 1/16 of the heap, a few hundred icons.
    private val icons = object : LruCache<AppId, ImageBitmap>((Runtime.getRuntime().maxMemory() / 16).toInt()) {
        override fun sizeOf(key: AppId, value: ImageBitmap) = value.width * value.height * 4
    }
    private val iconPx = (ICON_DP * context.resources.displayMetrics.density).roundToInt()
    @Volatile private var last: List<AppEntry>? = null
    /** Bumped on every package or profile change, so a scan that started before one is not kept as [last]. */
    @Volatile private var generation = 0

    // Always on, even while the launcher is hidden: the assistant's tools are called from outside and must not see a stale list.
    init {
        launcherApps.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = invalidate()
            override fun onPackageAdded(packageName: String, user: UserHandle) = invalidate()
            override fun onPackageChanged(packageName: String, user: UserHandle) = invalidate()
            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = invalidate()
            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = invalidate()
        })
        ContextCompat.registerReceiver(
            context,
            object : BroadcastReceiver() { override fun onReceive(context: Context, intent: Intent) = invalidate() },
            IntentFilter().apply {
                addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun invalidate() { generation++; last = null }

    override suspend fun list(): List<AppEntry> = withContext(Dispatchers.IO) {
        val started = generation
        val fresh = HashMap<AppId, LauncherActivityInfo>()
        for (user in users.userProfiles) {
            ensureActive()
            try {
                if (users.isQuietModeEnabled(user)) continue
                val serial = users.getSerialNumberForUser(user)
                for (info in launcherApps.getActivityList(null, user)) fresh[AppId(info.componentName, serial)] = info
            } catch (_: RuntimeException) {
                // Profile removed or locked while listing: skip it.
            }
        }
        infos.keys.retainAll(fresh.keys)
        infos.putAll(fresh)
        // Loading labels is the slow part; a newer change cancels the scan between apps rather than after all of them.
        fresh.map { (id, info) -> ensureActive(); AppEntry(id, info.label.toString(), info.applicationInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) }.also { if (generation == started) last = it }
    }

    override suspend fun cached(): List<AppEntry> = last ?: list()

    override fun launch(id: AppId, bounds: IntRect?): Boolean = try {
        val user = users.getUserForSerialNumber(id.userSerial)
        val rect = bounds?.let { Rect(it.left, it.top, it.right, it.bottom) }
        user?.let { launcherApps.startMainActivity(id.component, it, rect, null) } != null
    } catch (_: RuntimeException) {
        // App uninstalled or profile gone.
        false
    }

    override fun openAppInfo(id: AppId) {
        try {
            users.getUserForSerialNumber(id.userSerial)?.let { launcherApps.startAppDetailsActivity(id.component, it, null, null) }
        } catch (_: RuntimeException) {
            // App uninstalled or profile gone.
        }
    }

    override suspend fun uninstall(id: AppId): UninstallResult {
        val user = try { users.getUserForSerialNumber(id.userSerial) } catch (_: RuntimeException) { null } ?: return UninstallResult.Failed
        // PackageInstaller only reaches our own profile; other profiles keep the fire-and-forget system dialog.
        if (user != Process.myUserHandle()) return try {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.fromParts("package", id.component.packageName, null))
                    .putExtra("android.intent.extra.USER", user)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            UninstallResult.Done
        } catch (_: RuntimeException) {
            UninstallResult.Failed
        }
        return suspendCancellableCoroutine { cont ->
            val action = "${context.packageName}.UNINSTALL_RESULT.${id.component.packageName}"
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    val result = when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                        PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                            @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                            try { context.startActivity(confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: RuntimeException) { UninstallResult.Failed }
                        }
                        PackageInstaller.STATUS_SUCCESS -> UninstallResult.Done
                        PackageInstaller.STATUS_FAILURE_ABORTED -> UninstallResult.Cancelled
                        else -> UninstallResult.Failed
                    }
                    context.unregisterReceiver(this)
                    if (cont.isActive) cont.resume(result)
                }
            }
            ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
            cont.invokeOnCancellation { try { context.unregisterReceiver(receiver) } catch (_: IllegalArgumentException) { /* Already unregistered. */ } }
            try {
                // Mutable so the installer can add its status extras.
                val sender = PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT).intentSender
                context.packageManager.packageInstaller.uninstall(id.component.packageName, sender)
            } catch (_: RuntimeException) {
                try { context.unregisterReceiver(receiver) } catch (_: IllegalArgumentException) { /* Already unregistered. */ }
                if (cont.isActive) cont.resume(UninstallResult.Failed)
            }
        }
    }

    override fun cachedIcon(id: AppId): ImageBitmap? = icons[id]

    override suspend fun icon(id: AppId): ImageBitmap? = icons[id] ?: withContext(Dispatchers.IO) {
        try {
            val drawable = infos[id]?.getBadgedIcon(0) ?: return@withContext null
            val bitmap = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, iconPx, iconPx)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap().also { icons.put(id, it) }
        } catch (_: RuntimeException) {
            null
        }
    }

    override fun removedPackages(): Flow<RemovedPackage> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                trySend(RemovedPackage(packageName, users.getSerialNumberForUser(user)))
            }
            override fun onPackageAdded(packageName: String, user: UserHandle) = Unit
            override fun onPackageChanged(packageName: String, user: UserHandle) = Unit
            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = Unit
            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = Unit
        }
        launcherApps.registerCallback(callback)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }

    override fun changes(): Flow<Unit> = callbackFlow {
        fun changed(pkgs: Array<String>) {
            icons.snapshot().keys.filter { it.component.packageName in pkgs }.forEach(icons::remove)
            trySend(Unit)
        }
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(arrayOf(packageName))
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(arrayOf(packageName))
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(arrayOf(packageName))
            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = changed(packageNames)
            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = changed(packageNames)
        }
        // Profile pause/resume does not touch packages.
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { trySend(Unit) }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        }
        launcherApps.registerCallback(callback)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(receiver)
        }
    }
}
