package com.vdhsn.saff.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withPackage
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Ignore
import org.junit.Test

private const val DS = "com.vdhsn.saff.designsystem"
private val designsystem = Konsist.scopeFromDirectory("designsystem/src/main")

class ArchitectureTest {
    @Test
    fun `every public composable in atoms, molecules and organisms has a preview`() {
        val previews = designsystem.functions().filter { it.hasAnnotationWithName("Preview") }
        designsystem.functions()
            .filter { it.hasPublicOrDefaultModifier && it.hasAnnotationWithName("Composable") && !it.hasAnnotationWithName("Preview") }
            .filter { f -> listOf("atoms", "molecules", "organisms").any { f.packagee?.name?.startsWith("$DS.$it") == true } }
            .assertTrue { f -> f.hasAnnotationWithName("PreviewedBy") || previews.any { it.text.contains("${f.name}(") } }
    }

    @Test
    fun `atoms do not depend on molecules or organisms`() = noImports("atoms", "molecules", "organisms")

    @Test
    fun `molecules do not depend on organisms`() = noImports("molecules", "organisms")

    /** Reporting only until screens migrate: drop @Ignore in the lock-down step. Today most screens still import material3. */
    @Ignore("Screens still use material3; the RawMaterialComponent lint rule reports it meanwhile")
    @Test
    fun `ui imports no material3`() {
        Konsist.scopeFromDirectory("app/src/main").files.withPackage("com.vdhsn.saff.launcher.ui..")
            .assertFalse { file -> file.imports.any { it.name.startsWith("androidx.compose.material3") } }
    }

    private fun noImports(level: String, vararg above: String) =
        designsystem.files.withPackage("$DS.$level..")
            .assertFalse { file -> file.imports.any { import -> above.any { import.name.startsWith("$DS.$it") } } }
}
