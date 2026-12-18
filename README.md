# CILDA PDV — APK do tablet (Android 4.4.4)

PDV Cilda Biju atualizado (login obrigatório, conexão Supabase igual à anterior)
empacotado como APK para o tablet Samsung Galaxy Tab E (SM-T561M, Android 4.4.4).

- `applicationId com.cilda.pdv`, `minSdk 19`, `targetSdk 28` — iguais aos do APK
  atual (1.0.68), para **atualizar por cima sem desinstalar** e manter os dados.
- O PDV vai embutido em `app/src/main/assets/cilda/` (`index.html`, `leitor.html`
  e `identifica.html` ES5 do tablet) e é servido pelo WebView na **mesma origem
  de sempre** (`https://cildabijueacessorios.netlify.app/`). Não trocar esse
  domínio: os dados locais (`cb_p2/cb_s/cb_c/cb_h/cb_cfg`) ficam no
  `localStorage` dessa origem.
- Na raiz ficam as versões web (`index.html`, `leitor.html`, `identifica.html`);
  a `identifica.html` da raiz usa fetch/supabase-js e **não** roda no WebView
  antigo — por isso o APK usa a versão ES5 em `assets/cilda/identifica.html`.

## Gerar o APK assinado (GitHub Actions)

Esta máquina não tem Java/Android SDK; o APK é gerado no GitHub, como antes:

1. Com autorização, dar push deste projeto para o repositório
   `graficaspeed1-ai/cilda-pdv-apk` (branch `main` ou
   `feature/cilda-identifica-produtos`). O push dispara o workflow
   **Build CILDA PDV APK**; também dá para rodar manualmente em
   Actions > Build CILDA PDV APK > Run workflow.
2. A assinatura usa os secrets já configurados no repositório
   (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
   `ANDROID_KEY_PASSWORD`, alias `cilda-release`). Sem eles o workflow gera
   apenas APK **debug**, que **não** atualiza por cima do assinado.
3. Baixar o artifact **`CILDA-PDV-APK-UPDATE`** (`app-release.apk`).
   `versionCode`/`versionName` vêm do número da execução
   (`1.0.<run>`), maior que o 1.0.68 atual.

## Instalar no tablet sem perder dados

1. **Antes de tudo:** no PDV atual, aba Conta → Gerar backup → copiar o texto
   e guardar fora do tablet.
2. Passar o `app-release.apk` para o tablet e abrir o arquivo.
3. Confirmar a **atualização** do app existente. **Não desinstalar** a versão
   antiga — desinstalar apaga os dados locais.
4. Abrir o PDV, entrar com o login (jsafera1@gmail.com) e conferir produtos,
   caixa e vendas. Testar venda, leitor de código, impressora e Identifica.
5. Se algo der errado, restaurar o backup do passo 1 na aba Conta.

Detalhes da atualização do PDV: `LEIA-ME-ATUALIZACAO.md`.
