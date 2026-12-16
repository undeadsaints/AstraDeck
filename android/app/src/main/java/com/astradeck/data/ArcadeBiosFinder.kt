package com.astradeck.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * One arcade BIOS/JVS archive found in a folder Astra already has access to.
 * Nothing is downloaded here: the finder only reads file names, counts ZIP
 * entries, and checks for the handful of entries MAME needs.
 */
data class ArcadeBiosFinding(
    val assetId: String,
    val fileName: String,
    val uri: Uri,
    val location: String,
    val bytes: Long,
    val entryCount: Int,
    val readable: Boolean,
    val verified: Boolean,
    val matchedMarkers: List<String>,
    val missingMarkers: List<String>,
) {
    val id: String get() = uri.toString()
    val asset: BiosAsset? get() = BiosCatalog.byId(assetId)
}

private data class ArcadeBiosTarget(
    val assetId: String,
    val fileName: String,
    /** Every group needs at least one matching entry; groups are ANDed. */
    val requiredGroups: List<List<String>>,
)

private data class ArchiveInspection(
    val entryCount: Int,
    val readable: Boolean,
    val matchedMarkers: List<String>,
    val missingMarkers: List<String>,
) {
    val verified: Boolean
        get() = readable && entryCount > 0 && missingMarkers.isEmpty()
}

/**
 * Locates the arcade firmware archives MAME reads beside a ROM set. Only
 * user-granted ROM trees and Astra's own system folder are scanned, and the
 * files stay where they are until the user imports one.
 */
