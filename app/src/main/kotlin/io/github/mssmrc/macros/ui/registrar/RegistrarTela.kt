package io.github.mssmrc.macros.ui.registrar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.dados.RefeicaoFeita
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Porcao
import io.github.mssmrc.macros.nucleo.alimento.somar
import io.github.mssmrc.macros.nucleo.diario.ItemComida
import io.github.mssmrc.macros.nucleo.diario.Refeicao
import io.github.mssmrc.macros.nucleo.ia.ComidaPorIA
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.leitura.CadastroAlimento
import io.github.mssmrc.macros.ui.leitura.FolhaCodigo
import io.github.mssmrc.macros.ui.leitura.FolhaComida
import io.github.mssmrc.macros.ui.leitura.Leitura
import io.github.mssmrc.macros.ui.leitura.lembrarLeitorDeCodigo
import io.github.mssmrc.macros.ui.leitura.lembrarVoz
import io.github.mssmrc.macros.ui.modelo
import io.github.mssmrc.macros.ui.tema.Tema
import java.time.LocalDate

@Composable
fun RegistrarTela(dia: LocalDate, refeicaoId: Long, editar: Boolean, aoConectarIA: () -> Unit, receitaId: Long? = null, aoSair: () -> Unit) {
    val modelo = modelo { dep, memoria -> RegistrarModelo(dep, memoria, dia, refeicaoId, editar, receitaId) }
    val ehReceita = receitaId != null
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val consulta by modelo.consulta.collectAsStateWithLifecycle()
    val resultado by modelo.resultado.collectAsStateWithLifecycle()
    val frequentes by modelo.frequentes.collectAsStateWithLifecycle()
    val recentes by modelo.recentes.collectAsStateWithLifecycle()
    var folha by rememberSaveable { mutableStateOf<String?>(null) }

    // Produto lido pelo codigo de barras ou pelo rotulo, esperando a pessoa conferir.
    var produto by remember { mutableStateOf<Leitura.Produto?>(null) }
    var codigo by rememberSaveable { mutableStateOf<String?>(null) }
    val lerCodigo = lembrarLeitorDeCodigo { codigo = it; folha = "codigo" }
    val falar = lembrarVoz(modelo::digitar)

    BackHandler(estado.prato.isNotEmpty() && !editar) { folha = "sair" }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        Cabecalho {
            BarraTitulo(
                if (ehReceita) (if (receitaId == 0L) "Nova receita" else "Editar receita") else if (editar) "Editar ${estado.refeicao?.nome?.lowercase().orEmpty()}" else "Registrar comida",
                aoVoltar = { if (estado.prato.isNotEmpty() && !editar) folha = "sair" else aoSair() },
            )
            if (!editar && !ehReceita) Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                estado.refeicoes.forEach { r ->
                    val marcada = r.id == estado.refeicaoId
                    val aparecer = remember { BringIntoViewRequester() }
                    LaunchedEffect(marcada) { if (marcada) aparecer.bringIntoView() }
                    Etiqueta(r.nome, { modelo.escolherRefeicao(r.id) }, Modifier.bringIntoViewRequester(aparecer), marcada = marcada, sobreCabecalho = true)
                }
            }
            CampoBusca(consulta, modelo::digitar, falar, abrirTeclado = !editar && (receitaId ?: 0L) == 0L)
            if (consulta.isBlank()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!ehReceita) BotaoCabecalho("Foto", { folha = "foto" }, icone = Icones.Camera, leitura = "Registrar por foto")
                BotaoCabecalho("Contar", { folha = "texto" }, icone = Icones.Lapis, leitura = "Contar o que comeu, por texto ou voz")
                BotaoCabecalho("Código", lerCodigo, icone = Icones.Codigo, leitura = "Ler código de barras")
            }
        }
        if (consulta.isNotBlank()) {
            ListaResultados(resultado, Modifier.weight(1f), modelo::adicionar, modelo::adicionarVarios) { folha = "novo" }
        } else {
            LazyColumn(Modifier.weight(1f)) {
                item { PratoEmMontagem(estado, modelo::abrir, modelo::tirar, modelo::mudarPorcao) { folha = "favorito" } }
                item { Atalhos(frequentes.filter { f -> estado.prato.none { it.item.alimentoId == f.id } }, recentes.isNotEmpty() && !ehReceita, modelo::adicionarAlimento) { folha = "repetir" } }
            }
            if (estado.prato.isNotEmpty() || editar) Rodape(estado, if (ehReceita) "Continuar" else "Salvar") { if (ehReceita) folha = "receita" else modelo.salvar(aoSair) }
        }
    }

    when (folha) {
        "novo" -> CadastroAlimento(null, resultado.nomeDigitado, modelo::criarAlimento, aoConectarIA, { folha = null })
        "foto", "texto" -> FolhaComida(folha == "foto", { folha = null; modelo.adicionarVarios(it) }, aoConectarIA) { folha = null }
        "codigo" -> FolhaCodigo(codigo, { lido -> folha = null; codigo = null; if (lido.salvo) modelo.adicionarAlimento(lido.alimento) else produto = lido }, lerCodigo) { folha = null; codigo = null }
        "receita" -> FolhaReceita(estado.receita, estado.prato.map { it.item }.filter { it.porcao.gramas > 0 }, { modelo.salvarReceita(it, aoSair) }) { folha = null }
        "repetir" -> FolhaRepetir(recentes, estado.refeicoes, dia, { folha = null; modelo.adicionarVarios(it) }) { folha = null }
        "favorito" -> FolhaFavorito({ modelo.salvarComoFavorito(it); folha = null }) { folha = null }
        "sair" -> Confirmacao("Sair sem salvar?", "Os alimentos deste prato ainda não foram salvos.", "Sair", aoSair) { folha = null }
    }
    produto?.let { p -> CadastroAlimento(p.alimento, "", modelo::criarAlimento, aoConectarIA, { produto = null }, aviso = p.aviso, novo = true) }
}

