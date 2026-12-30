package org.rsmod.api.net.rsprot.websocket.tls

import java.io.File
import java.io.FileInputStream
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.time.Instant

internal data class CertificateFiles(val certChainFile: File, val keyFile: File) {
    fun fingerprint(): String =
        "${certChainFile.lastModified()}:${certChainFile.length()}:" +
            "${keyFile.lastModified()}:${keyFile.length()}"

    fun exists(): Boolean = certChainFile.exists() && keyFile.exists()
}

internal fun certificateExpiry(certChainFile: File): Instant? =
    readCertificate(certChainFile)?.notAfter?.toInstant()

internal fun readCertificate(certChainFile: File): X509Certificate? =
    runCatching {
            FileInputStream(certChainFile).use {
                CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate
            }
        }
        .getOrNull()
