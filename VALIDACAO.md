# Validação da edição 1.0.0

## Testes reproduzíveis

Use os comandos do [README](README.md). As suítes em app/src/test exercitam os seguintes limites.

| Suíte | O que verifica |
| --- | --- |
| AndroidIntegrationTest | Compose em Android 13 simulado com Robolectric, navegação, rascunho, habilitação de link, assistente local e Room em memória |
| ConsentSearchTest, LinksTest | Escopos concedidos, interpretação de comandos e rejeição de links inválidos |
| PagesTest | Cancelamento, timeout, erro sem URL, controle de concorrência e paginação |
| YouTubeTest | Cliente HTTP real com MockWebServer, parâmetros de consultas, erros, autorização, operações de conta e seleção de curtos |
| LibraryTest, PreferencesTest | Filtros, organização e preferências |
| LocalTest | Comandos e processamento de texto local |

O teste em tools/gemini-proxy.test.mjs roda no loopback com resposta Gemini controlada. Nenhuma suíte comprova login nos servidores Google, reprodução em WebView ou comportamento térmico em aparelho.

## Aceitação em dispositivo real

Use um usuário de teste e uma conta que possa receber alterações. Registre versão do Android, WebView, tipo de rede e assinatura. Nunca anexe tokens aos relatórios.

1. Verifique o APK com apksigner, instale em Android 13 e abra sem chave. Cole um link HTTPS de vídeo público que permita incorporação. Confira imagem, som, rotação, pausa em segundo plano, retomada e retorno da tela cheia. Confira bloqueio do player e link externo com vídeo de incorporação desabilitada.
2. Adicione a chave restrita. Confira o catálogo BR, troca de categoria, scroll, atualização por gesto, paginação, pesquisa por voz e busca de canal e playlist. Compare dados com o YouTube. Desligue a rede durante uma busca, aguarde o erro e teste a recuperação.
3. Entre pelo seletor Google, recuse a leitura, confirme que o conteúdo público segue disponível e autorize a leitura. Compare inscrições, vídeos curtidos e playlists. Autorize escrita separadamente. Crie uma playlist privada, renomeie e adicione um vídeo. Teste curtir e remover curtida, inscrição e cancelamento. Só publique um comentário em conteúdo próprio com aprovação para enviá-lo. Faça a limpeza no YouTube.
4. Alterne contas, revogue permissões, retorne do segundo plano e simule expiração. Confirme que os dados remotos anteriores não aparecem. Confira a distinção dos dados locais. Apague as informações nas preferências e reinicie o processo.
5. Em Curtos, navegue por pelo menos 20 vídeos e confirme que apenas um reproduz som. Repita com NexaSaver. Siga o [protocolo de desempenho](PERFORMANCE.md) para medir memória, energia e quadros no Galaxy A32.
6. Teste o modo local do NexaAI sem rede. Com um servidor Gemini próprio, envie apenas texto de teste mediante confirmação e confira a recusa de URL sem HTTPS.
