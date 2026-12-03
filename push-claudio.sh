#!/data/data/com.termux/files/usr/bin/bash
# uso: bash ~/push-claudio.sh "mensagem"   (com [treinar] na mensagem o modelo treina de novo)
cd ~
ZIP=$(ls -t ~/storage/downloads/CLAUDIO-IA-Source*.zip | head -n 1)
echo "Usando: $ZIP"
rm -rf claudio-novo && mkdir claudio-novo
unzip -o "$ZIP" -d claudio-novo
cd claudio-novo/CLAUDIO-IA
git init -b main
git config user.name "lucaomemo02-bit"
git config user.email "lucaomemo02-bit@users.noreply.github.com"
git add -A
git commit -m "${1:-CLAUDIO}"
git remote add origin https://github.com/lucaomemo02-bit/Claudio.git
git push -u origin main --force
