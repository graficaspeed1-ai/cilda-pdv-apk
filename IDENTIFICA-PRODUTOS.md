# CILDA Identifica Produtos

Módulo de identificação de produtos por código de barras, desenvolvido em branch separada para preservar a versão principal do PDV.

## Incluído nesta etapa
- Página web para celulares Android atuais: `identifica.html`, com câmera em navegadores compatíveis, leitor USB/Bluetooth e consulta complementar à Open Food Facts.
- Página compatível com WebView Android 4.4.4: `app/src/main/assets/cilda/identifica.html`, usando JavaScript ES5 e chamadas REST autenticadas ao Supabase.
- Botão nativo IDENTIFICAR no APK, que abre a página embarcada sem depender de publicação no Netlify.
- Reutilização da sessão Supabase do mesmo domínio, leitura do catálogo `snapshots.data.P` e gravação com controle de revisão (`rev`).
- Cadastro manual, vínculo de código a produto existente e prevenção de código duplicado.
- Verificação automatizada de sintaxe e APIs compatíveis com Android 4.4.4 em `tools/identifica-android44-check.js`.

## Uso no tablet Samsung SM-T561M
1. Entrar no CILDA PDV normalmente.
2. Tocar em IDENTIFICAR.
3. Tocar em LER CÓDIGO no botão nativo do aplicativo (ou conectar leitor USB OTG/Bluetooth em modo teclado).
4. Conferir o produto e preencher nome, categoria e preço quando necessário.
5. Salvar para sincronizar com o catálogo compartilhado.

A câmera integrada não foi ativada nesta versão do Android 4.4.4. O fluxo inicial prioriza o leitor USB/Bluetooth já suportado pelo aplicativo.

## Segurança e limites
- A página Android usa a chave pública publishable e o token da sessão já autenticada; não contém `service_role`.
- As permissões continuam controladas pelas políticas RLS do Supabase.
- A gravação condiciona a revisão anterior do snapshot para detectar alterações simultâneas.
- A Open Food Facts é uma base colaborativa principalmente de alimentos; bijuterias, acessórios e eletrônicos exigem cadastro manual.
- A integração está na branch de recurso e precisa passar pela compilação e pelos testes em aparelho antes de ser incorporada à versão principal.
