package dev.rollink.curhato.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

@Immutable
data class SyntaxColors(
    val teal: Color,
    val violet: Color,
    val faint: Color,
    val amber: Color,
    val rose: Color,
    val text: Color,
    val dim: Color,
)

val DarkSyntax = SyntaxColors(
    teal = Color(0xFF5EEAD4),
    violet = Color(0xFFA78BFA),
    faint = Color(0xFF9AA8C0),
    amber = Color(0xFFFBBF24),
    rose = Color(0xFFFB7185),
    text = Color(0xFFF0F4FC),
    dim = Color(0xFFC3CCDC),
)

val LightSyntax = SyntaxColors(
    teal = Color(0xFF0F766E),
    violet = Color(0xFF6D28D9),
    faint = Color(0xFF5B6475),
    amber = Color(0xFFB45309),
    rose = Color(0xFFBE123C),
    text = Color(0xFF111827),
    dim = Color(0xFF374151),
)

private val KOTLIN = setOf(
    "package", "import", "class", "object", "interface", "fun", "val", "var", "if", "else", "when",
    "for", "while", "do", "return", "break", "continue", "try", "catch", "finally", "throw", "in",
    "is", "as", "null", "true", "false", "this", "super", "override", "private", "public", "internal",
    "protected", "data", "sealed", "enum", "companion", "suspend", "inline", "lateinit", "by", "where",
    "typealias", "init", "constructor", "get", "set", "out", "vararg",
)
private val JAVA = setOf(
    "package", "import", "class", "interface", "enum", "record", "fun", "void", "int", "long", "double",
    "float", "boolean", "char", "byte", "short", "if", "else", "for", "while", "do", "return", "break",
    "continue", "try", "catch", "finally", "throw", "throws", "new", "null", "true", "false", "this",
    "super", "public", "private", "protected", "static", "final", "abstract", "synchronized", "volatile",
    "transient", "native", "extends", "implements", "instanceof", "var", "yield", "switch", "case", "default",
)
private val JS = setOf(
    "const", "let", "var", "function", "return", "if", "else", "for", "while", "do", "switch", "case",
    "default", "break", "continue", "try", "catch", "finally", "throw", "new", "class", "extends",
    "super", "this", "null", "undefined", "true", "false", "typeof", "instanceof", "in", "of", "async",
    "await", "import", "export", "from", "as", "interface", "type", "enum", "implements", "public",
    "private", "protected", "readonly", "static", "void", "never", "unknown", "any",
)
private val PYTHON = setOf(
    "def", "class", "return", "if", "elif", "else", "for", "while", "break", "continue", "try", "except",
    "finally", "raise", "with", "as", "import", "from", "pass", "lambda", "yield", "global", "nonlocal",
    "assert", "del", "in", "is", "not", "and", "or", "None", "True", "False", "async", "await", "match",
    "case",
)
private val YAML = setOf("true", "false", "null", "yes", "no", "on", "off")
private val JSON = setOf("true", "false", "null")

private fun keywords(lang: String): Set<String> = when (lang.lowercase()) {
    "kt", "kts", "kotlin" -> KOTLIN
    "java" -> JAVA
    "js", "jsx", "ts", "tsx", "javascript", "typescript" -> JS
    "py", "python" -> PYTHON
    "yaml", "yml" -> YAML
    "json" -> JSON
    else -> emptySet()
}

fun languageFor(path: String?): String {
    val ext = path?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return when (ext) {
        "kt", "kts" -> "kotlin"
        "java" -> "java"
        "js", "jsx", "mjs", "cjs" -> "javascript"
        "ts", "tsx" -> "typescript"
        "py" -> "python"
        "json" -> "json"
        "yaml", "yml" -> "yaml"
        "md", "markdown" -> "markdown"
        "sh", "bash", "zsh" -> "shell"
        "xml", "html", "htm" -> "xml"
        "css", "scss" -> "css"
        "gradle" -> "groovy"
        else -> "text"
    }
}

private fun commentStart(line: String, i: Int, lang: String): Boolean {
    if (line.startsWith("//", i)) return true
    if (line[i] == '#' && lang.lowercase() in setOf("python", "yaml", "shell", "bash", "sh", "ruby")) return true
    return false
}

fun highlightLine(line: String, lang: String, colors: SyntaxColors = DarkSyntax): AnnotatedString = buildAnnotatedString {
    val words = keywords(lang)
    var i = 0
    while (i < line.length) {
        when {
            commentStart(line, i, lang) -> {
                withStyle(SpanStyle(color = colors.faint)) { append(line.substring(i)) }
                return@buildAnnotatedString
            }
            line.startsWith("/*", i) -> {
                val end = line.indexOf("*/", i + 2)
                val stop = if (end >= 0) end + 2 else line.length
                withStyle(SpanStyle(color = colors.faint)) { append(line.substring(i, stop)) }
                i = stop
            }
            line[i] == '"' || line[i] == '\'' || (line[i] == '`' && lang.lowercase() in setOf("javascript", "typescript")) -> {
                val quote = line[i]
                var j = i + 1
                while (j < line.length) {
                    if (line[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (line[j] == quote) {
                        j++
                        break
                    }
                    j++
                }
                val stop = j.coerceAtMost(line.length)
                withStyle(SpanStyle(color = colors.teal)) { append(line.substring(i, stop)) }
                i = stop
            }
            line[i].isDigit() -> {
                var j = i
                while (j < line.length && (line[j].isDigit() || line[j] == '.' || line[j] == '_')) j++
                withStyle(SpanStyle(color = colors.amber)) { append(line.substring(i, j)) }
                i = j
            }
            line[i] == '@' && lang.lowercase() in setOf("kotlin", "java") -> {
                var j = i + 1
                while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                withStyle(SpanStyle(color = colors.rose)) { append(line.substring(i, j)) }
                i = j
            }
            line[i].isLetter() || line[i] == '_' -> {
                var j = i
                while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                val word = line.substring(i, j)
                if (word in words) {
                    withStyle(SpanStyle(color = colors.violet)) { append(word) }
                } else {
                    append(word)
                }
                i = j
            }
            else -> {
                append(line[i])
                i++
            }
        }
    }
}

fun highlightCode(code: String, lang: String? = null, colors: SyntaxColors = DarkSyntax): AnnotatedString {
    val language = lang?.lowercase()?.ifBlank { "text" } ?: "text"
    return buildAnnotatedString {
        code.lines().forEachIndexed { index, line ->
            if (index > 0) append('\n')
            append(highlightLine(line, language, colors))
        }
    }
}

@Composable
fun highlightColor(lang: String): Color = if (lang == "text") DarkSyntax.dim else DarkSyntax.text