class ArcadeBiosFinder(
    private val context: Context,
    private val library: LibraryRepository,
) {
    fun scan(): List<ArcadeBiosFinding> {
        val targets = ArcadeBiosTargets.associateBy { it.fileName.lowercase(Locale.US) }
        val findings = LinkedHashMap<String, ArcadeBiosFinding>()
        val seenUris = HashSet<String>()

        library.romFolders.value.forEach { folder ->
            val treeUri = runCatching { Uri.parse(folder.uri) }.getOrNull() ?: return@forEach
            scanTree(treeUri, folder.name, targets, findings, seenUris)
        }

        BiosRepository.systemDir(context).listFiles()
            ?.filter { it.isFile }
            ?.forEach { file ->
                val target = targets[file.name.lowercase(Locale.US)] ?: return@forEach
                addFinding(
                    findings = findings,
                    target = target,
                    uri = Uri.fromFile(file),
                    location = "Astra system folder",
                    bytes = file.length(),
                )
            }

        return findings.values.toList()
    }

    private fun scanTree(
        treeUri: Uri,
        rootName: String,
        targets: Map<String, ArcadeBiosTarget>,
        findings: LinkedHashMap<String, ArcadeBiosFinding>,
        seenUris: MutableSet<String>,
    ) {
        val rootId = runCatching {
            DocumentsContract.getTreeDocumentId(treeUri)
        }.getOrNull() ?: return

        fun walk(documentId: String, depth: Int, path: String) {
            if (depth > MAX_DEPTH || findings.size >= MAX_FINDINGS) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                documentId,
            )
            val cursor = runCatching {
                context.contentResolver.query(childrenUri, PROJECTION, null, null, null)
            }.getOrNull() ?: return

            cursor.use { rows ->
                while (rows.moveToNext() && findings.size < MAX_FINDINGS) {
                    val childId = rows.getString(0) ?: continue
                    val name = rows.getString(1) ?: continue
                    if (name.isBlank() || name.startsWith(".")) continue
                    val mime = rows.getString(2)
                    val size = if (rows.isNull(3)) 0L else rows.getLong(3)

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!name.equals("Android", ignoreCase = true)) {
                            walk(childId, depth + 1, "$path/$name")
                        }
                        continue
                    }

                    val target = targets[name.lowercase(Locale.US)] ?: continue
                    val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                        treeUri,
                        childId,
                    )
                    if (!seenUris.add(documentUri.toString())) continue
                    addFinding(
                        findings = findings,
                        target = target,
                        uri = documentUri,
                        location = "$path/$name",
                        bytes = size,
                    )
                }
            }
        }

        walk(rootId, 0, rootName)
    }

    private fun addFinding(
        findings: LinkedHashMap<String, ArcadeBiosFinding>,
        target: ArcadeBiosTarget,
        uri: Uri,
        location: String,
        bytes: Long,
    ) {
        val inspection = inspect(uri, target)
        val finding = ArcadeBiosFinding(
            assetId = target.assetId,
            fileName = target.fileName,
            uri = uri,
            location = location,
            bytes = bytes,
            entryCount = inspection.entryCount,
            readable = inspection.readable,
            verified = inspection.verified,
            matchedMarkers = inspection.matchedMarkers,
            missingMarkers = inspection.missingMarkers,
        )
        val key = target.fileName.lowercase(Locale.US)
        val existing = findings[key]
        // Prefer a copy that validates over an earlier unreadable/incomplete one.
        if (existing == null || (!existing.verified && finding.verified)) {
            findings[key] = finding
        }
    }

    private fun inspect(uri: Uri, target: ArcadeBiosTarget): ArchiveInspection {
        val entryNames = LinkedHashSet<String>()
        var readable = false
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream.buffered()).use { zip ->
                    while (entryNames.size < MAX_ZIP_ENTRIES) {
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory) continue
                        entryNames += entry.name
                            .substringAfterLast('/')
                            .lowercase(Locale.US)
                    }
                }
                readable = true
            }
        }

        val matched = ArrayList<String>()
        val missing = ArrayList<String>()
        target.requiredGroups.forEach { group ->
            val hit = group.firstOrNull { marker ->
                entryNames.any { name -> markerMatches(marker, name) }
            }
            if (hit != null) matched += hit else missing += group.first()
        }
        return ArchiveInspection(
            entryCount = entryNames.size,
            readable = readable,
            matchedMarkers = matched,
            missingMarkers = missing,
        )
    }

    private fun markerMatches(marker: String, entryName: String): Boolean {
        val star = marker.indexOf('*')
        if (star < 0) return entryName == marker
        val prefix = marker.substring(0, star)
        val suffix = marker.substring(star + 1)
        return entryName.length >= prefix.length + suffix.length &&
            entryName.startsWith(prefix) &&
            entryName.endsWith(suffix)
    }

    companion object {
        private const val MAX_DEPTH = 6
        private const val MAX_FINDINGS = 3
        private const val MAX_ZIP_ENTRIES = 512

        private val PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )

        private val ArcadeBiosTargets: List<ArcadeBiosTarget> = listOf(
            ArcadeBiosTarget(
                assetId = "neogeo",
                fileName = "neogeo.zip",
                requiredGroups = listOf(
                    listOf("sfix.sfix"),
                    listOf("sm1.sm1"),
                    listOf(
                        "sp-s2.sp1",
                        "sp-s.sp1",
                        "sp-u2.sp1",
                        "sp-e.sp1",
                        "sp-1v1_3db8c.bin",
                        "uni-bios.rom",
                    ),
                ),
            ),
            ArcadeBiosTarget(
                assetId = "naomi",
                fileName = "naomi.zip",
                requiredGroups = listOf(listOf("epr-2157*.ic27")),
            ),
            ArcadeBiosTarget(
                assetId = "awbios",
                fileName = "awbios.zip",
                requiredGroups = listOf(
                    listOf("bios0.ic23", "bios1.ic23", "fpr-24363.ic48"),
                ),
            ),
            ArcadeBiosTarget(
                assetId = "mie",
                fileName = "mie.zip",
                requiredGroups = listOf(listOf("315-6146.bin")),
            ),
            ArcadeBiosTarget(
                assetId = "jvs13551",
                fileName = "jvs13551.zip",
                requiredGroups = listOf(
                    listOf(
                        "sp5001.bin",
                        "sp5001-a.bin",
                        "sp5001-b.bin",
                        "sp5002-a.bin",
                        "315-6215.bin",
                    ),
                ),
            ),
        )
    }
}
