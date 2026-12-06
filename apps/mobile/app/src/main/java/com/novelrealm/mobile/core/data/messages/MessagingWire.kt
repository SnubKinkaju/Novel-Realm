package com.novelrealm.mobile.core.data.messages

import com.novelrealm.client.api.DirectConversationApi.FilterConversations
import java.lang.reflect.Type
import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import retrofit2.Converter
import retrofit2.Retrofit

/** Generated request bodies need a contextual UUID serializer. */
object MessageUuidSerializer : KSerializer<UUID> {
    override val descriptor: SerialDescriptor = String.serializer().descriptor

    override fun serialize(encoder: Encoder, value: UUID) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): UUID = UUID.fromString(decoder.decodeString())
}

object MessageFolderConverter : Converter.Factory() {
    override fun stringConverter(type: Type, annotations: Array<out Annotation>, retrofit: Retrofit): Converter<*,
        String>? =

        if (type == FilterConversations::class.java) Converter<FilterConversations, String> { it.value } else null
}
