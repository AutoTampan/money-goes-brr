package app.moneygoesbrr.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInstaller.SessionParams
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import app.moneygoesbrr.MoneyApp
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android itself refuses a file that is signed with another key or is an older version. */
class AndroidInstaller(private val context: Context) : UpdateInstaller {
    private val packages = context.packageManager

    override fun allowed() = packages.canRequestPackageInstalls()

    override fun askPermission() {
        val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
        try {
            context.startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override suspend fun install(file: File) = withContext(Dispatchers.IO) {
        try {
            commit(file)
        } catch (e: SecurityException) {
            throw IOException(e)
        } catch (e: IllegalStateException) {
            throw IOException(e)
        }
    }

    private fun commit(file: File) {
        val installer = packages.packageInstaller
        // Left over from updates that were cancelled.
        installer.mySessions.forEach { installer.abandonSession(it.sessionId) }
        val params = SessionParams(SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            // Newer phones then update without another question. Android still asks when it wants to.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // Android adds the result to this, so it has to be changeable.
            val changeable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or changeable,
            )
            session.commit(result.intentSender)
        }
    }
}

/** Gets what Android says about the install, and opens its question when it has one. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as MoneyApp).graph.updater
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (question == null) {
                    updater.onInstall(InstallResult.FAILED)
                } else {
                    updater.onInstall(InstallResult.NEEDS_CONFIRMATION)
                    context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater.onInstall(InstallResult.CANCELLED)
            else -> updater.onInstall(InstallResult.FAILED)
        }
    }
}
