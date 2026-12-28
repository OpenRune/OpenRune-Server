package org.rsmod.api.net.rsprot.provider

import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import net.rsprot.crypto.rsa.RsaKeyPair

object RsaProvider {
    fun from(file: Path): RsaKeyPair {
        val body =
            Files.readAllLines(file)
                .filterNot { it.startsWith("-----") }
                .joinToString(separator = "")
        val keySpec = PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(body))
        val privateKey = KeyFactory.getInstance("RSA").generatePrivate(keySpec) as RSAPrivateKey
        return RsaKeyPair(privateKey.privateExponent, privateKey.modulus)
    }
}
