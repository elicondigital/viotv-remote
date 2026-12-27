package dev.tvhome.remote.pairing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.KeyStore
import java.security.Provider
import java.security.Security
import java.security.Signature
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey

class ClientCertificateStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun generatesSelfSignedRsaCertificateWithoutBcProviderName() {
        withAndroidStyleStubBcProvider {
            val store = ClientCertificateStore(tmp.newFolder("certs"))
            val identity = store.ensure()
            val certificate = identity.certificate

            assertEquals("RSA", certificate.publicKey.algorithm)
            assertTrue(certificate.publicKey is RSAPublicKey)
            assertEquals(certificate.subjectX500Principal, certificate.issuerX500Principal)
            certificate.verify(certificate.publicKey)

            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(certificate.publicKey)
            verifier.update(certificate.tbsCertificate)
            assertTrue(verifier.verify(certificate.signature))

            val fingerprint = store.fingerprintOf(certificate)
            assertEquals(64, fingerprint.length)
            assertTrue(fingerprint.matches(Regex("^[0-9a-f]{64}$")))
        }
    }

    @Test
    fun reloadsPersistedCertificateAndBuildsTlsContext() {
        withAndroidStyleStubBcProvider {
            val dir = tmp.newFolder("certs-reload")
            val first = ClientCertificateStore(dir).ensure()
            val second = ClientCertificateStore(dir).ensure()
            assertEquals(first.certificate, second.certificate)
            assertEquals(
                first.certificate.publicKey,
                second.certificate.publicKey,
            )

            val ssl = ClientCertificateStore(dir).sslContext()
            assertEquals("TLS", ssl.protocol)
            assertTrue(ssl.socketFactory != null)

            val keyStore = KeyStore.getInstance("PKCS12")
            dir.resolve("client.p12").inputStream().use { keyStore.load(it, CharArray(0)) }
            val stored = keyStore.getCertificate("viotv") as X509Certificate
            assertEquals(first.certificate, stored)
        }
    }

    @Test
    fun platformSha256WithRsaDoesNotRequireProviderNameBc() {
        withAndroidStyleStubBcProvider {
            val signer = Signature.getInstance("SHA256withRSA")
            assertFalse(signer.provider.name.equals("BC", ignoreCase = true))
            val identity = ClientCertificateStore(tmp.newFolder("certs-signer")).generate()
            val contentSigner = ClientCertificateStore.platformOrBundledSigner(identity.privateKey)
            contentSigner.outputStream.use { it.write(identity.certificate.tbsCertificate) }
            assertTrue(contentSigner.signature.isNotEmpty())
        }
    }

    private fun withAndroidStyleStubBcProvider(block: () -> Unit) {
        val existing = Security.getProvider("BC")
        if (existing != null) {
            Security.removeProvider("BC")
        }
        // Mimic Android 9+: a provider named "BC" exists but does not implement SHA256withRSA.
        Security.insertProviderAt(AndroidStubBcProvider(), 1)
        try {
            val stub = Security.getProvider("BC")
            assertTrue(stub is AndroidStubBcProvider)
            try {
                Signature.getInstance("SHA256withRSA", "BC")
                throw AssertionError("Stub BC provider must not implement SHA256withRSA")
            } catch (_: Exception) {
                // expected
            }
            block()
        } finally {
            Security.removeProvider("BC")
            if (existing != null) {
                Security.addProvider(existing)
            }
        }
    }

    private class AndroidStubBcProvider : Provider("BC", 1.0, "Android stub BC without SHA256withRSA")
}
