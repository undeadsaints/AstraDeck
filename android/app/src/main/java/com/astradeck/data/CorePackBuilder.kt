package com.astradeck.data

import android.content.Context
import com.android.apksig.ApkSigner
import java.io.File
import java.io.FileOutputStream
import java.security.KeyFactory
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Android refuses to dlopen a core from writable app storage or public
 * downloads. It does allow a core that was extracted from an installed APK's
 * native library directory. This builder takes the bundled, unsigned core-pack
 * template APK for one core, adds the downloaded `.so`, and signs the result
 * with the local Astra core-pack key. The signed APK is handed to Android's
 * package installer; the installed copy is what the embedded player loads.
 */
object CorePackBuilder {
    const val TEMPLATE_DIR = "corepacks"
    private const val KEY_ASSET = "$TEMPLATE_DIR/corepack.key"
    private const val CERT_ASSET = "$TEMPLATE_DIR/corepack.crt"

    fun build(context: Context, core: DownloadableCore, coreFile: File): File {
        require(coreFile.isFile && coreFile.length() > 0L) { "The downloaded core is empty" }
        val outputDir = File(context.cacheDir, TEMPLATE_DIR).apply { mkdirs() }
        val unsigned = File(outputDir, "${core.id}-unsigned.apk")
        val signed = File(outputDir, "${core.id}-signed.apk")
        unsigned.delete()
        signed.delete()

        context.assets.open("$TEMPLATE_DIR/${core.id}.apk").use { template ->
            ZipInputStream(template).use { input ->
                ZipOutputStream(FileOutputStream(unsigned)).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val entry = input.nextEntry ?: break
                        if (entry.isDirectory) continue
                        // Android 11+ requires resources.arsc to be stored
                        // uncompressed and 4-byte aligned. This repacker does
                        // not align, and the pack label is a literal string, so
                        // the table is omitted entirely; the pack installs and
                        // its native library still extracts.
                        if (entry.name == "resources.arsc") continue
                        if (entry.name == "lib/arm64-v8a/${core.libraryFileName}") continue
                        output.putNextEntry(ZipEntry(entry.name))
                        var read = input.read(buffer)
                        while (read >= 0) {
                            output.write(buffer, 0, read)
                            read = input.read(buffer)
                        }
                        output.closeEntry()
                    }
                    val library = ZipEntry("lib/arm64-v8a/${core.libraryFileName}").apply {
                        method = ZipEntry.DEFLATED
                    }
                    output.putNextEntry(library)
                    coreFile.inputStream().use { coreInput ->
                        var read = coreInput.read(buffer)
                        while (read >= 0) {
                            output.write(buffer, 0, read)
                            read = coreInput.read(buffer)
                        }
                    }
                    output.closeEntry()
                }
            }
        }

        val key = KeyFactory.getInstance("RSA").generatePrivate(
            PKCS8EncodedKeySpec(readAsset(context, KEY_ASSET)),
        )
        val certificate = trustedCertificate(context)

        val signer = ApkSigner.Builder(
            listOf(
                ApkSigner.SignerConfig.Builder("corepack", key, listOf(certificate)).build(),
            ),
        )
            .setInputApk(unsigned)
            .setOutputApk(signed)
            .setMinSdkVersion(31)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(false)
            .build()
        signer.sign()
        unsigned.delete()
        return signed
    }

    fun trustedCertificate(context: Context): X509Certificate =
        context.assets.open(CERT_ASSET).use { input ->
            CertificateFactory.getInstance("X.509").generateCertificate(input) as X509Certificate
        }

    private fun readAsset(context: Context, name: String): ByteArray =
        context.assets.open(name).use { it.readBytes() }
}
