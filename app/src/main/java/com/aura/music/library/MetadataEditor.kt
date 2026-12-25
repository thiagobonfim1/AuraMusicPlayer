package com.aura.music.library

import android.content.Context
import android.content.ContentValues
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.provider.OpenableColumns
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import org.jaudiotagger.tag.images.AndroidArtwork

/** Resultado da edição de tags, incluindo a autorização exigida pelo Android. */
sealed class MetadataEditResult {
    data object Updated : MetadataEditResult()
    data class RequiresApproval(val intentSender: IntentSender) : MetadataEditResult()
    data class Failed(val reason: String) : MetadataEditResult()
}

/**
 * Edita as tags gravadas dentro do arquivo de áudio (ID3 em MP3, Vorbis Comments
 * em FLAC/OGG e atoms em MP4/M4A). O arquivo é copiado para cache antes da edição
 * e só é devolvido ao Uri original após o commit bem-sucedido.
 */
class MetadataEditor(private val context: Context) {
    fun updateLibraryMetadata(
        uri: Uri,
        title: String,
        artist: String,
        album: String,
        year: Int,
        approvalGranted: Boolean = false,
        genre: String = "",
        trackNumber: String = "",
        discNumber: String = "",
        composer: String = "",
        comment: String = "",
        lyrics: String = "",
        artworkUri: Uri? = null
    ): MetadataEditResult {
        if (title.isBlank() || artist.isBlank() || album.isBlank()) {
            return MetadataEditResult.Failed("Título, artista e álbum são obrigatórios.")
        }
        if (Build.VERSION.SDK_INT >= 30 && !approvalGranted) {
            return runCatching {
                val request = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                MetadataEditResult.RequiresApproval(request.intentSender)
            }.getOrElse { MetadataEditResult.Failed(it.message ?: "Não foi possível solicitar autorização para editar o arquivo.") }
        }

        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val extension = displayName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.matches(Regex("[a-z0-9]{2,5}")) }
            ?: when {
                mime.contains("flac") -> "flac"
                mime.contains("mp4") || mime.contains("m4a") -> "m4a"
                mime.contains("ogg") -> "ogg"
                mime.contains("wav") -> "wav"
                mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                else -> "mp3"
            }
        val temp = File.createTempFile("aura-tags-", ".$extension", context.cacheDir)
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return MetadataEditResult.Failed("Não foi possível abrir o arquivo de áudio.")
            input.use { source -> temp.outputStream().use { target -> source.copyTo(target) } }

            val audioFile = AudioFileIO.read(temp)
            val tag: Tag = audioFile.getTagOrCreateAndSetDefault()
            // Campos centrais são obrigatórios nos formatos suportados.
            tag.setField(FieldKey.TITLE, title.trim())
            tag.setField(FieldKey.ARTIST, artist.trim())
            tag.setField(FieldKey.ALBUM, album.trim())
            // Alguns formatos não implementam todos os campos opcionais; isso não
            // deve impedir a gravação dos demais metadados.
            if (year > 0) putIfSupported(tag, FieldKey.YEAR, year.toString())
            putIfSupported(tag, FieldKey.GENRE, genre)
            putIfSupported(tag, FieldKey.TRACK, trackNumber)
            putIfSupported(tag, FieldKey.DISC_NO, discNumber)
            putIfSupported(tag, FieldKey.COMPOSER, composer)
            putIfSupported(tag, FieldKey.COMMENT, comment)
            putIfSupported(tag, FieldKey.LYRICS, lyrics)
            // A imagem é incorporada ao arquivo (APIC/FLAC picture/MP4 cover),
            // usando AndroidArtwork para não depender de javax.imageio no Android.
            artworkUri?.let { imageUri ->
                val imageBytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                    ?: throw IllegalArgumentException("Não foi possível ler a imagem selecionada.")
                if (imageBytes.isEmpty() || imageBytes.size > 15 * 1024 * 1024) {
                    throw IllegalArgumentException("A capa deve ter até 15 MB e conter uma imagem válida.")
                }
                val artwork = AndroidArtwork().apply {
                    setBinaryData(imageBytes)
                    setMimeType(context.contentResolver.getType(imageUri) ?: "image/jpeg")
                    setDescription("Front Cover")
                    setPictureType(3)
                }
                runCatching { tag.deleteArtworkField() }
                tag.setField(artwork)
            }
            audioFile.commit()

            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: return MetadataEditResult.Failed("O Android não permitiu gravar o arquivo. Verifique a autorização.")
            output.use { sink -> temp.inputStream().use { source -> source.copyTo(sink) } }
            // Sincroniza os campos do índice Android para que listas e buscas reflitam as tags novas.
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.TITLE, title.trim())
                    put(MediaStore.Audio.Media.ARTIST, artist.trim())
                    put(MediaStore.Audio.Media.ALBUM, album.trim())
                    if (Build.VERSION.SDK_INT >= 29 && year > 0) put(MediaStore.Audio.Media.YEAR, year)
                }
                context.contentResolver.update(uri, values, null, null)
            }
            MetadataEditResult.Updated
        } catch (security: RecoverableSecurityException) {
            MetadataEditResult.RequiresApproval(security.userAction.actionIntent.intentSender)
        } catch (security: SecurityException) {
            MetadataEditResult.Failed("Sem autorização para gravar as tags neste arquivo.")
        } catch (error: Exception) {
            val detail = error.message?.takeIf { it.isNotBlank() }
            MetadataEditResult.Failed(detail?.let { "Não foi possível editar as tags: $it" }
                ?: "Formato não suportado ou arquivo protegido contra gravação.")
        } finally {
            temp.delete()
        }
    }

    private fun putIfSupported(tag: org.jaudiotagger.tag.Tag, key: FieldKey, value: String) {
        // Campo opcional vazio significa manter a tag existente, evitando apagar dados
        // que ainda não são exibidos no formulário. Chaves não implementadas pelo
        // formato são ignoradas sem abortar a gravação das demais.
        if (value.isNotBlank()) runCatching { tag.setField(key, value.trim()) }
    }
}
