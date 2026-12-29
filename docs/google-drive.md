# Login com Google e backup no Drive

O app usa a conta Google só para guardar backup na pasta escondida dele no Drive da pessoa (`appDataFolder`, permissão `drive.appdata`). Não há servidor nem chave no código: o Google reconhece o app pelo **nome do pacote** e pela **assinatura** do APK.

Quem fizer a própria versão do app precisa mudar o `applicationId` e criar o próprio cadastro no Google Cloud.

## Cadastro no Google Cloud

1. Crie um projeto em https://console.cloud.google.com/projectcreate.
2. Ative a [Google Drive API](https://console.cloud.google.com/apis/library/drive.googleapis.com).
3. Configure o [Google Auth Platform](https://console.cloud.google.com/auth/overview): nome do app, e-mail de contato e público **Externo**. "Pessoal" aceita só a conta de quem criou e não pode ser trocado depois.
4. Em [Clientes](https://console.cloud.google.com/auth/clients), crie um cliente **Android** com o pacote e o SHA-1 da chave:
   ```
   keytool -list -v -keystore macros.jks -alias macros
   ```
   A versão de debug tem outro pacote (`.debug`) e outra chave. Para testar o login nela, crie um segundo cliente.
5. No modo de teste, só entram os e-mails da lista de usuários de teste, e o acesso cai a cada 7 dias.
6. Para liberar a todos, preencha em [Marca](https://console.cloud.google.com/auth/branding) a página inicial e a política de privacidade ([PRIVACIDADE.md](../PRIVACIDADE.md), em endereço público) e clique em **Publicar app** em [Público](https://console.cloud.google.com/auth/audience).

Se o app for para a Google Play, ela assina com outra chave: crie mais um cliente Android com o SHA-1 que aparece na Play Console.

## Como funciona no código

| Arquivo (`dados/drive/`) | Papel |
|---|---|
| `ContaGoogle.kt` | Entrada com o Google e passe de acesso, que dura uma hora |
| `DriveCliente.kt` | Chamadas à API do Drive |
| `BackupDrive.kt` | Regras: ligar, copiar, restaurar, sair, limpar cópias antigas |
| `BackupDiario.kt` | Cópia diária pelo WorkManager |

- Guarda as 10 últimas cópias de cada celular e nunca apaga as de outro aparelho.
- Sem cadastro feito, não cria cópia, para não esconder um backup bom atrás de um vazio.
- Se o acesso cair, só o backup para. O app avisa uma vez e mostra "Entrar de novo" em Perfil.
- Chaves de IA, quando existirem, ficam fora do backup.

Os testes (`DriveTest`) usam um Google de mentira. Entrar de verdade só dá para testar num celular.
