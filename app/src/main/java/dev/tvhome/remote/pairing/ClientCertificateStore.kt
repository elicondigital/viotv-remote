package dev.tvhome.remote.pairing

import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.ContentSigner
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Date
import java.util.UUID
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Persists the phone's Android TV Remote v2 client certificate.
 *
 * Certificate structure is built with BouncyCastle ASN.1 helpers, but all JCA
 * lookups use the platform provider (Conscrypt / AndroidOpenSSL on device).
 * Never resolve algorithms through the provider name "BC": Android ships a
 * stripped provider under that name, and on API 28+ it no longer implements
 * SHA256withRSA.
 */
class ClientCertificateStore(private val directory: File) {
    private val keystoreFile = File(directory, "client.p12")
    private val metaFile = File(directory, "client.meta")

    init {
        directory.mkdirs()
    }

    @Synchronized
    fun ensure(): ClientIdentity {
        if (keystoreFile.exists()) {
            return load()
        }
        return generate()
    }

    fun sslContext(pinnedFingerprint: String? = null): SSLContext {
        ensure()
        val keyStore = KeyStore.getInstance(KEYSTORE_TYPE)
        keystoreFile.inputStream().use { keyStore.load(it, STORE_PASSWORD) }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(keyStore, STORE_PASSWORD)
        val trust = TofuTrustManager(pinnedFingerprint)
        return SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, arrayOf<TrustManager>(trust), SecureRandom())
        }
    }

    fun fingerprintOf(certificate: X509Certificate): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun load(): ClientIdentity {
        val keyStore = KeyStore.getInstance(KEYSTORE_TYPE)
        keystoreFile.inputStream().use { keyStore.load(it, STORE_PASSWORD) }
        val cert = keyStore.getCertificate(ALIAS) as X509Certificate
        val key = keyStore.getKey(ALIAS, STORE_PASSWORD) as PrivateKey
        return ClientIdentity(cert, key)
    }

    internal fun generate(): ClientIdentity {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048, SecureRandom())
        val keyPair = generator.generateKeyPair()
        val now = System.currentTimeMillis()
        val subject = X500Name("CN=VioTV-${UUID.randomUUID()}")
        val builder = JcaX509v3CertificateBuilder(
            subject,
            BigInteger(160, SecureRandom()),
            Date(now - 86_400_000L),
            Date(now + 20L * 365 * 86_400_000L),
            subject,
            keyPair.public,
        )
        builder.addExtension(Extension.basicConstraints, true, BasicConstraints(false))
        builder.addExtension(
            Extension.keyUsage,
            true,
            KeyUsage(KeyUsage.digitalSignature or KeyUsage.keyEncipherment),
        )
        val holder = builder.build(platformOrBundledSigner(keyPair.private))
        val certificate = convertCertificate(holder.encoded)
        certificate.verify(keyPair.public)
        require(certificate.publicKey is RSAPublicKey) { "Generated certificate is not RSA" }

        val keyStore = KeyStore.getInstance(KEYSTORE_TYPE)
        keyStore.load(null, STORE_PASSWORD)
        keyStore.setKeyEntry(ALIAS, keyPair.private, STORE_PASSWORD, arrayOf(certificate))
        keystoreFile.outputStream().use { keyStore.store(it, STORE_PASSWORD) }
        metaFile.writeText(subject.toString())
        return ClientIdentity(certificate, keyPair.private)
    }

    companion object {
        private const val ALIAS = "viotv"
        private const val KEYSTORE_TYPE = "PKCS12"
        private val STORE_PASSWORD = CharArray(0)

        internal fun platformOrBundledSigner(privateKey: PrivateKey): ContentSigner {
            return try {
                Signature.getInstance("SHA256withRSA")
                JcaContentSignerBuilder("SHA256withRSA").build(privateKey)
            } catch (_: Exception) {
                // Pass a concrete provider instance. Looking up "BC" by name can
                // resolve Android's stripped system provider instead of ours.
                JcaContentSignerBuilder("SHA256withRSA")
                    .setProvider(BouncyCastleProvider())
                    .build(privateKey)
            }
        }

        internal fun convertCertificate(encoded: ByteArray): X509Certificate {
            return try {
                val factory = CertificateFactory.getInstance("X.509")
                factory.generateCertificate(encoded.inputStream()) as X509Certificate
            } catch (_: Exception) {
                JcaX509CertificateConverter()
                    .setProvider(BouncyCastleProvider())
                    .getCertificate(org.bouncycastle.cert.X509CertificateHolder(encoded))
            }
        }
    }
}

data class ClientIdentity(
    val certificate: X509Certificate,
    val privateKey: PrivateKey,
)

class TofuTrustManager(
    private val pinnedFingerprint: String?,
) : X509TrustManager {
    @Volatile
    var lastSeenFingerprint: String? = null
        private set

    @Volatile
    var lastCertificate: X509Certificate? = null
        private set

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        val cert = chain?.firstOrNull() ?: throw java.security.cert.CertificateException("Missing TV certificate")
        lastCertificate = cert
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(cert.encoded)
            .joinToString("") { "%02x".format(it) }
        lastSeenFingerprint = fingerprint
        if (!pinnedFingerprint.isNullOrBlank() && !pinnedFingerprint.equals(fingerprint, ignoreCase = true)) {
            throw java.security.cert.CertificateException("TV certificate fingerprint changed")
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
