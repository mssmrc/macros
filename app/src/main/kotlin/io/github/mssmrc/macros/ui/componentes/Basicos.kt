package io.github.mssmrc.macros.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mssmrc.macros.ui.tema.Tema

// Pecas usadas em todas as telas. Mudou aqui, mudou no app inteiro.

val MargemTela = 20.dp

/** Faixa colorida do topo. O conteudo dentro dela sai branco. */
@Composable
fun Cabecalho(modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(
            modifier.fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                .background(Tema.cores.cabecalho)
                .statusBarsPadding()
                .padding(start = MargemTela, end = MargemTela, top = 8.dp, bottom = 20.dp),
            content = conteudo,
        )
    }
}

@Composable
fun BarraTitulo(titulo: String, aoVoltar: (() -> Unit)? = null, acoes: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (aoVoltar != null) BotaoIcone(Icones.Voltar, "Voltar", aoVoltar, Modifier.offset(x = (-12).dp))
        Text(titulo, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        acoes()
    }
}

/** Tela interna com titulo, botao de voltar e conteudo rolavel. */
@Composable
fun TelaInterna(titulo: String, aoVoltar: () -> Unit, acoes: @Composable RowScope.() -> Unit = {}, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(bottom = 24.dp)) {
        Cabecalho { BarraTitulo(titulo, aoVoltar, acoes) }
        conteudo()
    }
}

@Composable
fun Secao(titulo: String, modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(start = MargemTela, end = MargemTela, top = 20.dp)) {
        Text(titulo, Modifier.padding(bottom = 10.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        conteudo()
    }
}

@Composable
fun Cartao(modifier: Modifier = Modifier, cor: Color = Tema.cores.cartao, margem: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 4.dp), conteudo: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cor).padding(margem), content = conteudo)
}

/** Linha de lista: titulo, detalhe e algo a direita. */
@Composable
fun Linha(
    titulo: String,
    modifier: Modifier = Modifier,
    detalhe: String? = null,
    aoTocar: (() -> Unit)? = null,
    divisor: Boolean = false,
    fim: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth()
            .then(if (aoTocar != null) Modifier.clickable(role = Role.Button, onClick = aoTocar) else Modifier)
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            if (detalhe != null) TextoSuave(detalhe)
        }
        fim()
    }
    if (divisor) HorizontalDivider(color = Tema.cores.linha)
}

/** Texto de uma linha que diminui para caber. Para rotulos curtos em espaco fixo (abas, colunas, opcoes). */
@Composable
fun TextoJusto(texto: String, estilo: TextStyle, modifier: Modifier = Modifier, cor: Color = Color.Unspecified) =
    Text(
        texto, modifier, color = cor, style = estilo, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = estilo.fontSize, stepSize = 0.5.sp),
    )

@Composable
fun TextoSuave(texto: String, modifier: Modifier = Modifier) =
    Text(texto, modifier, color = Tema.cores.textoSuave, style = MaterialTheme.typography.bodyMedium)

@Composable
fun BotaoIcone(icone: ImageVector, descricao: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, ativo: Boolean = true) =
    IconButton(aoTocar, modifier.size(48.dp), enabled = ativo) { Icon(icone, descricao) }

@Composable
fun BotaoPrincipal(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, ativo: Boolean = true) =
    Button(aoTocar, modifier.heightIn(min = 50.dp), enabled = ativo, contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)) {
        Text(texto, textAlign = TextAlign.Center)
    }

@Composable
fun BotaoContorno(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, icone: ImageVector? = null) =
    OutlinedButton(
        aoTocar, modifier.heightIn(min = 50.dp),
        border = androidx.compose.foundation.BorderStroke(2.dp, Tema.cores.botao),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Tema.cores.botao),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (icone != null) Icon(icone, null, Modifier.padding(end = 8.dp))
        Text(texto, textAlign = TextAlign.Center)
    }

