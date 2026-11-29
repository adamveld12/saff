package com.vdhsn.saff.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Location
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.ULiteralExpression
import org.jetbrains.uast.UQualifiedReferenceExpression
import org.jetbrains.uast.USimpleNameReferenceExpression
import org.jetbrains.uast.skipParenthesizedExprDown

/** Keeps screens on the design system. Runs on :app only; :designsystem is where the raw APIs are allowed. */
class DesignSystemDetector : Detector(), SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> =
        listOf(UCallExpression::class.java, USimpleNameReferenceExpression::class.java)

    override fun createUastHandler(context: JavaContext) = object : UElementHandler() {
        /** Screens already migrated to the design system report as errors, the rest as warnings. */
        private fun report(rule: Rule, node: UElement?, location: Location, message: String) =
            context.report(if (context.file.name in MIGRATED_FILES) rule.error else rule.warning, node, location, message)

        override fun visitCallExpression(node: UCallExpression) {
            val method = node.resolve() ?: return
            val pkg = context.evaluator.getPackage(method)?.qualifiedName
            val name = unmangled(method)
            if (pkg == MATERIAL3 && name[0].isUpperCase() && name !in THEME_BRIDGE) {
                report(RAW_MATERIAL_COMPONENT, node, context.getLocation(node), "Use the Saffron component instead of material3 `$name`")
            }
            if (pkg == GRAPHICS && name == "Color") {
                report(HARDCODED_COLOR, node, context.getLocation(node), "Use a `Saffron.colors` token instead of a color literal")
            }
            if (name == "Text" && pkg == MATERIAL3 || name == "BasicText" && pkg == FOUNDATION_TEXT) {
                context.evaluator.computeArgumentMapping(node, method).forEach { (argument, parameter) ->
                    if (parameter.name in TEXT_STYLE_PARAMETERS) {
                        report(RAW_TEXT_STYLE, argument, context.getLocation(argument), "Use a `Saffron.typography` style instead of `${parameter.name}`")
                    }
                }
            }
        }

        override fun visitSimpleNameReferenceExpression(node: USimpleNameReferenceExpression) {
            val parent = node.uastParent as? UQualifiedReferenceExpression
            // Color.White does not resolve (its getter is name-mangled), so match the `Color` companion qualifier and the selector's name.
            val color = (parent?.selector as? USimpleNameReferenceExpression)?.identifier
            if ((node.resolve() as? PsiClass)?.qualifiedName == COLOR_COMPANION && color in PALETTE) {
                report(HARDCODED_COLOR, parent, context.getLocation(parent), "Use a `Saffron.colors` token instead of `Color.$color`")
            }
            val method = node.resolve() as? PsiMethod ?: return
            if (method.name in DIMENSION_UNITS && context.evaluator.getPackage(method)?.qualifiedName == UNIT && isNonZeroLiteral(parent?.receiver)) {
                report(HARDCODED_DIMENSION, parent, context.getLocation(parent), "Use a `Saffron.spacing`, `sizes` or `typography` token instead of a literal")
            }
        }
    }

    companion object {
        private const val MATERIAL3 = "androidx.compose.material3"
        private const val FOUNDATION_TEXT = "androidx.compose.foundation.text"
        private const val GRAPHICS = "androidx.compose.ui.graphics"
        private const val UNIT = "androidx.compose.ui.unit"
        private const val COLOR_COMPANION = "androidx.compose.ui.graphics.Color.Companion"
        /** The theme wrapper stays in MainActivity until material3 is gone from :app. */
        private val THEME_BRIDGE = setOf("MaterialTheme")
        private val TEXT_STYLE_PARAMETERS = setOf("fontSize", "style")
        private val DIMENSION_UNITS = setOf("getDp", "getSp")
        private val PALETTE = setOf("White", "Black", "Gray", "DarkGray", "LightGray", "Red", "Green", "Blue", "Yellow", "Cyan", "Magenta")

        /** Compose value-class parameters (Color, TextUnit) mangle function names, e.g. `Text--4IGK_g`. */
        /** `0.dp` and `0.sp` carry no design decision, so only other literals are reported. */
        private fun isNonZeroLiteral(receiver: UExpression?) =
            (receiver?.skipParenthesizedExprDown() as? ULiteralExpression)?.let { (it.value as? Number)?.toDouble() != 0.0 } == true

        private fun unmangled(method: PsiMethod) = method.name.substringBefore('-')

        /** Add a screen's file name here once it has no warnings left, so it cannot regress. */
        val MIGRATED_FILES = setOf("SearchSettingsScreen.kt", "DrawerSettingsScreen.kt", "Dialogs.kt", "PickerScreen.kt", "AssistantChat.kt", "HistoryView.kt", "SearchScreen.kt", "SearchBar.kt", "AppViews.kt", "HomeScreen.kt", "Common.kt", "ReorderableColumn.kt", "ReorderableGrid.kt")

        class Rule(id: String, private val summary: String) {
            private fun issue(id: String, severity: Severity) = Issue.create(
                id, summary, "$summary. Screens take their look from `:designsystem` so it stays in one place.",
                Category.CORRECTNESS, 5, severity, Implementation(DesignSystemDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )

            val warning = issue(id, Severity.WARNING)
            val error = issue("${id}Migrated", Severity.ERROR)
        }

        val RAW_MATERIAL_COMPONENT = Rule("RawMaterialComponent", "material3 component used outside the design system")
        val HARDCODED_COLOR = Rule("HardcodedColor", "Hard-coded color outside the design system tokens")
        val HARDCODED_DIMENSION = Rule("HardcodedDimension", "Hard-coded dp or sp literal outside the design system tokens")
        val RAW_TEXT_STYLE = Rule("RawTextStyle", "Text styled with fontSize or style outside the design system")
        val ALL = listOf(RAW_MATERIAL_COMPONENT, HARDCODED_COLOR, HARDCODED_DIMENSION, RAW_TEXT_STYLE).flatMap { listOf(it.warning, it.error) }
    }
}
