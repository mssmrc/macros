package io.github.mssmrc.macros.dados

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import io.github.mssmrc.macros.nucleo.backup.ArquivoBackup
import io.github.mssmrc.macros.nucleo.backup.Backup
import io.github.mssmrc.macros.nucleo.backup.BackupInvalido
import io.github.mssmrc.macros.nucleo.diario.Registro
import io.github.mssmrc.macros.nucleo.diario.RegrasRefeicao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/**
 * Lugar onde o backup e guardado: [ArquivoLocal] ou o Google Drive (drive/BackupDrive.kt).
 * Para incluir outro, crie uma classe com estas duas funcoes e use nas telas.
 */
interface DestinoBackup {
    suspend fun gravar(conteudo: String)
    suspend fun ler(): String
}

/** Arquivo escolhido pelo usuario no seletor do Android. */
class ArquivoLocal(private val contexto: Context, private val uri: Uri) : DestinoBackup {
    override suspend fun gravar(conteudo: String) = withContext(Dispatchers.IO) {
        val saida = contexto.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Não foi possível abrir o arquivo.")
        saida.use { it.write(conteudo.toByteArray()) }
    }

    override suspend fun ler(): String = withContext(Dispatchers.IO) {
        val entrada = contexto.contentResolver.openInputStream(uri) ?: throw IOException("Não foi possível abrir o arquivo.")
        entrada.use { it.readBytes().toString(Charsets.UTF_8) }
    }
}

class BackupRepositorio(private val banco: BancoDados, private val preferencias: Preferencias) {
    suspend fun exportar(destino: DestinoBackup) {
        destino.gravar(ArquivoBackup.gravar(montar()))
        preferencias.salvarUltimoBackup(LocalDate.now().toString())
    }

    /** Troca todos os dados do app pelos do backup. Se algo falhar no banco, nada muda. */
    suspend fun restaurar(origem: DestinoBackup) {
        val backup = ArquivoBackup.ler(origem.ler())
        conferir(backup)
        banco.withTransaction {
            banco.registros().limpar()
            banco.refeicoes().limpar()
            banco.pesagens().limpar()
            banco.meusAlimentos().limpar()
            banco.pratos().limpar()
            banco.treinos().limpar()
            banco.agua().limpar()
            banco.medidas().limpar()
            banco.receitas().limpar()
            banco.refeicoes().inserir(backup.refeicoes.map { it.paraEntidade() })
            banco.registros().inserir(backup.registros.map { r -> r.item.paraEntidade(r.data, r.refeicaoId, r.id) })
            banco.pesagens().inserir(backup.pesagens.map { PesagemEntidade(it.data, it.kg) })
            banco.meusAlimentos().inserir(backup.meusAlimentos.map { it.paraEntidade() })
            banco.pratos().inserir(backup.pratosFavoritos.map { PratoFavoritoEntidade(it.id, it.nome, it.itens) })
            banco.treinos().inserir(backup.treinos.map { it.paraEntidade() })
            banco.agua().inserir(backup.agua.map { CopoEntidade(it.id, it.data, it.ml) })
            banco.medidas().inserir(backup.todasAsMedidas.map { MedidaEntidade(it.data, it.parte, it.cm) })
            banco.receitas().inserir(backup.receitas.map { it.paraEntidade() })
        }
        preferencias.importar(backup.perfil, backup.preferencias)
    }

    private fun conferir(b: Backup) {
        val ids = b.refeicoes.map { it.id }.toSet()
        val valido = b.refeicoes.count { !it.arquivada } >= RegrasRefeicao.MINIMO &&
            ids.size == b.refeicoes.size && b.registros.all { it.refeicaoId in ids }
        if (!valido) throw BackupInvalido("O arquivo de backup está incompleto ou danificado.")
    }

    private suspend fun montar() = Backup(
        criadoEm = Instant.now().toString(),
        perfil = preferencias.perfil.first(),
        refeicoes = banco.refeicoes().listar().map { it.paraNucleo() },
        registros = banco.registros().listar().map { Registro(it.id, it.data, it.refeicaoId, it.paraItem()) },
        pesagens = banco.pesagens().listar().map { it.paraNucleo() },
        meusAlimentos = banco.meusAlimentos().listar().map { it.paraNucleo() },
        pratosFavoritos = banco.pratos().listar().map { it.paraNucleo() },
        treinos = banco.treinos().listar().map { it.paraNucleo() },
        agua = banco.agua().listar().map { it.paraNucleo() },
        receitas = banco.receitas().listar().map { it.paraNucleo() },
        medidas = banco.medidas().listar().map { it.paraNucleo() },
        preferencias = preferencias.exportar(),
    )
}
