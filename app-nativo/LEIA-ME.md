# App nativo do Festa Sync (Android)

App de verdade, em Kotlin + Jetpack Compose. **Não** é o site dentro de uma janela: as
telas, a fila, o chat e a sincronização do player são código Android. Ele conversa com o
mesmo servidor do site (`festa-sync.festa-sync-server.workers.dev`, na Cloudflare), então quem está no app e quem
está no site ficam **na mesma sala**, vendo e ouvindo a mesma coisa.

A única parte "web" é o vídeo: o YouTube só deixa tocar vídeo pelo player dele, então o
vídeo aparece no player oficial (biblioteca `android-youtube-player`).

## Está sendo feito por partes

| Parte | O quê | Situação |
|---|---|---|
| 1 | Entrar/criar sala, fila, player sincronizado, chat (com fotos), quem tá na festa | ✅ pronto |
| 2 | Chat de voz (mesmo protocolo do site: app e site se ouvem), volume por pessoa | ✅ pronto |
| 3 | Jogos — desenho, Mimic Party, Contexto, Forca, Roleta de categorias e 2048 (solo) | ✅ pronto |
| 4 | Segundo plano (tela apagada), controles na tela de bloqueio | a fazer |

Enquanto não estiver completo, o app (que agora se chama só **"Festa Sync"**) instala **ao lado**
do app antigo (pasta `android/`), sem substituir. Quando tudo estiver pronto, sai o
sufixo `.nativo` do `applicationId` em `app/build.gradle.kts` e ele passa a atualizar o antigo.

## Instalar

Mesmo jeito do app antigo: manda o `.apk` pro celular, toca nele, permite "instalar apps
desta fonte" e, se o Play Protect reclamar, "Instalar mesmo assim".

## Gerar o APK

Precisa das ferramentas em `~/android-build-tools` (JDK 17 em `jdk/`, SDK em `sdk/`) e de um
`local.properties` com `sdk.dir=/home/<você>/android-build-tools/sdk` (não vai pro git).

```bash
cd app-nativo
JAVA_HOME=~/android-build-tools/jdk ./gradlew assembleRelease
# APK em app/build/outputs/apk/release/app-release.apk
```

Assina com a mesma chave do app antigo (`~/android-build-tools/festa-sync.jks`), lida de
fora do git. Sem ela, assina com a chave de debug (serve pra testar).

**Guarde uma cópia da chave** (`festa-sync.jks` + `festa-sync-keystore-senha.txt`) fora deste
computador. Sem ela não dá pra lançar atualização: o Android só instala uma versão nova por
cima se ela for assinada com a mesma chave.

## Publicar nas Releases do GitHub

O workflow `.github/workflows/app-release.yml` gera o APK assinado e cria a Release sozinho.

1. Uma vez só: em *Settings → Secrets and variables → Actions* do repositório, crie
   - `ANDROID_KEYSTORE_BASE64`: o conteúdo de `~/android-build-tools/festa-sync-keystore-base64.txt`
     (a chave em base64; pra gerar de novo: `base64 -w0 ~/android-build-tools/festa-sync.jks`)
   - `ANDROID_KEYSTORE_SENHA`: o conteúdo de `~/android-build-tools/festa-sync-keystore-senha.txt`
2. A cada versão: suba `versionCode` (+1) e `versionName` em `app/build.gradle.kts`, faça o
   commit e o push, e depois crie a tag com o mesmo número:
   ```bash
   git tag app-v1.9 && git push origin app-v1.9
   ```
   Em alguns minutos aparece a Release "Festa Sync 1.9 (Android)" com o `FestaSync-1.9.apk`.
   O workflow para com erro se a tag não bater com o `versionName` ou se o APK não sair com a
   chave oficial.

## Onde fica cada coisa

- `net/Model.kt`: formato das mensagens do servidor (igual `party/server.js`).
- `net/PartyConnection.kt`: WebSocket com a sala, reconexão, ping/pong.
- `net/VoiceChat.kt`: chat de voz (WebRTC). Mesmo protocolo do `toggleMic`/`handleVoiceSignal`
  do site: uma conexão só-de-ida por pessoa que liga o mic, recados via `voiceSignal`.
- `PartyViewModel.kt`: estado da sala e a **sincronização do player**. É a mesma lógica do
  site (`loadVideo`/`driftCorrect`/`handleVideoEnded` em `public/index.html`). Se mudar
  uma, confira a outra, senão app e site passam a tocar diferente.
- `ui/`: telas (entrar, sala com abas Música · Jogos · Chat). Cada jogo tem o seu arquivo
  (`DrawGame`, `MimicGame`, `ContextoGame`, `HangmanGame`, `StopGame`, `Game2048`); as peças
  comuns das telas de jogo (convite, ranking, cronômetro em anel) ficam em `GameKit.kt`.
- `T2048.kt`: regras do 2048 (sem tela), com teste em `src/test`.
