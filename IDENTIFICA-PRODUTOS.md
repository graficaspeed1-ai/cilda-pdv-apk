# CILDA Identifica Produtos

Módulo web responsivo de identificação por código de barras, mantido em branch separada para não alterar o PDV original.

## Recursos
- Leitura manual e por scanner USB/Bluetooth (modo teclado).
- Leitura pela câmera em navegadores compatíveis.
- Consulta do catálogo compartilhado no Supabase do CILDA PDV.
- Consulta complementar à base Open Food Facts.
- Cadastro de novo produto e associação do código de barras ao produto existente.
- Escrita no snapshot compartilhado com controle de revisão (optimistic concurrency).

## Acesso
O arquivo `identifica.html` deve ser publicado no mesmo domínio HTTPS do CILDA PDV para reutilizar a sessão autenticada do navegador. O usuário deve entrar no PDV antes de abrir o módulo.

## Compatibilidade
- Celulares Android atuais: câmera via BarcodeDetector ou ZXing.
- Tablet Samsung SM-T561M / Android 4.4.4: usar leitor USB OTG ou Bluetooth em modo teclado; a câmera do WebView antigo precisa de integração nativa Android específica e validação no aparelho.
- O módulo não altera arquivos do PDV principal nesta branch.

## Segurança
Usa apenas a chave pública publishable do projeto Supabase. A autorização de leitura e gravação continua sujeita às políticas RLS do projeto. Não incluir chaves secretas/service_role no navegador.
