package com.aivideostudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeExportSizingTest {
    @Test fun blankTargetDoesNotRequestBitrate() {
        assertNull(NativeExportSizing.requestedVideoBitrate(0.0, 10_000L, false))
    }

    @Test fun bitrateReservesAudioAndContainerOverhead() {
        assertEquals(7_072_000, NativeExportSizing.requestedVideoBitrate(10.0, 10_000L, false))
    }

    @Test fun mutingAllocatesAudioBudgetToVideo() {
        assertEquals(7_200_000, NativeExportSizing.requestedVideoBitrate(10.0, 10_000L, true))
    }

    @Test fun bitrateIsClampedToPracticalEncoderRange() {
        assertEquals(150_000, NativeExportSizing.requestedVideoBitrate(1.0, 40_000L, false))
        assertEquals(20_000_000, NativeExportSizing.requestedVideoBitrate(500.0, 1_000L, true))
    }

    @Test fun outputDimensionsStayEvenAndPreserveOrientation() {
        assertEquals(720 to 406, NativeExportSizing.outputDimensions(720, 1920, 1080))
        assertEquals(720 to 1280, NativeExportSizing.outputDimensions(720, 1080, 1920))
    }

    @Test fun invalidDimensionsAndTargetsAreRejected() {
        assertTrue(runCatching { NativeExportSizing.outputDimensions(200, 1920, 1080) }.isFailure)
        assertTrue(runCatching { NativeExportSizing.requestedVideoBitrate(0.5, 1000, false) }.isFailure)
    }
}
