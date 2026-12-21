package app.revanced.patches.krokette.syncsharelinks

import app.revanced.patcher.extensions.ExternalLabel
import app.revanced.patcher.extensions.addInstructionsWithLabels
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction

/** Sync for Reddit, free version. The patch uses its obfuscated names, so it only applies to this version. */
private const val SYNC_PACKAGE = "com.laurencedawson.reddit_sync"
private const val SYNC_VERSION = "v23.06.30-13:39"

// Names no other bundle uses: ReVanced Manager loads every bundle together, and the patcher keeps only the first
// class or extension file of a given name.
private const val EXTENSION = "extensions/krokette-syncsharelinks.rve"
private const val SHARE_LINKS = "Lapp/revanced/extension/krokette/syncsharelinks/ShareLinks;"

private const val STRING = "Ljava/lang/String;"
private const val CONTEXT = "Landroid/content/Context;"

/** Sync's link router: c() decides how every link opens, b(Context, String) hands it a link. */
private const val LINK_HELPER = "Ly7/b;"

@Suppress("unused")
val openUserShareLinksPatch = bytecodePatch(
    name = "Open user share links",
    description = "Opens reddit.com/u/<user>/s/... share links (how the Reddit app shares a multireddit) in Sync " +
        "instead of its in-app browser, and multireddit links that end in ?share_id=...",
) {
    compatibleWith(SYNC_PACKAGE(SYNC_VERSION))
    extendWith(EXTENSION)

    apply {
        val classDef = classDefs[LINK_HELPER] ?: throw PatchException("$LINK_HELPER not found")
        val helper = classDefs.getOrReplaceMutable(classDef)

        // The extension sends resolved links back through b(Context, String).
        helper.methods.firstOrNull {
            it.name == "b" && it.returnType == "Z" && it.parameterTypes.map(Any::toString) == listOf(CONTEXT, STRING)
        } ?: throw PatchException("$LINK_HELPER->b($CONTEXT$STRING)Z not found")

        // c(Context, View pairs, ?, link, ?, title, ?, Z, Z, Z): the link is p3.
        val parameters = listOf(CONTEXT, "[Lr0/d;", STRING, STRING, STRING, STRING, STRING, "Z", "Z", "Z")
        val router = helper.methods.firstOrNull {
            it.name == "c" && it.returnType == "Z" && it.parameterTypes.map(Any::toString) == parameters
        } ?: throw PatchException("$LINK_HELPER->c(...)Z not found")
        val instructions = router.implementation?.instructions?.toList()
            ?: throw PatchException("$LINK_HELPER->c has no code")
        val strings = instructions.mapNotNull { (it as? ReferenceInstruction)?.reference?.toString() }
        for (expected in listOf("Opening link: ", "Link title: ", "Was multi")) {
            if (expected !in strings) throw PatchException("$LINK_HELPER->c: \"$expected\" not found")
        }

        // Before anything else: clean the link, and stop when the extension takes over a share link.
        router.addInstructionsWithLabels(
            0,
            """
                invoke-static { p3 }, $SHARE_LINKS->cleanLink($STRING)$STRING
                move-result-object p3
                invoke-static { p0, p3 }, $SHARE_LINKS->handleLink($CONTEXT$STRING)Z
                move-result v0
                if-eqz v0, :route
                const/4 v0, 0x1
                return v0
            """,
            ExternalLabel("route", instructions.first()),
        )
    }
}
