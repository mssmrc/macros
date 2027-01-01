# Macros

App Android, grátis e de código aberto, para registrar o que você come e acompanhar calorias, proteína, carboidrato, gordura e peso. Sem anúncio, sem assinatura e sem cadastro. Os dados ficam no celular. Quem quiser pode entrar com o Google para guardar uma cópia no próprio Drive.

## O que já faz

- Calcula a meta do dia para perder, manter ou ganhar peso, em ritmo leve, moderado ou rápido, com limites de segurança.
- Ou usa a meta de calorias e macros que você definir.
- Registro digitando: "2 ovos" ou "150 g de arroz" já traz o alimento com a quantidade.
- 733 alimentos em medidas brasileiras (colher de sopa, concha, copo), mais os que você cadastrar e as suas receitas.
- Foto do prato com observações, texto ou voz: uma IA lista os alimentos e o app calcula pela tabela. Precisa de uma chave sua; a do Gemini é gratuita. Dá para deixar uma segunda IA de reserva, que assume quando a primeira falha.
- Código de barras, pela Open Food Facts, e leitura do rótulo por foto.
- Contador de água, com lembrete só para quando você estiver atrás da meta, fibras e sódio.
- Widgets: resumo do dia e botão de copo, com o tamanho que você escolher.
- Mostra quanto ainda cabe hoje, com ideias tiradas do que você já come, e o saldo da semana.
- Previsão do peso para os próximos três meses, pelo seu ritmo real, com margem de erro e comparada com a meta.
- Gordura e massa magra estimadas pela fita métrica, com a leitura em palavras do que mudou.
- Resumo da semana: médias de calorias, proteína e água, e a mudança no peso.
- Lembrete de peso e medidas semanal, quinzenal ou mensal, no dia e na hora que você escolher.
- Medidas com fita métrica: cintura, quadril, peito, braço, coxa, panturrilha e pescoço.
- Lê os treinos do relógio pelo Health Connect (Zepp, Samsung Health, Mi Fitness e outros) ou deixa registrar à mão, e desconta parte das calorias do que foi comido no dia.
- Sugere um peso desejado pela altura e pela gordura corporal, ou usa o que você escolher, e estima quando você chega lá. Ao chegar, oferece a meta para manter.
- Depois de algumas semanas, compara a meta com o que a balança mostra e sugere um acerto.
- Avisa quando há versão nova.
- Pratos favoritos, repetir refeição, lembretes, curvas de medidas, gráfico dos macros e dias seguidos de registro.
- Exporta os registros, com as medidas do corpo, em planilha ou PDF.
- Modo claro e escuro e seis cores.
- Backup em arquivo ou, com login opcional do Google, uma cópia por dia no Drive da pessoa.

## Instalar

Baixe o [macros.apk](https://github.com/mssmrc/macros/releases/latest/download/macros.apk), abra no celular e aceite instalar apps desta origem. Precisa de Android 8 ou mais novo.

## Compilar

Precisa do Android Studio atual, ou do JDK 21 com o SDK do Android.

```
./gradlew :app:assembleDebug     # gera app/build/outputs/apk/debug/app-debug.apk
./gradlew test                   # roda todos os testes
```

## Mexer no código

Comece por [docs/manutencao.md](docs/manutencao.md). Para alimentos, [docs/alimentos.md](docs/alimentos.md). Para fórmulas, [docs/calculos.md](docs/calculos.md). Para o login com Google, [docs/google-drive.md](docs/google-drive.md).

## Privacidade

Veja a [política de privacidade](PRIVACIDADE.md).

## Aviso

O app dá estimativas e não substitui médico nem nutricionista.

## Licença e fontes

Código sob [GPL-3.0](LICENSE). Quem distribuir uma versão modificada precisa publicar o código dela.

- Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição, NEPA/UNICAMP, 2011.
- USDA FoodData Central, domínio público.
- [Open Food Facts](https://world.openfoodfacts.org), sob a [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/), consultada na hora.
- Leitor de código: [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded), Apache 2.0.
- Fonte Gabarito, [SIL Open Font License](licencas/Gabarito-OFL.txt).
