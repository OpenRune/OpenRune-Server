package org.rsmod.server.install

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.michaelbull.logging.InlineLogger
import dev.openrune.DirectoryConstants
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectories
import kotlin.io.path.exists

fun main(args: Array<String>): Unit = GameNetworkRsaGenerator().main(args)

class GameNetworkRsaGenerator : CliktCommand(name = "generate-rsa") {
    private val preferredDir by option("-outputDir")
    private val privateKeyFileName by option("-privateKeyFile").default("game.key")
    private val publicModFileName by option("-publicModFile").default("client.key")
    private val fileOverwrite by option("-fileOverwrite").flag(default = false)

    private val logger = InlineLogger()

    private val cacheDir: Path
        get() = preferredDir?.let { Paths.get(it) } ?: DirectoryConstants.DATA_PATH

    override fun run() {
        val gameKeyFile = cacheDir.resolve(privateKeyFileName)
        val clientModFile = cacheDir.resolve(publicModFileName)
        if (!fileOverwrite && gameKeyFile.exists() && clientModFile.exists()) {
            logger.info {
                "RSA key files already found: $gameKeyFile and $clientModFile"
            }
            return
        }
        cacheDir.createDirectories()
        logger.info { "Generating RSA key to ${gameKeyFile.absolutePathString()}" }
        create(gameKeyFile, clientModFile)
        logger.info { "Generated RSA key." }
    }

    private fun create(privateKeyFile: Path, pubModFile: Path, bitLength: Int = 1024) {
        val keyPairGenerator = KeyPairGenerator.getInstance("RSA")
        keyPairGenerator.initialize(bitLength)
        val keyPair = keyPairGenerator.generateKeyPair()

        val privateKey = keyPair.private as RSAPrivateKey
        val publicKey = keyPair.public as RSAPublicKey

        val publicExponent = publicKey.publicExponent.toString(16)
        val publicModulus = publicKey.modulus.toString(16)

        Files.newBufferedWriter(privateKeyFile).use { writer ->
            writer.write("-----BEGIN RSA PRIVATE KEY-----")
            writer.newLine()
            for (line in Base64.getEncoder().encodeToString(privateKey.encoded).chunked(64)) {
                writer.write(line)
                writer.newLine()
            }
            writer.write("-----END RSA PRIVATE KEY-----")
            writer.newLine()
        }

        Files.newBufferedWriter(pubModFile).use { writer ->
            writer.write("Exponent: $publicExponent")
            writer.newLine()
            writer.write("Modulus: $publicModulus")
        }

        println()
        println("Place these keys in the client (find BigInteger(\"10001\" in client code):")
        println("--------------------")
        println("exponent: $publicExponent")
        println("modulus: $publicModulus")
        println("--------------------")
        println("Additionally, these details have been written to ${pubModFile.toAbsolutePath()}")
        println()
    }
}
