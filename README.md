# CLAUDIO

IA feita do zero (modelo GPT pequeno, byte-level, sem API de terceiros), com app Android.
Logo: `assets/logo.png`.

## Como melhorar o CLAUDIO
1. Ensine coisas novas em `tools/gerar_dados.py` (listas de perguntas e respostas) ou
   coloque seus proprios `.txt` em `data/` (formato: `Usuário: ...` / `CLAUDIO: ...`, linha em branco entre as trocas).
2. Envie com `[treinar]` na mensagem. O GitHub treina (~1h30), coloca o modelo novo no app
   e compila o APK sozinho. Baixe `claudio-apk` em Actions > Compilar APK > Artifacts.

## Pastas
- `train/`, `tools/`, `data/`: dados e treino do modelo.
- `app/`: app Android em Kotlin (inferencia 100% no celular; modelo em `app/src/main/assets/claudio.bin`).
- Servidor de API no app: engrenagem > Servidor de API. Servidor para hospedar: pasta `server/` (se existir).

## API
```
curl -X POST http://IP:8080/v1/chat \
  -H "Authorization: Bearer SUA_CHAVE" \
  -H "Content-Type: application/json" \
  -d '{"message":"Oi!"}'
```

## Formato do claudio.bin
Documentado no topo de `train/export.py`.
