package dev.rollink.curhato.data

data class FileNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val children: MutableList<FileNode> = mutableListOf(),
)

fun buildFileTree(paths: List<String>): List<FileNode> {
    val roots = mutableListOf<FileNode>()

    for (raw in paths.distinct()) {
        val parts = raw.split('/').filter { it.isNotEmpty() && it != "." && it != ".." }
        if (parts.isEmpty()) continue

        var parent = roots
        var prefix = ""
        parts.forEachIndexed { index, part ->
            prefix = if (prefix.isEmpty()) part else "$prefix/$part"
            val isLeaf = index == parts.lastIndex
            if (isLeaf) {
                if (parent.none { it.path == prefix && !it.isDirectory }) {
                    parent += FileNode(part, prefix, isDirectory = false)
                }
            } else {
                val existing = parent.firstOrNull { it.path == prefix && it.isDirectory }
                val dir = existing ?: FileNode(part, prefix, isDirectory = true).also { parent += it }
                parent = dir.children
            }
        }
    }

    fun sortNodes(nodes: MutableList<FileNode>) {
        nodes.sortWith(compareByDescending<FileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
        nodes.forEach { sortNodes(it.children) }
    }
    sortNodes(roots)
    return roots
}

/** Flatten a tree honoring the expanded set; directories are collapsed unless expanded. */
fun flattenTree(nodes: List<FileNode>, expanded: Set<String>, depth: Int = 0): List<Pair<FileNode, Int>> {
    val out = mutableListOf<Pair<FileNode, Int>>()
    for (node in nodes) {
        out += node to depth
        if (node.isDirectory && node.path in expanded) {
            out += flattenTree(node.children, expanded, depth + 1)
        }
    }
    return out
}
