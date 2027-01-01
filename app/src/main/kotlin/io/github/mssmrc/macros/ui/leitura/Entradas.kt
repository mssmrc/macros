package io.github.mssmrc.macros.ui.leitura

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import io.github.mssmrc.macros.dados.ia.Fotos

// Camera, galeria, voz e leitor de codigo. Cada funcao devolve a acao para por em um botao.

@Composable
fun lembrarCamera(aoFotografar: (Uri) -> Unit): () -> Unit {
    val contexto = LocalContext.current
    var destino by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { deuCerto -> if (deuCerto) destino?.let { aoFotografar(Uri.parse(it)) } }
    fun abrir() {
        val uri = Fotos.nova(contexto)
        destino = uri.toString()
        try { camera.launch(uri) } catch (_: ActivityNotFoundException) { avisar(contexto, "Nenhum app de câmera encontrado.") }
    }
    // O leitor de codigo declara a permissao de camera, e por isso o Android a exige tambem aqui.
    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) abrir() else avisar(contexto, "Sem a câmera, escolha uma foto da galeria.")
    }
    return { if (ContextCompat.checkSelfPermission(contexto, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) abrir() else permissao.launch(Manifest.permission.CAMERA) }
}

@Composable
fun lembrarGaleria(aoEscolher: (Uri) -> Unit): () -> Unit {
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(aoEscolher) }
    return { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** Ditado do proprio Android. */
@Composable
fun lembrarVoz(aoOuvir: (String) -> Unit): () -> Unit {
    val contexto = LocalContext.current
    val voz = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(aoOuvir)
    }
    return {
        val pedido = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR").putExtra(RecognizerIntent.EXTRA_PROMPT, "Diga o que você comeu")
        try { voz.launch(pedido) } catch (_: ActivityNotFoundException) { avisar(contexto, "Este celular não tem ditado por voz.") }
    }
}

/** [aoLer] recebe nulo se a pessoa voltou sem ler. */
@Composable
fun lembrarLeitorDeCodigo(aoLer: (String?) -> Unit): () -> Unit {
    val leitor = rememberLauncherForActivityResult(ScanContract()) { aoLer(it.contents) }
    return {
        leitor.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.EAN_13, ScanOptions.EAN_8, ScanOptions.UPC_A)
                .setPrompt("Aponte para o código de barras").setBeepEnabled(false).setOrientationLocked(false),
        )
    }
}

private fun avisar(contexto: android.content.Context, texto: String) = Toast.makeText(contexto, texto, Toast.LENGTH_LONG).show()
