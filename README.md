# Macros

App Android, grátis e de código aberto, para registrar o que você come e acompanhar calorias, proteína, carboidrato, gordura e peso. Sem anúncio, sem assinatura e sem cadastro. Os dados ficam no celular. Quem quiser pode entrar com o Google para guardar uma cópia no próprio Drive.

## O que já faz

- Calcula a meta do dia para perder, manter ou ganhar peso, com limites de segurança.
- Registro digitando: "2 ovos" ou "150 g de arroz" já traz o alimento com a quantidade.
- 733 alimentos em medidas brasileiras (colher de sopa, concha, copo), mais os que você cadastrar.
- Mostra quanto ainda cabe hoje e o saldo da semana.
- Lê os treinos do relógio pelo Health Connect (Zepp, Samsung Health, Mi Fitness e outros) ou deixa registrar à mão, e desconta parte das calorias do que foi comido no dia.
- Depois de algumas semanas, compara a meta com o que a balança mostra e sugere um acerto.
- Avisa quando há versão nova.
- Pratos favoritos, repetir refeição, lembretes, curva de peso e dias seguidos de registro.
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
- Fonte Gabarito, [SIL Open Font License](licencas/Gabarito-OFL.txt).
