package dev.typephp.phpstorm

import com.intellij.ide.IconProvider
import com.intellij.openapi.util.IconLoader
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import javax.swing.Icon

internal class TypePhpIconProvider : IconProvider() {
    override fun getIcon(element: PsiElement, flags: Int): Icon? {
        val file = element as? PsiFile ?: return null
        if (!file.name.endsWith(".tphp", ignoreCase = true)) {
            return null
        }
        return TPHP_ICON
    }

    companion object {
        internal val TPHP_ICON: Icon = IconLoader.getIcon("/icons/tphp.svg", TypePhpIconProvider::class.java)
    }
}
