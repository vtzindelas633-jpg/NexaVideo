# Política de privacidade do NexaVideo 1.0.0

O NexaVideo é um cliente Android independente que utiliza os Serviços de API do YouTube. A [Política de Privacidade do Google](https://policies.google.com/privacy?hl=pt-BR) explica como o Google trata os dados recebidos.

## O que sai do aparelho

- Ao carregar o catálogo, o app envia ao Google consultas, filtros, idioma, região e identificadores de conteúdos necessários para obter resultados. A conexão revela ao serviço dados técnicos como endereço IP, pacote e certificado do aplicativo. Miniaturas e perfis são carregados dos provedores de imagem indicados pelo Google.
- O player incorporado se comunica diretamente com o YouTube, que pode ler ou gravar cookies e outros identificadores, medir a reprodução e mostrar anúncios. Isso pode ocorrer mesmo sem login. O login no aplicativo e a sessão do player são independentes.
- A pesquisa por voz abre o serviço de reconhecimento escolhido no Android. Ele pode processar áudio pela rede conforme suas próprias configurações. Uma busca iniciada pelo assistente também envia os termos pesquisados ao YouTube. Evite enviar informações sensíveis.
- O compartilhamento entrega o link ao aplicativo escolhido. Os sites e aplicativos externos seguem políticas próprias.

## Conta e consentimento

O login opcional usa o Credential Manager. O app exibe nome, foto e e-mail da conta escolhida e usa esse e-mail para selecionar a conta no Google Identity Services. O identificador de login não é enviado a um servidor do NexaVideo. O app não solicita senha.

Autorize a leitura para consultar conteúdo pessoal, como listas, inscrições e curtidas. Autorize alterações somente se quiser executar ações na conta. A permissão de edição também inclui leitura. Comentários podem ser públicos. O acesso serve exclusivamente aos recursos solicitados pelo usuário. O uso dos dados recebidos das APIs do Google segue a [Política de dados do usuário dos Serviços de API do Google](https://developers.google.com/terms/api-services-user-data-policy), incluindo seus requisitos de uso limitado. O NexaVideo não vende dados pessoais nem usa conteúdo do YouTube para treinamento de modelos.

O app mantém o token de acesso apenas na memória durante a sessão. O Google Play Services administra suas próprias credenciais. Sair ou trocar de conta encerra a sessão local. Para retirar o consentimento, use **Revogar acesso** na conta ou a [página de conexões do Google](https://myaccount.google.com/connections). A revogação abrange todas as permissões concedidas ao projeto. Para desfazer ações já realizadas, gerencie o conteúdo no YouTube.

## Dados locais e exclusão

Preferências, histórico de pesquisas e reprodução, favoritos, coleções, metas e anotações pertencem à instalação. Eles podem ser vistos por outras pessoas que usam o mesmo perfil Android, mesmo se você sair da conta. O app armazena imagens em cache e remove metadados antigos da biblioteca ao acessá-la. As anotações pessoais podem permanecer após essa limpeza.

Para apagar todo o armazenamento local, inclusive configurações, histórico e cache do player, abra **Configurações do Android → Aplicativos → NexaVideo → Armazenamento → Limpar dados** ou desinstale o app. Faça isso após revogar o acesso se também desejar desconectar o Google. Apagar o armazenamento não altera dados mantidos pelo YouTube.

Para dúvidas sobre o app, procure os [mantenedores do projeto](https://github.com/vtzindelas633-jpg/NexaVideo/issues). As discussões são públicas. Nunca publique dados pessoais, chaves, e-mails ou tokens.

## NexaAI

O assistente local usa regras, sem enviar o texto da conversa a um serviço de IA. Consultas iniciadas com os botões de busca do assistente são enviadas ao YouTube. Coleções salvas permanecem na biblioteca do aparelho. A conversa e a configuração do proxy ficam em memória enquanto a tela está aberta.

Ao optar pelo [Gemini](GEMINI.md) e confirmar o envio de uma mensagem, o servidor escolhido recebe o pedido, o token do proxy e dados técnicos da conexão, como o IP. O servidor de exemplo encaminha o pedido ao Google. O app não anexa automaticamente a conversa anterior, notas, conta, vídeos ou histórico. Confira as práticas de retenção do operador do servidor e os [termos de uso do Gemini](https://ai.google.dev/gemini-api/terms) antes do envio. Para solicitar exclusão de dados já transmitidos, procure os respectivos operadores. Não envie informações pessoais, credenciais ou material do YouTube.
