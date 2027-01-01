# Política de privacidade do Macros

Atualizada em 1º de janeiro de 2027.

O Macros é um app de código aberto para registrar refeições e acompanhar calorias, macronutrientes e peso.

## O que fica no celular

Perfil (sexo, nascimento, altura, percentual de gordura, objetivo, peso desejado), refeições, água, treinos, pesos, medidas do corpo, receitas, alimentos cadastrados e ajustes ficam guardados no próprio aparelho. O app não tem anúncios, estatísticas de uso nem rastreamento, e funciona sem conta. Se o backup do Android estiver ligado no celular, o próprio sistema pode incluir esses dados no backup da conta Google da pessoa.

## Treinos do relógio (opcional)

Se a pessoa conectar o Health Connect, a central de saúde do Android, o app pede para **ler** os treinos, as calorias deles e, se ela permitir, fazer essa leitura com o app fechado.

- **Para que:** descontar parte das calorias do treino do que foi comido no dia. Não há outro uso.
- **Onde ficam:** no próprio celular, e nas cópias de segurança que a pessoa fizer.
- **O que o app não faz:** não grava nada no Health Connect, não lê outros dados de saúde e não vende, compartilha nem usa esses dados em anúncios.

Para tirar o acesso, abra o Health Connect, toque em permissões de apps e escolha o Macros.

## Inteligência artificial (opcional)

O app só usa IA se a pessoa cadastrar a própria chave do Gemini (Google), da DeepSeek, do Claude (Anthropic) ou do GPT (OpenAI).

- **O que é enviado:** a foto que ela tirar ou escolher, o texto que escrever ou ditar e a lista de nomes de alimentos do app. Perfil, peso e registros não são enviados.
- **Quando:** só quando ela pede para ler uma foto, um texto ou um rótulo.
- **Para onde:** direto do celular para a IA escolhida, que trata os dados conforme a política dela. Se a pessoa escolher também uma IA reserva, o mesmo conteúdo vai para ela, mas só quando a principal falha. No plano gratuito do Gemini, o Google pode usar o conteúdo para melhorar os produtos dele ([termos](https://ai.google.dev/gemini-api/terms)).
- **A chave:** fica criptografada no celular e fora de todos os backups.

O app não guarda as fotos depois da leitura.

## Câmera e voz

A câmera serve para fotografar a comida ou o rótulo e para ler o código de barras, sempre a pedido da pessoa. Para ditar, o app abre o reconhecimento de voz instalado no celular, que segue a política de quem o fornece.

## Código de barras

O app envia só o número do código à [Open Food Facts](https://world.openfoodfacts.org/privacy), uma base aberta de produtos. O produto encontrado fica salvo no celular.

## Exportar registros

A planilha e o PDF são criados no celular. Só saem dele se a pessoa escolher para onde enviar.

## Relato de problema

Em "Contar um problema", o app monta um texto com o que a pessoa escreveu, a versão do app e o modelo do celular. Ele só sai do celular se ela escolher um contato e enviar.

## Aviso de versão nova

Uma vez por dia, o app pergunta ao GitHub qual é a versão mais nova. A pergunta não leva dado nenhum da pessoa. Como em qualquer acesso à internet, o GitHub vê o endereço IP e segue a [política de privacidade dele](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).

## Conta Google (opcional)

Se a pessoa escolher "Entrar com o Google", o app pede uma única permissão do Google Drive: criar e ler os arquivos do próprio app (`drive.appdata`).

- **O que é acessado:** só a pasta escondida do Macros no Drive da pessoa e o e-mail da conta, mostrado na tela de backup. O app não vê outros arquivos.
- **Para que:** guardar uma cópia dos dados do app por dia e recuperá-los em outro celular.
- **Quem tem acesso:** só a pessoa. A cópia vai direto do celular para o Drive dela. Os autores do app não têm servidor e não recebem nenhum dado.
- **Uso dos dados do Google:** os dados não são vendidos, compartilhados, usados em anúncios nem para treinar inteligência artificial. O uso das informações recebidas das APIs do Google segue a [Política de Dados do Usuário dos Serviços de API do Google](https://developers.google.com/terms/api-services-user-data-policy), inclusive os requisitos de uso limitado.

## Como apagar

- **Dados no celular:** desinstale o app ou use "Limpar dados" nas configurações do Android.
- **Cópias no Drive:** no computador, abra o Google Drive, vá em Configurações, Gerenciar apps, Macros, Opções, e escolha excluir os dados ocultos do app.
- **Acesso do app:** no app, em Perfil, toque em Config., depois em Backup e conta Google, e então em "Sair da conta Google". Também dá para remover em [myaccount.google.com/connections](https://myaccount.google.com/connections).

## Contato

Dúvidas e pedidos: abra uma questão em [github.com/mssmrc/macros/issues](https://github.com/mssmrc/macros/issues).
