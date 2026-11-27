/*
 * Kuroko Minimal 2 Pill Add-on for Morphe.
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * Additional patch file only. No original Morphe source file needs editing.
 */
package app.morphe.patches.youtube.layout.miniplayer

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.util.findInstructionIndicesReversedOrThrow
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.util.getFreeRegisterProvider
import app.morphe.patches.youtube.shared.Constants.COMPATIBILITY_YOUTUBE
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val MINIMAL = "Lapp/morphe/extension/youtube/patches/MinimalMiniplayerPatch;"
private const val GLASS = "Lapp/morphe/extension/shared/ui/glass/GlassCapsuleDrawable;"
private const val ADDON = "Lapp/morphe/extension/youtube/patches/Minimal2PillAddon;"
private const val RECT = "Landroid/graphics/Rect;"

/**
 * Build-time-only options. There are NO new preferences in the patched YouTube app.
 * Build this alongside Morphe's original miniplayerPatch so its DEX extension is present.
 */
val minimal2PillAddonPatch = patch(
    name = "Kuroko Minimal 2 Pill",
    description = "Restyles Minimal 2: remove rim, pill corners and match navbar width. Patch-time options only."
) {
    dependsOn(miniplayerPatch)
    compatibleWith(COMPATIBILITY_YOUTUBE)

    val removeRim by booleanOption(
        key = "removeRim",
        default = true,
        title = "Remove bright outline",
        description = "Remove the glass rim/bevel without changing the background fill."
    )
    val pillCorners by booleanOption(
        key = "pillCorners",
        default = true,
        title = "Pill corners",
        description = "Set corner radius to half the existing 56 dp bar height."
    )
    val widthDp by stringOption(
        key = "widthDp",
        default = "0",
        title = "Miniplayer width (dp)",
        description = "0 = follow the floating navbar width; positive number = fixed width in dp."
    ) {
        it?.toIntOrNull()?.let { n -> n == 0 || n in 200..600 } == true
    }

    execute {
        val selectedWidth = widthDp?.toIntOrNull()
            ?: error("widthDp must be 0 or an integer between 200 and 600")
        require(selectedWidth == 0 || selectedWidth in 200..600) {
            "widthDp must be 0 (follow navbar) or between 200 and 600 dp"
        }

        // These are the *compiled* Morphe extension methods (added by sharedExtensionPatch).
        // No original Morphe patch implementation is modified at source level.
        val minimal = mutableClassDefBy(MINIMAL)

        if (removeRim == true) {
            // glassFor(...) returns the drawable, either new or cached. Affect ONLY
            // this player's drawable; the navbar drawable remains unchanged.
            val glassFor = minimal.methods.single { it.name == "glassFor" }
            glassFor.findInstructionIndicesReversedOrThrow(Opcode.RETURN_OBJECT).forEach { index ->
                val resultRegister = glassFor
                    .getInstruction<OneRegisterInstruction>(index).registerA
                glassFor.addInstructions(index, """
                    invoke-static { v$resultRegister }, $ADDON->removeRim($GLASS)V
                """.trimIndent())
            }
        }

        if (pillCorners == true) {
            // Used for both the glass capsule and the existing video outline.
            val radiusMethod = minimal.methods.single { it.name == "glassCornerRadius" }
            radiusMethod.findInstructionIndicesReversedOrThrow(Opcode.RETURN).forEach { index ->
                val resultRegister = radiusMethod
                    .getInstruction<OneRegisterInstruction>(index).registerA
                radiusMethod.addInstructions(index, """
                    invoke-static { p0, v$resultRegister }, $ADDON->pillRadius(FF)F
                    move-result v$resultRegister
                """.trimIndent())
            }
        }

        // barBoundsFor is Morphe's one authoritative bounds calculation path.
        // Run after its existing landscape fit; do not replace the implementation.
        val bounds = minimal.methods.single { it.name == "barBoundsFor" }
        val index = bounds.implementation!!.instructions.lastIndex
        require(bounds.implementation!!.instructions.last().opcode == Opcode.RETURN_VOID) {
            "Morphe's barBoundsFor layout changed; refusing an unsafe patch"
        }
        val free = bounds.getFreeRegisterProvider(index, 3)
        val rectRegister = free.getFreeRegister4Bit()
        val spanRegister = free.getFreeRegister4Bit()
        val widthRegister = free.getFreeRegister4Bit()
        bounds.addInstructions(index, """
            sget-object v$rectRegister, $MINIMAL->barBounds:$RECT
            sget-object v$spanRegister, $MINIMAL->barSpan:$RECT
            const/16 v$widthRegister, $selectedWidth
            invoke-static { v$rectRegister, v$spanRegister, v$widthRegister }, $ADDON->adjustWidth($RECT${RECT}I)V
        """.trimIndent())
    }
}