@Composable
private fun CampoBusca(texto: String, aoDigitar: (String) -> Unit, aoFalar: () -> Unit, abrirTeclado: Boolean) {
    val foco = remember { FocusRequester() }
    val gerente = LocalFocusManager.current
    var jaAbriu by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (abrirTeclado && !jaAbriu) { foco.requestFocus(); jaAbriu = true } }
    val tinta = Color(0xFF1B1418)
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp).clip(RoundedCornerShape(26.dp)).background(Color.White).heightIn(min = 52.dp).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icones.Busca, null, tint = tinta)
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (texto.isEmpty()) Text("Digite: 2 ovos, 150 g de arroz…", color = Color(0xFF6B6167), maxLines = 1, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                texto, aoDigitar,
                Modifier.fillMaxWidth().focusRequester(foco).semantics { contentDescription = "Digite um alimento" },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = tinta),
                cursorBrush = SolidColor(tinta),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { gerente.clearFocus() }),
            )
        }
        if (texto.isNotEmpty()) androidx.compose.material3.IconButton({ aoDigitar("") }) { Icon(Icones.Fechar, "Limpar", tint = tinta) }
        else androidx.compose.material3.IconButton(aoFalar) { Icon(Icones.Microfone, "Falar o alimento", tint = tinta) }
    }
}

@Composable
private fun ListaResultados(r: ResultadoBusca, modifier: Modifier, aoEscolher: (ItemComida) -> Unit, aoEscolherPrato: (List<ItemComida>) -> Unit, aoCriar: () -> Unit) {
    LazyColumn(modifier.padding(horizontal = MargemTela)) {
        items(r.pratos, key = { "prato${it.id}" }) { p ->
            Linha(p.nome, detalhe = "Prato favorito, ${p.itens.size} itens", aoTocar = { aoEscolherPrato(p.itens) }, divisor = true) {
                Text("${Formato.inteiro(p.nutrientes.kcal)} kcal", style = MaterialTheme.typography.labelLarge)
                Icon(Icones.Mais, null)
            }
        }
        items(r.sugestoes, key = { it.alimento.id }) { s ->
            Linha(s.alimento.nome, detalhe = Formato.porcao(s.item.porcao, s.item.liquido), aoTocar = { aoEscolher(s.item) }, divisor = true) {
                Text("${Formato.inteiro(s.item.nutrientes.kcal)} kcal", style = MaterialTheme.typography.labelLarge)
                Icon(Icones.Mais, null)
            }
        }
        item {
            if (r.sugestoes.isEmpty() && r.nomeDigitado.isNotEmpty()) TextoSuave("Nenhum alimento com esse nome.", Modifier.padding(top = 20.dp))
            if (r.nomeDigitado.isNotEmpty()) BotaoContorno("Criar “${r.nomeDigitado}”", aoCriar, Modifier.fillMaxWidth().padding(vertical = 14.dp), Icones.Mais)
        }
    }
}

