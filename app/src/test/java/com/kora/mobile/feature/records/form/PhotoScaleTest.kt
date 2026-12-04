package com.kora.mobile.feature.records.form

import android.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoScaleTest {
    @Test
    fun theLongestSideNeverPassesTheLimitAndTheShapeIsKept() {
        val cases =
            listOf(
                Triple(1000, 800, 1000 to 800),
                Triple(2048, 1536, 2048 to 1536),
                Triple(4096, 3072, 2048 to 1536),
                Triple(3000, 4000, 1536 to 2048),
                Triple(12000, 3, 2048 to 1),
            )
        for ((width, height, expected) in cases) {
            assertEquals("$width x $height", expected, PhotoScale.targetSize(width, height))
        }
    }

    @Test
    fun decodeStepKeepsThePhotoAtLeastAsBigAsTheTarget() {
        val cases = listOf(1000 to 1, 2048 to 1, 4095 to 1, 4096 to 2, 8192 to 4, 16000 to 4)
        for ((side, expected) in cases) assertEquals("$side", expected, PhotoScale.sampleSize(side, side / 2))
    }

    @Test
    fun exifOrientationsMapToQuarterTurns() {
        val cases =
            mapOf(
                ExifInterface.ORIENTATION_NORMAL to 0,
                ExifInterface.ORIENTATION_ROTATE_90 to 90,
                ExifInterface.ORIENTATION_ROTATE_180 to 180,
                ExifInterface.ORIENTATION_ROTATE_270 to 270,
                ExifInterface.ORIENTATION_UNDEFINED to 0,
            )
        for ((orientation, degrees) in cases) assertEquals(degrees, PhotoScale.degrees(orientation))
    }
}
