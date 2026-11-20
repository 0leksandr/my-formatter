package myformatter

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import java.util.concurrent.atomic.AtomicBoolean

/** Warns once per IDE session when no supported language plugin (Go, PHP) is present, since the formatter would silently do nothing. */
class MissingLanguageActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        if (LanguageSupport.EP_NAME.extensionList.isNotEmpty() || !warned.compareAndSet(false, true)) return
        NotificationGroupManager.getInstance()
            .getNotificationGroup("My Formatter")
            .createNotification(
                "My Formatter does nothing in this IDE",
                "It supports Go (GoLand, or the Go plugin) and PHP (PhpStorm, or the PHP plugin). Neither is available here.",
                NotificationType.WARNING,
            )
            .notify(project)
    }

    private companion object {
        val warned = AtomicBoolean(false)
    }
}
