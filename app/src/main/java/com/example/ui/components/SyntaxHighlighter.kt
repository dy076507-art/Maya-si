package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.SyntaxAnnotation
import com.example.ui.theme.SyntaxComment
import com.example.ui.theme.SyntaxFunction
import com.example.ui.theme.SyntaxKeyword
import com.example.ui.theme.SyntaxNumber
import com.example.ui.theme.SyntaxString
import com.example.ui.theme.SyntaxType

object SyntaxHighlighter {

    private val kotlinKeywords = setOf(
        "package", "import", "class", "interface", "object", "fun", "val", "var", "return",
        "if", "else", "when", "for", "while", "do", "try", "catch", "finally", "throw",
        "private", "public", "protected", "internal", "override", "open", "abstract", "data",
        "sealed", "enum", "suspend", "companion", "lateinit", "by", "in", "out", "is", "as",
        "null", "true", "false", "this", "super", "const", "inline", "reified", "typealias",
        "function", "export", "default", "let", "async", "await", "new", "void", "extends",
        "implements", "static", "final", "boolean", "int", "long", "double", "float", "string"
    )

    private val tokenRegex = Regex(
        """(//[^\n]*|/\*[\s\S]*?\*/|<!--[\s\S]*?-->|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|@[A-Za-z_][A-Za-z0-9_]*|\b\d+(?:\.\d+)?[fFLl]?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)"""
    )

    fun highlight(code: String, language: String = "kt"): AnnotatedString {
        val safeCode = if (code.length > 40_000) code.take(40_000) else code
        val isXmlOrHtml = language.lowercase() in setOf("xml", "html", "htm")
        return buildAnnotatedString {
            append(safeCode)
            tokenRegex.findAll(safeCode).forEach { match ->
                val token = match.value
                val start = match.range.first
                val end = match.range.last + 1
                val color: Color? = when {
                    token.startsWith("//") || token.startsWith("/*") || token.startsWith("<!--") -> SyntaxComment
                    token.startsWith("\"") || token.startsWith("'") -> SyntaxString
                    token.startsWith("@") -> SyntaxAnnotation
                    token.first().isDigit() -> SyntaxNumber
                    token in kotlinKeywords -> SyntaxKeyword
                    isXmlOrHtml && start > 0 && safeCode[start - 1] in setOf('<', '/') -> SyntaxType
                    token.first().isUpperCase() && token.any { it.isLowerCase() } -> SyntaxType
                    end < safeCode.length && safeCode[end] == '(' -> SyntaxFunction
                    else -> null
                }
                if (color != null) {
                    val weight = if (color == SyntaxKeyword) FontWeight.SemiBold else FontWeight.Normal
                    addStyle(SpanStyle(color = color, fontWeight = weight), start, end)
                }
            }
            if (code.length > 40_000) {
                append(code.substring(40_000))
            }
        }
    }
}
