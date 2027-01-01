package io.github.mssmrc.macros.ui.alimentos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.mssmrc.macros.Dependencias
import io.github.mssmrc.macros.nucleo.alimento.Alimento
import io.github.mssmrc.macros.nucleo.alimento.Texto
import io.github.mssmrc.macros.nucleo.diario.PratoFavorito
import io.github.mssmrc.macros.nucleo.receita.Receita
import io.github.mssmrc.macros.ui.Formato
import io.github.mssmrc.macros.ui.comoEstado
import io.github.mssmrc.macros.ui.componentes.*
import io.github.mssmrc.macros.ui.leitura.CadastroAlimento
import io.github.mssmrc.macros.ui.modelo
import kotlinx.coroutines.launch

class AlimentosModelo(private val dep: Dependencias) : ViewModel() {
    val meus = dep.alimentos.meus.comoEstado(this, emptyList())
    val pratos = dep.diario.pratos.comoEstado(this, emptyList())

    val receitas = dep.alimentos.receitas.comoEstado(this, emptyList())

    fun salvar(a: Alimento) { viewModelScope.launch { dep.alimentos.salvar(if (a.id.isEmpty()) a.copy(id = dep.alimentos.novoId()) else a) } }
    fun apagar(a: Alimento) { viewModelScope.launch { dep.alimentos.apagar(a.id) } }
    fun apagar(r: Receita) { viewModelScope.launch { dep.alimentos.apagarReceita(r.id) } }
    fun apagar(p: PratoFavorito) { viewModelScope.launch { dep.diario.apagarPrato(p.id) } }
}

@Composable
fun AlimentosTela(aoAbrirReceita: (Long) -> Unit, aoConectarIA: () -> Unit) {
    val modelo = modelo { dep, _ -> AlimentosModelo(dep) }
    val meus by modelo.meus.collectAsStateWithLifecycle()
    val pratos by modelo.pratos.collectAsStateWithLifecycle()
    val receitas by modelo.receitas.collectAsStateWithLifecycle()
    AlimentosConteudo(meus, pratos, receitas, modelo::salvar, modelo::apagar, modelo::apagar, modelo::apagar, aoAbrirReceita, aoConectarIA)
}

@Composable
fun AlimentosConteudo(
    meus: List<Alimento>, pratos: List<PratoFavorito>, receitas: List<Receita>, aoSalvar: (Alimento) -> Unit, aoApagarAlimento: (Alimento) -> Unit,
    aoApagarPrato: (PratoFavorito) -> Unit, aoApagarReceita: (Receita) -> Unit, aoAbrirReceita: (Long) -> Unit, aoConectarIA: () -> Unit,
) {
    var apagarReceita by remember { mutableStateOf<Receita?>(null) }
    var editando by remember { mutableStateOf<Alimento?>(null) }
    var criando by remember { mutableStateOf(false) }
    var apagarAlimento by remember { mutableStateOf<Alimento?>(null) }
    var apagarPrato by remember { mutableStateOf<PratoFavorito?>(null) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Cabecalho { BarraTitulo("Alimentos") }
        Secao("Pratos favoritos") {
            if (pratos.isEmpty()) TextoSuave("Monte um prato em Registrar comida e toque em “Salvar como prato favorito”.")
            else Cartao {
                pratos.forEachIndexed { i, p ->
                    Linha(p.nome, detalhe = "${Formato.inteiro(p.nutrientes.kcal)} kcal: ${p.itens.joinToString(", ") { it.nome.substringBefore(',') }}", divisor = i < pratos.lastIndex) {
                        BotaoIcone(Icones.Lixeira, "Apagar ${p.nome}", { apagarPrato = p })
                    }
                }
            }
        }
        Secao("Minhas receitas") {
            if (receitas.isEmpty()) TextoSuave("Junte os ingredientes, diga quantas porções rende e registre por porção.")
            else Cartao {
                receitas.forEachIndexed { i, r ->
                    Linha(r.nome, detalhe = "${Formato.inteiro(r.porPorcao.kcal)} kcal por porção, rende ${Texto.numero(r.porcoes)}", aoTocar = { aoAbrirReceita(r.id) }, divisor = i < receitas.lastIndex) {
                        BotaoIcone(Icones.Lixeira, "Apagar ${r.nome}", { apagarReceita = r })
                    }
                }
            }
            BotaoContorno("Criar receita", { aoAbrirReceita(0) }, Modifier.fillMaxWidth().padding(top = 14.dp), Icones.Mais)
        }
        Secao("Meus alimentos") {
            if (meus.isEmpty()) TextoSuave("Aqui ficam os alimentos que você cadastrar, copiando os números do rótulo.")
            else Cartao {
                meus.forEachIndexed { i, a ->
                    Linha(a.nome, detalhe = "${Formato.inteiro(a.porCem.kcal)} kcal em 100 ${a.medidaBase.nome}", aoTocar = { editando = a }, divisor = i < meus.lastIndex) {
                        BotaoIcone(Icones.Lixeira, "Apagar ${a.nome}", { apagarAlimento = a })
                    }
                }
            }
            BotaoContorno("Cadastrar alimento", { criando = true }, Modifier.fillMaxWidth().padding(top = 14.dp), Icones.Mais)
        }
    }
    if (criando) CadastroAlimento(null, "", aoSalvar, aoConectarIA, { criando = false }, textoSalvar = "Salvar")
    editando?.let { a -> CadastroAlimento(a, "", aoSalvar, aoConectarIA, { editando = null }, textoSalvar = "Salvar") }
    apagarReceita?.let { r -> Confirmacao("Apagar ${r.nome}?", "As refeições já registradas não mudam.", "Apagar", { aoApagarReceita(r) }) { apagarReceita = null } }
    apagarAlimento?.let { a -> Confirmacao("Apagar ${a.nome}?", "O que você já registrou com ele continua no histórico.", "Apagar", { aoApagarAlimento(a) }) { apagarAlimento = null } }
    apagarPrato?.let { p -> Confirmacao("Apagar ${p.nome}?", "As refeições já registradas não mudam.", "Apagar", { aoApagarPrato(p) }) { apagarPrato = null } }
}
