package com.pampai.asistentemovilidad.feature.navigation

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

/** Convierte el frame de CameraX a un [Bitmap] ya rotado como lo ve el usuario. */
internal fun ImageProxy.toUprightBitmap(): Bitmap {
    val bitmap = toBitmap()
    val rotationDegrees = imageInfo.rotationDegrees
    if (rotationDegrees == 0) return bitmap

    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
