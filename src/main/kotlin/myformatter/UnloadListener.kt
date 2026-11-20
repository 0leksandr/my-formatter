package myformatter

import com.intellij.ide.plugins.DynamicPluginListener
import com.intellij.ide.plugins.IdeaPluginDescriptor
import com.intellij.openapi.editor.EditorFactory

/** Removes every formatter and inlay before the plugin is unloaded, so its classes can be released without an IDE restart. */
class UnloadListener : DynamicPluginListener {
    override fun beforePluginUnload(pluginDescriptor: IdeaPluginDescriptor, isUpdate: Boolean) {
        if (pluginDescriptor.pluginId.idString != "com.nezhraba.myformatter") return
        EditorFactory.getInstance().allEditors.forEach(EditorFormatter::detach)
    }
}
