# Manutenção

## Como o projeto se divide

| Pasta | O que tem | Depende de |
|---|---|---|
| `nucleo/` | Regras: metas, busca, porções, semana, peso, formato do backup. Kotlin puro, sem Android. | nada |
| `app/.../dados/` | Banco (Room), preferências (DataStore) e repositórios | `nucleo` |
| `app/.../ui/` | Telas (Jetpack Compose), uma pasta por tela | `dados`, `nucleo` |
| `app/.../lembretes/` | Notificações | `dados` |
| `app/.../widget/` | Widgets da tela inicial (Glance) | `dados`, `ui/tema` |
| `ferramentas/catalogo/` | Script que gera a lista de alimentos | |

Conta ou regra nova vai no `nucleo`, com teste. A tela só mostra o resultado.

Cada tela tem um `XModelo` (estado e ações), uma `XTela` (liga o modelo) e, quando ajuda, um `XConteudo` (só desenho). As peças comuns estão em `ui/componentes`. Nomes no código ficam em português sem acento; textos que a pessoa lê, com acento.

## Receitas

### Tela nova
1. Crie a pasta em `ui/` com o modelo e a tela.
2. Em `ui/Navegacao.kt`, crie a rota e inclua um `composable<Rota>`. Se for aba, inclua em `ABAS`. Se for uma opção de Dados e ajustes, inclua no enum `Ajuste` e em `AjustesTela`.
3. Passe pela tela nova no `FluxoTest`.

### Cor nova
Inclua uma linha em `ui/tema/Paleta.kt`. O `PaletaTest` avisa se algum texto ficar difícil de ler.

### Mudar uma tabela do banco
Nunca mude uma tabela sem migração: o app de quem já usa fecharia ao abrir.
1. Altere a entidade em `dados/Entidades.kt`.
2. Aumente `version` em `dados/BancoDados.kt`.
3. Tabela ou coluna nova com valor padrão: inclua `AutoMigration(4, 5)` em `autoMigrations` e o Room faz o resto. Se precisar mexer nos dados, escreva a migração em `MIGRACOES`, por exemplo:
   ```kotlin
   object : Migration(4, 5) {
       override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE registros ADD COLUMN nota TEXT")
   }
   ```
4. Compile e guarde no Git o novo arquivo de `app/schemas`.
5. Se o dado deve ir no backup, inclua o campo em `nucleo/.../backup/Backup.kt` **com valor padrão**, para os backups antigos continuarem abrindo.

### Novo destino de backup
Crie uma classe com a interface `DestinoBackup` (`gravar` e `ler`), em `dados/BackupRepositorio.kt`, e chame `backup.exportar(destino)`. O conteúdo do backup não muda. O Google Drive é um exemplo pronto: veja [google-drive.md](google-drive.md).

### Treinos
- **Outra fonte:** crie uma classe com a interface `FonteTreinos` (`dados/treinos/`) e troque em `Dependencias`. O `TreinosTest` mostra uma fonte de mentira.
- **Tipo novo:** uma linha em `TipoTreino` (núcleo) e, se o relógio informar esse tipo, uma em `HealthConnect.tipo`.
- **Nome de app novo:** uma linha em `HealthConnect.APPS`.
- **Quando lê:** ao abrir o app (`MainActivity`), de hora em hora se a pessoa permitiu (`LeituraTreinos`) e no botão "Sincronizar agora".

### IA
- **Como funciona:** a IA recebe a lista numerada de alimentos e devolve números e gramas; o app faz a conta com a tabela. As instruções e a leitura da resposta estão em `nucleo/.../ia/LeituraIA.kt`, com teste.
- **Reserva:** `Assistente.perguntar` tenta a fila `IAs.fila` na ordem. Qualquer falha da principal (chave, limite, demora, resposta sem sentido) leva à reserva. Com reserva, a principal tem 40 segundos em vez de 90. As preferências de cada uma usam o prefixo de `VagaIA`.
- **Modelo novo ou aposentado:** mude a lista `modelos` em `dados/ia/Provedores.kt`. O primeiro é o padrão. A pessoa também pode digitar outro nome na tela, então um modelo desligado não a deixa parada.
- **Outra IA:** uma linha em `ProvedorIA`, com as conversões de pedido e resposta. Inclua o caso no `IaTest`.
- Chaves de API ficam criptografadas no celular (`Cofre`) e nunca entram no Git nem no backup.

