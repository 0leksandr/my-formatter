package myformatter

import com.intellij.openapi.application.EDT
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Aligns editors that were already open when the plugin got loaded, since `editorCreated` fired for them before the plugin existed. */
class AttachOpenEditorsActivity : ProjectActivity {
    override suspend fun execute(project: Project) = withContext(Dispatchers.EDT) {
        EditorFactory.getInstance().allEditors
            .filter { it.project == project }
            .forEach(EditorFormatter::attach)
    }
}
