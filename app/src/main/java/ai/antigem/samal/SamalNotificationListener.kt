package ai.antigem.samal

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Buddy-merged Smart Notification Listener for SAMAL Cortex.
 */
class SamalNotificationListener : NotificationListenerService() {

    companion object {
        @Volatile private var instance: SamalNotificationListener? = null
        private val recent = ArrayList<String>()

        fun isConnected(): Boolean = instance != null

        @Synchronized
        fun recentLogs(): List<String> = ArrayList(recent)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == packageName) return
        val ex = sbn.notification?.extras ?: return
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val line = "[$stamp] $pkg | $title: $text"
        synchronized(SamalNotificationListener::class.java) {
            recent.add(0, line)
            if (recent.size > 30) recent.removeAt(recent.lastIndex)
        }
    }
}
