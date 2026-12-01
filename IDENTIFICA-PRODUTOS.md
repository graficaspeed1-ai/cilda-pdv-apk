# CILDA Identifica Produtos

Módulo web responsivo de identificação por código de barras, desenvolvido em branch separada para preservar o PDV original.

## Recursos implementados
- Leitura digitada e por scanner USB/Bluetooth em modo teclado.
- Leitura por câmera em navegadores compatíveis, usando BarcodeDetector ou ZXing como alternativa.
- Consulta ao catálogo da loja no snapshot Supabase (data.P).
- Consulta complementar à Open Food Facts para produtos alimentícios catalogados.
- Cadastro manual de produtos não encontrados e vínculo de código a produto já existente.
- Gravação no snapshot compartilhado, preservando os demais dados e usando rev para detectar alterações concorrentes.
- Verificação para não vincular o mesmo código de barras a dois produtos diferentes.

## Acesso e publicação
O módulo precisa ser publicado no mesmo domínio e origem HTTPS do CILDA PDV para compartilhar a sessão autenticada do navegador. O usuário deve entrar no PDV antes de abrir o módulo. Uma publicação em outro subdomínio ou domínio não compartilha automaticamente o armazenamento de sessão.

## Compatibilidade
- Celulares Android atuais: câmera em navegador compatível e com permissão concedida.
- Tablet Samsung SM-T561M / Android 4.4.4: priorizar leitor USB OTG ou Bluetooth em modo teclado. O navegador antigo não oferece suporte confiável às APIs modernas de câmera; para câmera integrada será necessária uma ponte nativa Android e teste físico no tablet.
- O módulo ainda não está incorporado ao menu do PDV nem empacotado em APK. A integração deve ser feita depois da validação funcional, sem substituir o aplicativo original.

## Limites da identificação externa
A Open Food Facts é uma base colaborativa voltada principalmente a alimentos e não identifica de forma abrangente bijuterias, acessórios ou eletrônicos. Para esses itens, o fluxo de cadastro manual é necessário.

## Segurança
Usa somente a chave pública publishable no navegador. Leitura e gravação continuam sujeitas à autenticação e às políticas RLS do projeto Supabase. Nunca inserir chave service_role ou segredo no HTML.
