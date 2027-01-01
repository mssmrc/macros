package io.github.mssmrc.macros.dados.ia

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Guarda segredos da pessoa. Separado para os testes. */
interface Cofre {
    fun trancar(texto: String): String
    /** Nulo se o segredo foi trancado em outro celular ou se a chave do sistema se perdeu. */
    fun abrir(trancado: String): String?
}

/** AES-GCM com uma chave do Android Keystore, que nao sai do aparelho. */
object CofreAndroid : Cofre {
    private const val ARMAZEM = "AndroidKeyStore"
    private const val APELIDO = "macros-chaves-ia"
    private const val CIFRA = "AES/GCM/NoPadding"
    private const val TAMANHO_IV = 12

    override fun trancar(texto: String): String {
        val cifra = Cipher.getInstance(CIFRA).apply { init(Cipher.ENCRYPT_MODE, chave() ?: criar()) }
        return Base64.encodeToString(cifra.iv + cifra.doFinal(texto.toByteArray()), Base64.NO_WRAP)
    }

    override fun abrir(trancado: String): String? = try {
        val dados = Base64.decode(trancado, Base64.NO_WRAP)
        val chave = chave()
        if (chave == null || dados.size <= TAMANHO_IV) null else Cipher.getInstance(CIFRA).run {
            init(Cipher.DECRYPT_MODE, chave, GCMParameterSpec(128, dados, 0, TAMANHO_IV))
            doFinal(dados, TAMANHO_IV, dados.size - TAMANHO_IV).toString(Charsets.UTF_8)
        }
    } catch (_: GeneralSecurityException) { null } catch (_: IllegalArgumentException) { null }

    private fun chave() = KeyStore.getInstance(ARMAZEM).run { load(null); getKey(APELIDO, null) as SecretKey? }

    private fun criar(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ARMAZEM).run {
        init(
            KeyGenParameterSpec.Builder(APELIDO, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
        )
        generateKey()
    }
}
