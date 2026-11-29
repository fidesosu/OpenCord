package tools.senko.simpleast

import androidx.compose.ui.text.AnnotatedString

public open class Node<RC>(
    private var children: MutableCollection<Node<RC>>? = null,
) {
    public val nodeChildren: Collection<Node<RC>>?
        get() = children

    public val hasChildren: Boolean
        get() = children?.isNotEmpty() == true

    public fun addChild(node: Node<RC>) {
        if (children == null) {
            children = ArrayList()
        }

        children!!.add(node)
    }

    public open fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = Unit

    public open class Parent<RC>(
        vararg children: Node<RC>?,
    ) : Node<RC>(children.mapNotNull { it }.toMutableList()) {
        override fun render(builder: AnnotatedString.Builder, renderContext: RC) {
            nodeChildren?.forEach {
                it.render(builder, renderContext)
            }
        }
    }
}