@Composable
fun BotaoTexto(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, icone: ImageVector? = null, cor: Color = Tema.cores.botao) =
    TextButton(aoTocar, modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 4.dp), colors = ButtonDefaults.textButtonColors(contentColor = cor)) {
        if (icone != null) Icon(icone, null, Modifier.padding(end = 6.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium)
    }

/** Botao pequeno para usar sobre o cabecalho colorido. */
@Composable
fun BotaoCabecalho(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, icone: ImageVector? = null, descricao: String = texto, leitura: String? = null) {
    Row(
        modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(role = Role.Button, onClickLabel = descricao, onClick = aoTocar)
            .then(if (leitura != null) Modifier.semantics { contentDescription = leitura } else Modifier)
            .heightIn(min = 48.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icone != null) Icon(icone, null)
        Text(texto, style = MaterialTheme.typography.labelMedium)
    }
}

/** Escolha unica entre poucas opcoes, lado a lado. */
@Composable
fun <T> Segmentado(opcoes: List<Pair<T, String>>, escolhida: T?, aoEscolher: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tema.cores.cartao).padding(4.dp)) {
        opcoes.forEach { (valor, nome) ->
            val marcada = valor == escolhida
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(if (marcada) Tema.cores.botao else Color.Transparent)
                    .selectable(marcada, role = Role.RadioButton) { aoEscolher(valor) }
                    .heightIn(min = 48.dp).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                TextoJusto(nome, MaterialTheme.typography.labelMedium, cor = if (marcada) Tema.cores.noBotao else Tema.cores.texto)
            }
        }
    }
}

/** Botao arredondado de opcao. [sobreCabecalho] troca as cores para a faixa colorida. */
@Composable
fun Etiqueta(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, marcada: Boolean? = null, sobreCabecalho: Boolean = false, fundo: Color = Tema.cores.cartao) {
    val c = Tema.cores
    val (cor, corTexto) = when {
        sobreCabecalho && marcada == true -> c.destaque to c.noDestaque
        sobreCabecalho -> Color.White.copy(alpha = 0.14f) to Color.White
        marcada == true -> c.botao to c.noBotao
        else -> fundo to c.texto
    }
    Box(
        modifier.clip(RoundedCornerShape(24.dp)).background(cor)
            .then(if (marcada != null) Modifier.selectable(marcada, role = Role.RadioButton, onClick = aoTocar) else Modifier.clickable(role = Role.Button, onClick = aoTocar))
            .heightIn(min = 48.dp).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(texto, color = corTexto, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
fun Campo(
    valor: String,
    aoMudar: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    unidade: String? = null,
    numerico: Boolean = false,
    linhas: Int = 1,
    erro: String? = null,
    teclado: KeyboardOptions = if (numerico) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
    transformacao: VisualTransformation = VisualTransformation.None,
) = TextField(
    value = valor,
    onValueChange = aoMudar,
    modifier = modifier.fillMaxWidth(),
    label = { Text(rotulo, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    suffix = unidade?.let { { Text(it) } },
    supportingText = erro?.let { { Text(it) } },
    isError = erro != null,
    singleLine = linhas == 1,
    minLines = linhas,
    keyboardOptions = teclado,
    visualTransformation = transformacao,
    shape = RoundedCornerShape(18.dp),
    colors = TextFieldDefaults.colors(
        focusedContainerColor = Tema.cores.cartao, unfocusedContainerColor = Tema.cores.cartao, errorContainerColor = Tema.cores.cartao,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
    ),
)

/** Folha que sobe de baixo, com titulo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Folha(titulo: String, aoFechar: () -> Unit, conteudo: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = aoFechar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Tema.cores.fundo,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = MargemTela).padding(bottom = 20.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(titulo, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            conteudo()
        }
    }
}

@Composable
fun Confirmacao(titulo: String, texto: String, confirmar: String, aoConfirmar: () -> Unit, aoFechar: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(titulo, style = MaterialTheme.typography.titleLarge) },
        text = { Text(texto) },
        confirmButton = { BotaoTexto(confirmar, { aoFechar(); aoConfirmar() }) },
        dismissButton = { BotaoTexto("Cancelar", aoFechar) },
    )
}
