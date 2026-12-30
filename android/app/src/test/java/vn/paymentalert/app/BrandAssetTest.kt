package vn.paymentalert.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

class BrandAssetTest {
    @Test
    fun appLogoMatchesApprovedTransparentArtwork() {
        val logo = Path.of("src/main/res/drawable-nodpi/payment_alert_logo.png")
        val approvedSha256 = "9978ba25dc82c1ab1811ca6a51a4683453228fca44664f31401644dfe090bed2"

        val digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(logo))
        val actualSha256 = HexFormat.of().formatHex(digest)

        assertEquals(approvedSha256, actualSha256)
    }
}
