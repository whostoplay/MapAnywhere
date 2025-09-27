package org.menagerie.tilemap.ui.graphics

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ByteArraySerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

expect fun imageBitmapToEncodedByteArray(imageBitmap: ImageBitmap?): ByteArray?

expect fun encodedByteArrayToImageBitmap(byteArray: ByteArray?): ImageBitmap?


object NullableImageBitmapSerializer : KSerializer<ImageBitmap?> {
    // The descriptor indicates this is treated like a nullable byte array for serialization purposes.
    // Using .nullable on a base descriptor is a common way to signify nullability.
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("androidx.compose.ui.graphics.ImageBitmap", PrimitiveKind.STRING).nullable // Or PrimitiveKind.BYTE_ARRAY

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: ImageBitmap?) {
        // Use the expect function to convert ImageBitmap? to ByteArray?
        val byteArray = imageBitmapToEncodedByteArray(value)
        // Encode the ByteArray? using the built-in serializer for nullable ByteArrays
        encoder.encodeNullableSerializableValue(ByteArraySerializer(), byteArray)
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun deserialize(decoder: Decoder): ImageBitmap? {
        // Decode the ByteArray? using the built-in serializer for nullable ByteArrays
        val byteArray = decoder.decodeNullableSerializableValue(ByteArraySerializer())
        // Use the expect function to convert ByteArray? back to ImageBitmap?
        return encodedByteArrayToImageBitmap(byteArray)
    }
}