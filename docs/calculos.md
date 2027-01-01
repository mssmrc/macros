# De onde vêm as contas

As constantes ficam no topo de cada arquivo do `nucleo`.

## Meta do dia (`perfil/CalculadoraMetas.kt`, `perfil/Perfil.kt`)

1. **Taxa basal.** Com percentual de gordura: 370 + 21,6 × massa magra (Cunningham, 1991). Sem ele: Mifflin-St Jeor (1990).
2. **Gasto.** Taxa basal × 1,2, 1,375 ou 1,55, conforme a rotina **sem treinos**. Os treinos entram à parte para não contar duas vezes.
3. **Objetivo e ritmo.** São escolhas do projeto, em parte do gasto. O padrão é o moderado.

   | | Leve | Moderado | Rápido |
   |---|---|---|---|
   | Perder | 10% abaixo | 17% abaixo | 25% abaixo |
   | Ganhar | 5% acima | 7% acima | 12% acima |

   Os limites abaixo valem para todos os ritmos. Por isso, para quem gasta pouco, o rápido pode dar a mesma meta do moderado, e a tela avisa. Menores de 18, gestantes e lactantes não escolhem ritmo. Mudar o objetivo volta ao moderado.
4. **Proteína.** 2,0 g/kg para perder, 1,6 para manter, 1,8 para ganhar, até 40% das calorias. A base de 1,6 g/kg vem da revisão de Morton e outros (2018).
5. **Gordura.** O maior entre 25% das calorias e 0,7 g/kg.
6. **Carboidrato.** O que sobra.

Quando há muito excesso de gordura, as contas por kg usam um peso de referência menor.

### Limites de segurança
- Nunca menos de 1.200 kcal (feminino) ou 1.500 kcal (masculino), salvo quando o próprio gasto é menor.
- Perda de no máximo 1% do peso por semana, usando 7.700 kcal por kg.
- Sem déficit para menores de 18 anos, gestantes, lactantes e IMC abaixo de 18,5.

Não afrouxe esses limites sem conversar com um profissional de saúde.

### Meta definida pela pessoa (`perfil/MetaManual.kt`)
Ela escolhe calorias e macros. Mudar as calorias ajusta o carboidrato; mudar um macro recalcula as calorias (4, 4 e 9 kcal por grama). Os mesmos pisos de calorias valem, e a correção pelo peso real não sugere nada. O app mostra o ritmo estimado e avisa quando a meta está baixa.

## Correção pelo peso real (`perfil/CorrecaoMeta.kt`)
A fórmula erra para muita gente. Com quatro semanas de dados dá para medir: gasto real = calorias por dia (já sem os treinos) − variação do peso em kg por dia × 7.700.

- **Dados mínimos:** 4 pesagens em pelo menos 20 dias e 14 dias com 60% da meta ou mais registrados.
- **Certeza:** só sugere quando a diferença passa de 1,5 vez a margem de erro da reta das pesagens (`peso/Reta.kt`), com oscilação mínima de 0,4 kg. Quem se pesa mais vezes recebe a sugestão com diferenças menores.
- **Cautela:** corrige metade da diferença, até 200 kcal por vez e 20% do gasto no total, com duas semanas entre uma sugestão e outra. Metade porque comida esquecida no registro parece gasto menor.
- **Escolha da pessoa:** nada muda sem ela aceitar, e dá para desfazer no Perfil. Mudar rotina, altura, idade, sexo ou gordura zera a correção, que valia para a conta antiga.
- **Limites:** o piso de calorias e o ritmo máximo continuam valendo. Menores de 18, gestantes e lactantes não recebem sugestão, e quem está abaixo do peso não recebe correção para baixo.

