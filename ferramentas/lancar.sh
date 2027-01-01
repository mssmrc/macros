#!/usr/bin/env bash
# Publica uma versao: envia o APK assinado e as notas no ramo "lancamento" e registra a versao
# na main, em .github/lancada.
# O GitHub faz o resto (.github/workflows/lancar.yml).
# Uso: ferramentas/lancar.sh 0.6.0 app/build/outputs/apk/release/app-release.apk notas.md
set -euo pipefail
versao=$1; apk=$(realpath "$2"); notas=$(realpath "$3")
cd "$(git rev-parse --show-toplevel)"
grep -q "versionName = \"$versao\"" app/build.gradle.kts || { echo "O app/build.gradle.kts nao esta na versao $versao"; exit 1; }
git fetch -q origin main
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "Envie a main antes de lancar"; exit 1; }

# O ramo tem um unico commit, sem historico, para os APKs antigos nao pesarem no repositorio.
arquivo_apk=$(git hash-object -w "$apk"); arquivo_notas=$(git hash-object -w "$notas")
arvore=$(printf '100644 blob %s\tmacros.apk\n100644 blob %s\tnotas.md\n' "$arquivo_apk" "$arquivo_notas" | git mktree)
git push -q --force origin "$(git commit-tree "$arvore" -m "Pacote da versao $versao"):refs/heads/lancamento"
echo "$versao $(sha256sum "$apk" | cut -d' ' -f1)" > .github/lancada
git add .github/lancada
git commit -q -m "Lanca a versao $versao" -- .github/lancada
git push -q origin HEAD:main
echo "Enviado. O lancamento aparece em alguns minutos."
