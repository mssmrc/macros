package io.github.mssmrc.macros.dados.ia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max

/** Fotos para a IA. Ficam so na pasta temporaria do app e sao apagadas depois de lidas. */
object Fotos {
    private const val LADO = 1280

    private fun pasta(contexto: Context) = File(contexto.cacheDir, "fotos").apply { mkdirs() }

    /** Endereco para a camera gravar uma foto nova. */
    fun nova(contexto: Context): Uri {
        apagar(contexto)
        return FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", File(pasta(contexto), "foto-${System.currentTimeMillis()}.jpg"))
    }

    fun apagar(contexto: Context) { pasta(contexto).listFiles()?.forEach { it.delete() } }

    /** Reduz, acerta a rotacao e devolve em base64. Os dados escondidos da foto (local, data) ficam de fora. */
    suspend fun preparar(contexto: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        fun abrir() = contexto.contentResolver.openInputStream(uri) ?: throw IOException("Foto indisponivel")
        val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        abrir().use { BitmapFactory.decodeStream(it, null, medida) }
        val maior = max(medida.outWidth, medida.outHeight)
        if (maior <= 0) throw IOException("Arquivo nao e uma foto")
        val lida = abrir().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = max(1, maior / LADO) }) } ?: throw IOException("Foto ilegivel")
        val giro = abrir().use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
        }
        val escala = (LADO.toFloat() / max(lida.width, lida.height)).coerceAtMost(1f)
        val pronta = Bitmap.createBitmap(lida, 0, 0, lida.width, lida.height, Matrix().apply { postScale(escala, escala); postRotate(giro) }, true)
        val saida = ByteArrayOutputStream()
        pronta.compress(Bitmap.CompressFormat.JPEG, 82, saida)
        Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
    }
}