## Gordura corporal (`perfil/GorduraCorporal.kt`)
Por medidas: método da Marinha dos EUA (Hodgdon e Beckett, 1984). O [erro padrão](https://apps.dtic.mil/sti/pdfs/ADA370117.pdf) é de cerca de 3,4 pontos para homens e 4,1 para mulheres. As figuras são uma aproximação visual.

## Treinos (`treino/Treino.kt`)
- **Só o gasto além do repouso.** A taxa basal já está na meta. Se o relógio informa o gasto total, o app desconta a taxa basal do tempo do treino.
- **Metade conta.** Relógios de pulso erram bastante na estimativa de calorias, muitas vezes para mais, por isso o padrão é 50%. A pessoa muda em Treinos e relógio.
- **Sem caloria medida:** (MET − 1) × peso × horas. O MET de cada tipo está em `TipoTreino` e é um valor médio, arredondado.
- **Dois apps, um treino.** Se treinos de apps diferentes se sobrepõem em mais da metade do tempo do mais curto, só o mais completo conta. Treino digitado sempre conta.
- **Na tela, o treino é um desconto:** comido − treino = saldo, comparado com a meta fixa. Por dentro dá no mesmo que aumentar o que cabe no dia, e é assim que o código faz (`Metas.comExtra`), com as calorias a mais virando carboidrato. Na semana vale a mesma conta para cada dia.

## Fibras, sódio e água
- **Fibras:** 25 g por dia ou mais. **Sódio:** até 2.000 mg por dia. São as referências da OMS para adultos.
- O sódio dos alimentos vem da TACO e do USDA. O sal do preparo só conta se for registrado. Registros anteriores à versão 0.5.0 ficam sem sódio; ao repetir uma refeição ou um prato daquela época, o app completa pela tabela.
- **Água:** 2 litros são só um ponto de partida que a pessoa muda. O app não calcula necessidade de água.
- **Lembrete de água** (`agua/Agua.kt`): às 10, 13, 16 e 19 h. O esperado cresce por igual das 8 às 22 h, e o aviso só aparece se faltar um copo ou mais (ou 10% da meta, o que for menor) para o esperado daquela hora.

## Receitas (`receita/Receita.kt`)
Soma dos ingredientes dividida pelas porções. Com o peso final informado, os valores por 100 g consideram a água que evaporou.

## Semana (`diario/MetaSemanal.kt`)
De segunda a domingo. O que sobrou ou passou é dividido pelos dias que faltam, com ajuste de até 15% da meta por dia. Dia com menos da metade da meta conta como registro incompleto e fica fora.

## Peso (`peso/TendenciaPeso.kt`)
Média móvel exponencial com 10% por dia, para o sobe e desce de água não assustar. O ritmo semanal usa regressão linear dos últimos 28 dias e pede ao menos 3 pesagens em 7 dias.

## Previsão do peso (`peso/PrevisaoPeso.kt`)
Mostra para onde o peso médio vai em três meses se nada mudar.

- **A balança dá o ritmo.** É a reta das pesagens das quatro semanas antes da última. A comida e os treinos aparecem só como explicação: somar os dois contaria o mesmo efeito duas vezes, e a comida registrada costuma ficar abaixo da real.
- **O ritmo diminui aos poucos.** Um corpo mais leve gasta menos. A cada semana, o app desconta do ritmo a diferença de gasto entre o peso de hoje e o daquele momento.
- **Dados mínimos:** os mesmos da correção da meta, 4 pesagens em pelo menos 20 dias e 14 dias com a comida registrada. Antes disso a linha segue a meta, e a tela diz o que falta.
- **Faixa:** 1,5 vez a margem de erro da reta, somada à oscilação normal de 0,4 kg. Cresce com o tempo. Enquanto a linha segue a meta, a margem é de 10% do gasto, o erro comum das fórmulas. A faixa não cobre mudança de hábito.
- **Comparação com o plano:** o ritmo real contra o da meta. Diferença menor que 0,1 kg por semana, ou que a margem de erro, conta como igual; até 0,3 kg é "um pouco".
- **Segurança:** menores de 18, gestantes e lactantes não veem previsão. A linha para no peso do IMC 18,5. Perda maior que 1% do peso por semana gera um aviso: em um [estudo com atletas](https://www.pubmed.gov/21896944/), quem perdeu 0,7% por semana ganhou mais massa magra do que quem perdeu 1,4%. Depois de 30 dias sem pesagem, a previsão some.

## Gordura e massa magra pela fita (`peso/ComposicaoCorpo.kt`)
Cada dia com cintura vira um ponto: a gordura pelo método da Marinha, com pescoço (e quadril, para mulheres) medidos até 14 dias antes ou depois, e o peso médio mais próximo. Massa magra é tudo o que não é gordura, inclusive água.

- **Por que a tela é cautelosa.** Quem mede em casa varia [cerca de 2 cm na cintura](https://pmc.ncbi.nlm.nih.gov/articles/PMC4855335). E a fita acompanha mal mudanças pequenas: em [um estudo de oito semanas](https://pmc.ncbi.nlm.nih.gov/articles/PMC10282178/), ela acertou se a gordura tinha mudado em 83% dos homens e 56% das mulheres. Por isso as frases dizem "provavelmente", e o app não prevê gordura, só mostra o histórico.
- **Quando conclui.** Com 4 medidas em pelo menos 20 dias, dentro de 35, e pesagens no mesmo período. Compara as retas da cintura e do peso e só diz que mudou quando a mudança passa de 1,5 vez a margem de erro, com oscilação mínima de 1 cm e 0,4 kg. Com uma medida por semana, isso dá uns 2 cm.
- **Meta.** O app pergunta antes de usar a gordura nova, e só se todas as medidas dessas semanas ficarem pelo menos 2 pontos longe do perfil, para o mesmo lado, e a meta mudar 50 kcal ou mais. Quem escreveu a própria meta ou já a acertou pela balança não recebe a pergunta: o peso real vale mais que a fita. Se a pessoa recusa, o app espera quatro semanas.
- **Quem não vê:** menores de 18, gestantes e lactantes.

## Peso desejado (`peso/PesoDesejado.kt`)
- **Faixa saudável:** IMC de 18,5 a 24,9, a referência da [OMS](https://www.who.int/data/nutrition/nlis/info/malnutrition-in-women) para adultos.
- **Sugestão para perder, com gordura informada:** o peso em que a pessoa teria 18% (masculino) ou 25% (feminino) de gordura, o começo da [faixa média do ACE](https://www.acefitness.org/about-ace/press-room/in-the-news/8602/body-fat-percentage-charting-averages-in-men-and-women-very-well-health/). A conta supõe que um quarto do que se perde é massa magra, uma [regra aproximada](https://pubmed.ncbi.nlm.nih.gov/24447775/). Pode passar do IMC 24,9 em quem tem bastante músculo, e a tela avisa.
- **Sem gordura informada ou para ganhar:** o topo da faixa para quem está acima dela, ou IMC 22.
- **Prazo:** repete semana a semana a conta da meta com o peso novo, a 7.700 kcal por kg. Supõe a meta seguida todos os dias e não conta treinos. Na vida real o ritmo costuma cair, por isso a tela diz "cerca de".
- **Quem não vê:** menores de 18, gestantes e lactantes, e quem quer manter.
- **Chegada:** quando o peso médio alcança o desejado, o app oferece a meta de manutenção. Nada muda sem a pessoa aceitar.

O peso desejado não altera as calorias do dia: elas seguem o peso atual, o objetivo e o ritmo.

## Resumo da semana (`relatorio/ResumoSemana.kt`)
Médias de segunda a domingo, só com os dias que têm metade da meta ou mais; com menos de três, não há resumo. A água conta só os dias em que foi registrada. O peso compara as médias móveis, não duas pesagens soltas.

## Ideias do dia (`diario/IdeiasDoDia.kt`)
Pratos favoritos e alimentos registrados duas vezes ou mais em 90 dias, na última porção usada, que cabem nas calorias restantes. A nota soma a parte de cada macro que a comida completa, com a proteína valendo o dobro, e desconta o que passa da meta de carboidrato e gordura. Bebida alcoólica fica fora.

## Álcool
7 kcal por grama. Entra nas calorias, mas não em proteína, carboidrato ou gordura.
