package com.fernandocorreia.khepri.feature.planimport.ui.source

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TakeGrantedPictureTest {
    @Test
    fun `the camera app is told where to write and allowed to`() {
        val uri = Uri.parse("content://app.captures/capture-1.jpg")
        val intent = TakeGrantedPicture().createIntent(ApplicationProvider.getApplicationContext<Context>(), uri)
        assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, intent.action)
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
        assertTrue(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
    }
}
