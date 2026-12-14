package com.example.baocaocuoiky.data.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPasswordHasherTest {
    @Test fun encode_doesNotStorePlainText_andVerifiesCorrectPassword() {
        val encoded = LocalPasswordHasher.encode("123456")
        assertNotEquals("123456", encoded)
        assertTrue(LocalPasswordHasher.isEncoded(encoded))
        assertTrue(LocalPasswordHasher.verify(encoded, "123456"))
        assertFalse(LocalPasswordHasher.verify(encoded, "wrong-password"))
    }
    @Test fun encode_usesDifferentSaltForSamePassword() {
        val first = LocalPasswordHasher.encode("campus-share")
        val second = LocalPasswordHasher.encode("campus-share")
        assertNotEquals(first, second)
        assertTrue(LocalPasswordHasher.verify(first, "campus-share"))
        assertTrue(LocalPasswordHasher.verify(second, "campus-share"))
    }
    @Test fun verify_acceptsLegacyDemoPasswordForMigration() {
        assertTrue(LocalPasswordHasher.verify("123456", "123456"))
        assertFalse(LocalPasswordHasher.verify("123456", "654321"))
    }
    @Test fun verify_rejectsMalformedHash() {
        assertFalse(LocalPasswordHasher.verify("pbkdf2_sha1\$bad\$hash", "123456"))
    }
}