@Composable
private fun PratoEmMontagem(
    e: EstadoRegistrar,
    aoAbrir: (Int) -> Unit,
    aoTirar: (Int) -> Unit,
    aoMudar: (Int, Porcao) -> Unit,
    aoFavoritar: () -> Unit,
) {
    val quantos = e.prato.size
    Secao(if (quantos == 0) "Prato vazio" else if (quantos == 1) "No prato, 1 item" else "No prato, $quantos itens") {
        if (e.prato.any { ComidaPorIA.estimado(it.item) }) TextoSuave("Itens com a marca IA não estão na tabela do app: os valores são uma estimativa da IA.", Modifier.padding(bottom = 10.dp))
        if (quantos == 0) TextoSuave("Digite o primeiro alimento ou toque em um dos frequentes.")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            e.prato.forEachIndexed { i, (item, medidas) ->
                Cartao {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Ajustar porção") { aoAbrir(i) }.heightIn(min = 56.dp).padding(vertical = 8.dp)) {
                            Text(item.nome, style = MaterialTheme.typography.titleSmall)
                            TextoSuave(Formato.porcao(item.porcao, item.liquido) + if (ComidaPorIA.estimado(item)) ", IA" else "")
                        }
                        Text("${Formato.inteiro(item.nutrientes.kcal)} kcal", style = MaterialTheme.typography.labelLarge)
                        BotaoIcone(Icones.Fechar, "Tirar ${item.nome}", { aoTirar(i) })
                    }
                    if (e.aberto == i) AjustePorcao(item.porcao, medidas, { aoMudar(i, it) })
                }
            }
        }
        if (quantos >= 2) BotaoTexto("Salvar como prato favorito", aoFavoritar, icone = Icones.Estrela)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Atalhos(frequentes: List<Alimento>, temRecentes: Boolean, aoEscolher: (Alimento) -> Unit, aoRepetir: () -> Unit) {
    Column(Modifier.padding(bottom = 24.dp)) {
        if (frequentes.isNotEmpty()) Secao("Frequentes") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                frequentes.forEach { Etiqueta(it.nome, { aoEscolher(it) }) }
            }
        }
        if (temRecentes) BotaoContorno("Repetir uma refeição", aoRepetir, Modifier.fillMaxWidth().padding(horizontal = MargemTela).padding(top = 20.dp), Icones.Repetir)
    }
}

@Composable
private fun Rodape(e: EstadoRegistrar, texto: String, aoSalvar: () -> Unit) {
    HorizontalDivider(color = Tema.cores.linha)
    Row(Modifier.fillMaxWidth().padding(horizontal = MargemTela, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text("${Formato.inteiro(e.total.kcal)} kcal", style = MaterialTheme.typography.headlineSmall)
            TextoSuave("${Formato.inteiro(e.total.proteina)} g proteína, ${Formato.inteiro(e.total.carbo)} g carbo, ${Formato.inteiro(e.total.gordura)} g gordura")
        }
        BotaoPrincipal(texto, aoSalvar)
    }
}

@Composable
private fun FolhaRepetir(recentes: List<Pair<RefeicaoFeita, List<ItemComida>>>, refeicoes: List<Refeicao>, dia: LocalDate, aoEscolher: (List<ItemComida>) -> Unit, aoFechar: () -> Unit) {
    val nomes = refeicoes.associate { it.id to it.nome }
    Folha("Repetir uma refeição", aoFechar) {
        recentes.forEachIndexed { i, (feita, itens) ->
            val quando = if (feita.data == dia) "deste dia" else Formato.relativo(feita.data, LocalDate.now())
            Linha(
                "${nomes[feita.refeicaoId] ?: "Refeição"}, $quando", detalhe = itens.joinToString(", ") { it.nome.substringBefore(',') },
                aoTocar = { aoEscolher(itens) }, divisor = i < recentes.lastIndex,
            ) { Text("${Formato.inteiro(itens.map { it.nutrientes }.somar().kcal)} kcal", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun FolhaFavorito(aoSalvar: (String) -> Unit, aoFechar: () -> Unit) {
    var nome by rememberSaveable { mutableStateOf("") }
    Folha("Salvar como prato favorito", aoFechar) {
        Campo(nome, { nome = it }, "Nome do prato")
        TextoSuave("Depois, digite esse nome na busca para registrar tudo de uma vez.")
        BotaoPrincipal("Salvar prato", { aoSalvar(nome.trim()) }, Modifier.fillMaxWidth(), ativo = nome.isNotBlank())
    }
}
