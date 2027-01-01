#!/usr/bin/env python3
"""Gera nucleo/src/main/resources/catalogo/{taco,complementos}.tsv.

Uso:  python3 -I gerar_catalogo.py TACO.json USDA_foods.csv

So precisa ser executado de novo se a fonte mudar. Para corrigir ou incluir um
alimento, edite os .txt desta pasta e rode de novo, ou edite o .tsv direto e
rode os testes (./gradlew :nucleo:test). Veja docs/alimentos.md.
"""
import csv, json, sys
from pathlib import Path

AQUI = Path(__file__).resolve().parent
SAIDA = AQUI.parents[1] / "nucleo/src/main/resources/catalogo"

MEDIDAS = dict(
    cs="colher de sopa", cc="colher de chá", un="unidade", fa="fatia", co="copo", xi="xícara",
    ch="concha", fi="filé", bi="bife", pe="pedaço", es="escumadeira", po="pote", la="lata",
    ga="garrafa", fo="folha", pi="pires", pt="prato", ta="taça", do="dose", sc="scoop",
    pg="pegador", qd="quadradinho", pc="pacote", to="tablete", ra="ramo", me="metade",
    pu="punhado", bo="bola", cx="caixinha",
)
MEDIDA_ESPECIAL = {"281": {"po": "posta"}}

GRUPOS = {
    "Cereais e derivados": "Cereais, pães e massas",
    "Verduras, hortaliças e derivados": "Raízes, verduras e legumes",
    "Frutas e derivados": "Frutas",
    "Gorduras e óleos": "Gorduras e óleos",
    "Pescados e frutos do mar": "Peixes e frutos do mar",
    "Carnes e derivados": "Carnes e embutidos",
    "Leite e derivados": "Leite e derivados",
    "Bebidas (alcoólicas e não alcoólicas)": "Bebidas",
    "Ovos e derivados": "Ovos",
    "Produtos açucarados": "Doces e sobremesas",
    "Miscelâneas": "Molhos e temperos",
    "Outros alimentos industrializados": "Molhos e temperos",
    "Alimentos preparados": "Pratos prontos",
    "Leguminosas e derivados": "Leguminosas",
    "Nozes e sementes": "Oleaginosas e sementes",
}
# A TACO nao informa o alcool. Valor deduzido: (kcal - 4*proteina - 4*carbo) / 7.
COM_ALCOOL = {"472", "474"}

COLUNAS = ["id", "nome", "comum", "grupo", "kcal", "proteina", "carbo", "gordura", "fibra",
           "alcool", "sodio", "liquido", "medidas", "apelidos", "fonte"]


def linhas(arquivo):
    for n, linha in enumerate((AQUI / arquivo).read_text("utf-8").splitlines(), 1):
        if linha.strip() and not linha.startswith("#"):
            yield n, linha.split("|")


def marcas(nome):
    comum = liquido = 0
    while nome[0] in "*~":
        if nome[0] == "*": comum += 1
        else: liquido = 1
        nome = nome[1:]
    return nome, comum, liquido


def medidas(texto, chave=""):
    saida = []
    for par in texto.split():
        sigla, gramas = par.split("=")
        saida.append(f"{MEDIDA_ESPECIAL.get(chave, {}).get(sigla, MEDIDAS[sigla])}={gramas}")
    return ";".join(saida)


def num(v):
    v = round(float(v or 0), 2)
    return f"{v:g}"


def grava(nome, registros):
    SAIDA.mkdir(parents=True, exist_ok=True)
    texto = "\t".join(COLUNAS) + "\n" + "".join("\t".join(map(str, r)) + "\n" for r in registros)
    (SAIDA / nome).write_text(texto, "utf-8")
    print(nome, len(registros), "alimentos")


def main(taco_json, usda_csv):
    taco = {str(a["id"]): a for a in json.load(open(taco_json, encoding="utf-8"))["alimentos"]}
    saida, vistos = [], set()
    for n, (num_taco, nome, med, apelidos) in linhas("nomes_taco.txt"):
        a, (nome, comum, liquido) = taco[num_taco], marcas(nome)
        c = a["composicao_centesimal"]
        assert c["energia_kcal"] is not None or num_taco == "517", f"linha {n}: sem calorias"
        kcal, p, cb = (float(c[k] or 0) for k in ("energia_kcal", "proteina_g", "carboidrato_g"))
        alcool = max(0, (kcal - 4 * p - 4 * cb) / 7) if num_taco in COM_ALCOOL else 0
        vistos.add(num_taco)
        saida.append([f"taco:{num_taco}", nome, comum, GRUPOS[a["grupo"]], num(kcal), num(p), num(cb),
                      num(c["lipideos_g"]), num(c["fibra_alimentar_g"]), num(alcool), num(a["minerais"]["sodio_mg"]), liquido,
                      medidas(med, num_taco), apelidos, f"TACO 4ª ed. {num_taco}"])
    print("fora do app:", [(k, a["descricao"]) for k, a in taco.items() if k not in vistos])
    grava("taco.tsv", saida)

    usda = {r["slug"]: r for r in csv.DictReader(open(usda_csv, encoding="utf-8"))}
    saida = []
    for _, (slug, nome, grupo, med, apelidos) in linhas("complementos_usda.txt"):
        r, (nome, comum, liquido) = usda[slug], marcas(nome)
        saida.append([f"usda:{r['fdc_id']}", nome, comum, grupo, num(r["energy_kcal"]), num(r["protein_g"]),
                      num(r["carbs_g"]), num(r["fat_g"]), num(r["fiber_g"]), num(r["alcohol_g"]), num(r["sodium_mg"]), liquido,
                      medidas(med), apelidos, f"USDA {r['fdc_id']}"])
    for _, (id_, nome, grupo, *valores, med, apelidos, fonte) in linhas("outros.txt"):
        nome, comum, liquido = marcas(nome)
        saida.append([id_, nome, comum, grupo, *map(num, valores), liquido, medidas(med), apelidos, fonte])
    grava("complementos.tsv", saida)


if __name__ == "__main__":
    main(*sys.argv[1:])