### Internet
Todo acesso passa pela interface `Rede` (`dados/rede/`), e os testes usam uma de mentira. Quem chama diz quanto tempo esperar. A Open Food Facts pede um `User-Agent` próprio e aceita poucas consultas por minuto: consulte só quando a pessoa ler um código.

### Widget novo
Siga o comentário no topo de `widget/Widgets.kt`. Passe por ele no `WidgetTest`, que desenha em `app/build/telas/widgets`. A imagem da lista de widgets do Android fica em `res/drawable-nodpi/previa_*.png`.

### Exportar
O conteúdo sai de `nucleo/.../relatorio/Relatorio.kt`. A planilha também é montada lá; o desenho do PDF fica em `dados/exportar/RelatorioPdf.kt`, e só dá para conferir em um Android de verdade.

### Medidas e lembretes
- **Ritmo:** os números estão no enum `Ritmo` (`nucleo/.../perfil/Perfil.kt`). Meta e prazo mudam juntos, porque a previsão refaz a conta da meta.
- **Parte do corpo nova:** uma linha em `ParteCorpo` (núcleo). A tela, o banco e o backup já a aceitam. Não mude os nomes existentes do enum: eles estão gravados.
- **Aviso novo:** um `ID_` negativo e um bloco em `Agendador.reagendar`, e o texto em `LembreteReceptor`. Se o toque abrir uma tela, trate o número em `ui/Navegacao.kt`.
- **Tela Progresso:** tem um gráfico, uma frase e duas linhas. Coisa nova entra em `SemanaTela`, em `MedidasTela` ou em uma linha a mais, não na tela principal. As frases estão em `ui/progresso/Textos.kt`, testadas no `TextosTest`.
- **Previsão do peso:** a conta é o `Previsor` (`nucleo/.../peso/PrevisaoPeso.kt`), e o desenho, `GraficoPeso` (`ui/progresso/GraficosDoCorpo.kt`).
- **Gordura e massa magra:** `ComposicaoCorpo` no núcleo. `CorpoRepositorio` junta os dados e guarda a resposta da pessoa.
- **Resumo da semana:** a conta está em `nucleo/.../relatorio/ResumoSemana.kt`; cartão, aviso e Progresso usam o mesmo texto (`textoResumo`).

### Atualizar bibliotecas
As versões ficam todas em `gradle/libs.versions.toml`. Troque uma por vez e rode os testes.

## Testes

```
./gradlew :nucleo:test                 # regras, em segundos
./gradlew :app:testDebugUnitTest       # banco, cores e o app inteiro
```

O `FluxoTest` usa o app do cadastro ao primeiro registro, em um celular comum e em um pequeno com letra grande. As imagens de cada passo ficam em `app/build/telas`: olhe depois de mudar o visual.

## Publicar uma versão

1. Em `app/build.gradle.kts`, aumente `versionCode` em 1 e mude `versionName`.
2. Coloque `macros.jks` e `keystore.properties` na raiz do projeto. O `.gitignore` já impede que subam.
3. Rode os testes e depois `./gradlew :app:assembleRelease`.
4. O arquivo sai em `app/build/outputs/apk/release/app-release.apk`.
5. Com a main enviada e as novidades em um arquivo de texto, rode:
   ```
   ferramentas/lancar.sh X.Y.Z app/build/outputs/apk/release/app-release.apk notas.md
   ```

O script envia o APK já assinado no ramo `lancamento` e registra a versão em `.github/lancada`, na main. A automação em `.github/workflows/lancar.yml` confere o arquivo, a assinatura e a versão e cria a etiqueta `vX.Y.Z` e o lançamento com o arquivo `macros.apk`. Para fazer à mão, crie o lançamento no GitHub com essa etiqueta e anexe o arquivo com esse nome. Não marque como pré-lançamento: o app só enxerga o lançamento mais recente (`dados/versao/Versoes.kt`).

Em até um dia, quem já usa vê o aviso na tela Hoje. O link para quem vai instalar é sempre o mesmo: `https://github.com/mssmrc/macros/releases/latest/download/macros.apk`. O aviso e o link só funcionam com o repositório público.

**Guarde a chave `macros.jks` e a senha em lugar seguro, com cópia.** Sem elas não dá para atualizar o app de quem já instalou. Nunca coloque os dois no GitHub.
