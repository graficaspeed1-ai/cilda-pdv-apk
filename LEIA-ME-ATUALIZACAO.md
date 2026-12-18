# Cilda Biju PDV — atualização (18/12/2026)

Arquivos web: index.html (PDV), leitor.html (celular como leitor), identifica.html (cadastro por código de barras).

## O que mudou
- Leitura/busca aceita código interno, código de barras (barcode/ean/gtin) e SKU.
- Número da venda não duplica após restaurar backup (usa o maior número + 1).
- Variação com estoque conhecido não vende além do estoque.
- Falha ao salvar no aparelho agora avisa (antes era silenciosa).
- Restaurar backup: valida o formato, pede confirmação mostrando quantidades e guarda cópia do estado atual (cb_pre_restore).
- Sincronização Supabase manual e segura na aba Conta (login, enviar/baixar com confirmação, controle de revisão, bloqueio de envio de aparelho vazio, cópia pré-sync). Chave pública configurável na tela (não vem embutida no PDV).
- Identifica Produtos integrado: mesmo esquema de dados do PDV (p/c/k/barcode), link de ida e volta, mensagem clara se a nuvem estiver vazia.

## Compatibilidade
- Mesmas chaves locais: cb_p2, cb_s, cb_c, cb_h, cb_cfg. Mesmo formato de backup v1.
- index.html em ES5 (sem fetch/Promise/let/const/arrow), para o WebView Android 4.4.4. Sync usa XMLHttpRequest.

## Passo a passo seguro no tablet
1. No PDV atual, aba Conta → Gerar backup → copiar e guardar o texto fora do tablet.
2. Publicar esta versão web (Cloudflare Pages/Netlify) no MESMO endereço usado hoje, para manter os dados locais da origem. Endereço novo = dados locais novos (restaurar o backup do passo 1).
3. APK: instalar por cima do atual, sem desinstalar, para manter os dados. Testar venda, caixa, leitor e recibo.
4. Sync: aba Conta → colar a chave pública publishable/anon do projeto cilda-biju-pdv → Salvar chave → Entrar com o usuário do PDV → "Enviar este aparelho → nuvem" (primeiro envio só do aparelho com dados reais) → confirmar.
5. Em outro aparelho: entrar e "Baixar nuvem → este aparelho", confirmando a substituição.

## Pendências
- Chave pública do Supabase para colar na tela (a do identifica.html já existe no projeto; reutilizar a mesma).
- Teste no tablet físico (APK/WebView 4.4.4, leitor, RawBT).
- Publicação web e/ou novo APK (não feitos nesta etapa).

## Login obrigatório (18/12/2026)
- Ao abrir, o PDV pede e-mail/senha (Supabase Auth) antes de mostrar qualquer aba ou dado.
- Sessão guardada no aparelho (`cb_session`), com renovação automática; expirada ou sem vínculo em `profiles`, volta ao login. Sem internet para confirmar o acesso, não libera (dados locais preservados).
- Botão **Sair da conta** na aba Conta volta à tela de login.
- Chave pública: a mesma do `identifica.html`, configurável na tela de login/aba Conta.
- `identifica.html` mantém login próprio; `leitor.html` (celular via ntfy) segue sem login, como antes.
- Testar: entrar como admin, sair, reabrir já logado.

## Conexão igual à anterior (18/12/2026, confirmado por Jefferson)
- Mesmo Supabase do projeto anterior: mesma URL, mesma chave pública fixa do `identifica.html` (sem campo para colar chave), mesmas tabelas `profiles`/`snapshots`, mesmo controle de revisão (`rev`).
- Sessão compartilhada como antes: o login grava também `sb-cxawkwfrvdvrnxpofadr-auth-token` (formato supabase-js), para o Identifica Produtos reaproveitar o login do PDV; sair apaga as duas sessões. Login antigo nessa chave é reconhecido ao abrir.
- Snapshot legado do formato anterior (`data.P`) é aceito no Baixar: importa só os produtos convertidos, mantendo vendas/caixa locais, com confirmação e cópia prévia.
- Proteções mantidas (o anterior não tinha sync inicializada no PDV): enviar/baixar só com confirmação, primeiro envio bloqueado de aparelho vazio, conflito não apaga nada.
- A branch `neon-backend` (Worker/Neon, sync automática) é rascunho (PR draft) e NÃO foi adotada: a conexão é a do Supabase anterior.
