# Lista de alimentos

A lista está em `nucleo/src/main/resources/catalogo/`: `taco.tsv` e `complementos.tsv`. Os valores são por 100 g, ou por 100 ml quando a coluna `liquido` é 1. O sódio está em miligramas, e o resto em gramas.

## Corrigir ou incluir

Para poucos alimentos, edite o `.tsv` e rode `./gradlew :nucleo:test`. Se o `.tsv` for gerado de novo, a edição se perde; então repita a mudança no `.txt` de `ferramentas/catalogo`:

- `nomes_taco.txt`: nome simples, medidas e apelidos de cada item da TACO.
- `complementos_usda.txt`: alimentos que faltam na TACO.
- `outros.txt`: valores digitados à mão, sempre com a fonte.

Marcas antes do nome: `*` alimento comum, `**` o primeiro da busca, `~` líquido. Apelidos servem só para a busca (bolacha encontra biscoito).

Para gerar tudo de novo:

```
python3 -I ferramentas/catalogo/gerar_catalogo.py TACO.json foods.csv
```

O primeiro arquivo é a TACO em JSON (github.com/IgorFZ/taco-br). O segundo é o `foods.csv` de github.com/DavidArthur2/food-nutrition-dataset, derivado do USDA FoodData Central.

## Regras

- Não mude o `id` de um alimento publicado. Frequentes e última porção dependem dele.
- O registro guarda uma cópia dos valores: corrigir um alimento não muda o passado.
- Use só fontes que permitem redistribuir. A TBCA não permite sem autorização.
- Os pesos das medidas caseiras são aproximados.
- Os itens 450, 457, 458, 516 e 591 da TACO ficaram fora.
