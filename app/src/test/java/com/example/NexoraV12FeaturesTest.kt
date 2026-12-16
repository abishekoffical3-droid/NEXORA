package com.example

import com.example.data.repository.SocialFeedRepository
import com.example.ui.screens.auth.CountryDialCodes
import com.example.ui.screens.auth.PhoneAuthHelper
import com.example.util.GeoDistanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraV12FeaturesTest {

    @Test
    fun phoneAuthHelper_formatsNepalE164AndValidatesDigits() {
        assertEquals("+9779841234567", PhoneAuthHelper.formatE164("+977", "0984-123-4567"))
        assertEquals("+14155550199", PhoneAuthHelper.formatE164("1", "415 555 0199"))
        assertTrue(PhoneAuthHelper.isValidPhoneDigits("9841234567"))
        assertFalse(PhoneAuthHelper.isValidPhoneDigits("12345"))
        assertTrue(CountryDialCodes.all.any { it.dialCode == "+977" && it.isoCode == "NP" })
    }

    @Test
    fun phoneAuthHelper_hashesPasscodeDeterministicallyWithSalt() {
        val hashA = PhoneAuthHelper.hashPasscode("mySecret99", "uid_1")
        val hashB = PhoneAuthHelper.hashPasscode("mySecret99", "uid_1")
        val hashDifferentSalt = PhoneAuthHelper.hashPasscode("mySecret99", "uid_2")

        assertEquals(64, hashA.length)
        assertEquals(hashA, hashB)
        assertNotEquals(hashA, hashDifferentSalt)
        assertEquals("", PhoneAuthHelper.hashPasscode("", "uid_1"))
    }

    @Test
    fun geoDistanceCalculator_measuresHaversineAndFiltersJitter() {
        // Kathmandu Durbar Square -> Patan Durbar Square (~4.2 km)
        val distanceMeters = GeoDistanceCalculator.haversineMeters(
            27.7048, 85.3076,
            27.6727, 85.3253
        )
        assertTrue("Expected ~3800-4400m, got $distanceMeters", distanceMeters in 3500.0..4600.0)

        assertTrue(GeoDistanceCalculator.isValidMovementDelta(12.0, 8.0f))
        assertFalse(GeoDistanceCalculator.isValidMovementDelta(1.2, 5.0f))   // GPS micro-jitter < 2.5m
        assertFalse(GeoDistanceCalculator.isValidMovementDelta(20.0, 65.0f)) // poor accuracy > 40m
        assertFalse(GeoDistanceCalculator.isValidMovementDelta(250.0, 5.0f)) // unrealistic teleport > 120m
    }

    @Test
    fun socialFeed_normalizesUsernamesAndAutoPromotesAt100Followers() {
        assertEquals("abishek_official", SocialFeedRepository.normalizeUsername("@Abishek__Official!"))
        assertEquals("nexora_runner", SocialFeedRepository.normalizeUsername("  Nexora Runner  "))

        assertFalse(SocialFeedRepository.shouldAutoPromote(0))
        assertFalse(SocialFeedRepository.shouldAutoPromote(99))
        assertTrue(SocialFeedRepository.shouldAutoPromote(100))
        assertTrue(SocialFeedRepository.shouldAutoPromote(425))
    }
}
