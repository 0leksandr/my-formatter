package myformatter

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Once per IDE session, tells which languages the plugin works on in this IDE, or warns when there is none, since the
 * formatter would then silently do nothing.
 */
class SupportedLanguagesActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        if (!notified.compareAndSet(false, true)) return
        val (text, type) = message(LanguageSupport.EP_NAME.extensionList)
        NotificationGroupManager.getInstance()
            .getNotificationGroup("My Formatter")
            .createNotification(text, type)
            .notify(project)
    }

    companion object {
        private val notified = AtomicBoolean(false)

        /** The bubble's text and type for the registered [supports]. */
        fun message(supports: List<LanguageSupport>): Pair<String, NotificationType> =
            if (supports.isEmpty()) {
                "My Formatter does nothing in this IDE. It supports Go (GoLand, or the Go plugin), PHP (PhpStorm, or " +
                    "the PHP plugin) and Shell (the bundled Shell Script plugin). None is available here." to
                    NotificationType.WARNING
            } else {
                // Sorted, since the extension order depends on the order the language plugins load in.
                "The My Formatter plugin in this IDE will work on: ${supports.map { it.displayName }.sorted().joinToString()}" to
                    NotificationType.INFORMATION
            }
    }
}
