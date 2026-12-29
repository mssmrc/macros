package io.github.mssmrc.macros

import android.app.Application
import android.content.Context
import io.github.mssmrc.macros.dados.AlimentoRepositorio
import io.github.mssmrc.macros.dados.BackupRepositorio
import io.github.mssmrc.macros.dados.BancoDados
import io.github.mssmrc.macros.dados.CorrecaoRepositorio
import io.github.mssmrc.macros.dados.DiarioRepositorio
import io.github.mssmrc.macros.dados.PerfilRepositorio
import io.github.mssmrc.macros.dados.Preferencias
import io.github.mssmrc.macros.dados.armazemPreferencias
import io.github.mssmrc.macros.dados.drive.BackupDiario
import io.github.mssmrc.macros.dados.drive.BackupDrive
import io.github.mssmrc.macros.dados.drive.ContaGoogle
import io.github.mssmrc.macros.dados.drive.ContaGooglePlay
import io.github.mssmrc.macros.dados.drive.DriveCliente
import io.github.mssmrc.macros.dados.treinos.FonteTreinos
import io.github.mssmrc.macros.dados.treinos.HealthConnect
import io.github.mssmrc.macros.dados.treinos.LeituraTreinos
import io.github.mssmrc.macros.dados.treinos.TreinoRepositorio
import io.github.mssmrc.macros.dados.versao.Versoes
import io.github.mssmrc.macros.lembretes.Agendador
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate

class MacrosApp : Application() {
    val dependencias by lazy { Dependencias(this) }
}

/**
 * Cria e liga as pecas do app. Uma classe nova de dados entra aqui e chega as telas
 * pela funcao modelo() (ui/Modelo.kt).
 */
class Dependencias(
    contexto: Context,
    private val banco: BancoDados = BancoDados.abrir(contexto),
    val preferencias: Preferencias = Preferencias(contexto.armazemPreferencias),
    /** Data de hoje; troca sozinha a meia-noite com o app aberto. */
    val hoje: Flow<LocalDate> = dataDeHoje(),
    contaGoogle: ContaGoogle = ContaGooglePlay(contexto),
    clienteDrive: DriveCliente = DriveCliente(),
    fonteTreinos: FonteTreinos = HealthConnect(contexto),
) {
    val diario = DiarioRepositorio(banco)
    val alimentos = AlimentoRepositorio(banco)
    val perfil = PerfilRepositorio(banco, preferencias, hoje)
    val treinos = TreinoRepositorio(banco, perfil, preferencias, fonteTreinos) { ligado -> LeituraTreinos.agendar(contexto, ligado) }
    val correcao = CorrecaoRepositorio(perfil, diario, treinos, hoje)
    val versoes = Versoes(preferencias)
    val backup = BackupRepositorio(banco, preferencias)
    val drive = BackupDrive(contaGoogle, clienteDrive, backup, preferencias) { ligado -> BackupDiario.agendar(contexto, ligado) }
    val lembretes = Agendador(contexto, diario, preferencias)
}

private fun dataDeHoje() = flow {
    while (true) {
        emit(LocalDate.now())
        delay(30_000)
    }
}.distinctUntilChanged()
