package io.github.mssmrc.macros.ui.leitura

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.dados.ia.IAs
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.registrar.FormularioAlimento
import io.github.mssmrc.macros.ui.tema.Tema

/** Comida por foto, com observacoes, ou so por texto digitado ou ditado. */
@Composable
fun FolhaComida(comFoto: Boolean, aoUsar: (List<ItemComida>) -> Unit, aoConectarIA: () -> Unit, aoFechar: () -> Unit) {
    val modelo = modelo { dep, _ -> LeituraModelo(dep) }
    val e by modelo.estado.collectAsStateWithLifecycle()
    val ia by modelo.ia.collectAsStateWithLifecycle()
    var texto by rememberSaveable { mutableStateOf("") }
    fun fechar() { modelo.usada(); aoFechar() }
    LaunchedEffect(e.pronta) { (e.pronta as? Leitura.Comida)?.let { modelo.usada(); aoUsar(it.itens) } }

    Folha(if (comFoto) "Registrar por foto" else "Contar o que comeu", ::fechar) {
        if (!ia.ligada) { PedirIA { fechar(); aoConectarIA() }; return@Folha }
        if (comFoto) EscolhaDaFoto(e, modelo)
        val falar = lembrarVoz { texto = if (texto.isBlank()) it else "$texto, $it" }
        Campo(texto, { texto = it }, if (comFoto) "Observações, se quiser" else "O que você comeu?", linhas = 3)
        TextoSuave(if (comFoto) "Ajuda dizer o que a foto não mostra: tamanho do prato, óleo, recheio." else "Exemplo: dois ovos mexidos, um pão francês com manteiga e um café com leite.")
        BotaoTexto("Falar", falar, icone = Icones.Microfone)
        Andamento(e)
        BotaoPrincipal("Reconhecer", { modelo.reconhecerComida(texto) }, Modifier.fillMaxWidth(), ativo = !e.ocupado && (if (comFoto) e.foto != null else texto.isNotBlank()))
        TextoSuave("${if (comFoto) "A foto e as observações vão" else "O texto vai"} para o ${destino(ia)}")
    }
}

/** Codigo digitado, para quando a camera nao consegue ler, e o andamento da busca. */
@Composable
fun FolhaCodigo(codigoLido: String?, aoAchar: (Leitura.Produto) -> Unit, aoLerDeNovo: () -> Unit, aoFechar: () -> Unit) {
    val modelo = modelo { dep, _ -> LeituraModelo(dep) }
    val e by modelo.estado.collectAsStateWithLifecycle()
    var codigo by rememberSaveable(codigoLido) { mutableStateOf(codigoLido.orEmpty()) }
    LaunchedEffect(codigoLido) { if (codigoLido != null) modelo.buscarCodigo(codigoLido) }
    LaunchedEffect(e.pronta) { (e.pronta as? Leitura.Produto)?.let { modelo.usada(); aoAchar(it) } }
    Folha("Código de barras", { modelo.usada(); aoFechar() }) {
        Campo(codigo, { codigo = it.filter(Char::isDigit).take(13) }, "Números do código", numerico = true)
        Andamento(e)
        BotaoPrincipal("Procurar", { modelo.buscarCodigo(codigo) }, Modifier.fillMaxWidth(), ativo = !e.ocupado && codigo.isNotBlank())
        BotaoTexto("Ler com a câmera", aoLerDeNovo, icone = Icones.Camera)
        TextoSuave("A busca usa a Open Food Facts, uma base aberta. Só o código é enviado.")
    }
}

/** Formulario de alimento com a opcao de preencher pela foto do rotulo. */
@Composable
fun CadastroAlimento(
    inicial: Alimento?, nomeInicial: String, aoSalvar: (Alimento) -> Unit, aoConectarIA: () -> Unit, aoFechar: () -> Unit,
    textoSalvar: String = "Salvar e usar", aviso: String? = null, novo: Boolean = inicial == null,
) {
    val modelo = modelo { dep, _ -> LeituraModelo(dep) }
    val e by modelo.estado.collectAsStateWithLifecycle()
    val ia by modelo.ia.collectAsStateWithLifecycle()
    var lendo by rememberSaveable { mutableStateOf(false) }
    var lido by remember { mutableStateOf<Leitura.Produto?>(null) }
    val atual = lido?.alimento ?: inicial
    LaunchedEffect(e.pronta) { (e.pronta as? Leitura.Produto)?.let { modelo.usada(); lido = it; lendo = false } }

    if (lendo) Folha("Ler o rótulo", { modelo.usada(); lendo = false }) {
        if (!ia.ligada) { PedirIA { modelo.usada(); aoFechar(); aoConectarIA() }; return@Folha }
        EscolhaDaFoto(e, modelo)
        TextoSuave("Mostre a tabela nutricional inteira, de perto e sem reflexo.")
        Andamento(e)
        BotaoPrincipal("Ler a tabela", { modelo.lerRotulo(atual) }, Modifier.fillMaxWidth(), ativo = !e.ocupado && e.foto != null)
        TextoSuave("A foto vai para o ${destino(ia)}")
    } else key(lido) {
        FormularioAlimento(atual, nomeInicial, aoSalvar, textoSalvar, lido?.aviso ?: aviso, novo, aoLerRotulo = { lendo = true }, aoFechar = aoFechar)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EscolhaDaFoto(e: EstadoLeitura, modelo: LeituraModelo) {
    val contexto = LocalContext.current
    val camera = lembrarCamera { modelo.fotografada(contexto, it) }
    val galeria = lembrarGaleria { modelo.fotografada(contexto, it) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        e.foto?.let { foto ->
            val imagem = remember(foto) { Base64.decode(foto, Base64.NO_WRAP).let { BitmapFactory.decodeByteArray(it, 0, it.size, BitmapFactory.Options().apply { inSampleSize = 2 }) }?.asImageBitmap() }
            if (imagem != null) Image(imagem, "Foto escolhida", Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoContorno(if (e.foto == null) "Tirar foto" else "Tirar outra", camera, icone = Icones.Camera)
            BotaoContorno("Galeria", galeria)
        }
    }
}

/** Quem recebe os dados, com a reserva, para a pessoa saber antes de enviar. */
private fun destino(ia: IAs): String {
    val primeira = ia.fila.first().provedor
    val reserva = ia.fila.getOrNull(1)?.provedor ?: return "${primeira.nome}, com a sua chave."
    return "${primeira.nome}, com a sua chave. Se não houver resposta, vai para ${if (reserva == primeira) "a sua reserva no mesmo serviço" else "o ${reserva.nome}"}."
}

@Composable
private fun Andamento(e: EstadoLeitura) {
    if (e.ocupado) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Tema.cores.botao, trackColor = Tema.cores.linha)
    e.andamento?.let { TextoSuave(it) }
    e.erro?.let { Text(it, color = Tema.cores.erro) }
}

@Composable
private fun PedirIA(aoConectar: () -> Unit) {
    Text("Para isso, o app usa uma IA com uma chave sua. A do Gemini, do Google, é gratuita e leva uns 2 minutos para criar.")
    BotaoPrincipal("Conectar uma IA", aoConectar, Modifier.fillMaxWidth())
}
