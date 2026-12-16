# NexaVideo 1.0.0 — Next Generation Edition

Cliente Android independente em português brasileiro. Usa a YouTube Data API v3 para o catálogo e a YouTube IFrame Player API para reprodução. Requer Android 8.0 ou superior (API 26), conexão à internet e Android System WebView atualizado. O login requer Google Play Services.

## Instalar sem Android Studio

1. Acesse [Releases](https://github.com/vtzindelas633-jpg/NexaVideo/releases). Na versão desejada, abra **Assets** e baixe o APK assinado. Os arquivos de código-fonte ZIP e TAR não instalam o app. Se a versão ainda não estiver publicada, veja a seção de compilação.
2. Compare o SHA-256 com o arquivo SHA256SUMS da mesma release. No Windows use `Get-FileHash .\NexaVideo-v1.0.0.apk -Algorithm SHA256`. No Linux use `sha256sum NexaVideo-v1.0.0.apk`.
3. No celular, abra o APK pelo gerenciador de arquivos. Se necessário, permita temporariamente a instalação dessa fonte nas configurações do Android. Instale e retire a permissão.
4. Para abrir um vídeo público sem chave, em **Busca** cole um link HTTPS do YouTube ou youtu.be e toque na lupa. A disponibilidade depende do vídeo, da rede e do player. Metadados, comentários, pesquisa e descoberta exigem uma chave de API ou autorização do YouTube.
5. Para habilitar o catálogo sem login, entre em **Preferências → Chave de API → Salvar chave**. Para conectar uma conta, toque no ícone de perfil. O APK sem credenciais pré-configuradas aceita o ID de cliente Web nessa tela.

O pacote é `app.nexavideo`. O certificado da assinatura de lançamento preparada para esta edição tem SHA-1 `69:A0:63:2C:83:81:0D:59:BE:FC:16:29:3B:AE:C1:34:C9:EE:FE:85`. Confirme sempre a assinatura do arquivo efetivamente instalado. Uma compilação sua com outra chave terá outra impressão digital. Atualizações exigem a mesma assinatura e um versionCode crescente. Desinstalar uma versão com certificado incompatível apaga os dados locais.

## Ativar o catálogo público

1. Entre no [Google Cloud Console](https://console.cloud.google.com/), abra o seletor de projetos, escolha **Novo projeto**, dê um nome e selecione o projeto criado.
2. Em **APIs e serviços → Biblioteca**, procure [YouTube Data API v3](https://console.cloud.google.com/apis/library/youtube.googleapis.com) e clique em **Ativar**.
3. Em **APIs e serviços → Credenciais → Criar credenciais → Chave de API**, crie uma chave. Edite-a imediatamente. Em restrições de aplicativo selecione **Apps Android**, adicione o pacote e o SHA-1 corretos. Em restrições de API selecione apenas **YouTube Data API v3**. Salve e aguarde a propagação. Confira o consumo em **Cotas e limites do sistema**.
4. Use a chave no campo de preferências. A chave local tem prioridade sobre a de compilação. O app cifra a chave local com AES-GCM usando o Android Keystore. O cliente envia X-Android-Package e X-Android-Cert. Restrições reduzem abuso, mas um APK ou cabeçalho não guarda um segredo. Monitore a cota, separe ambientes e substitua chaves comprometidas. Nunca publique credenciais em issues ou commits.

## Login Google e OAuth 2.0

1. No mesmo projeto abra [Google Auth Platform](https://console.cloud.google.com/auth/overview). Em **Branding**, configure nome, contato de suporte, e-mail do desenvolvedor, domínio validado, página inicial, política e termos. Use os documentos [Privacidade](PRIVACIDADE.md) e [Termos](TERMOS.md) como base e publique URLs públicas apropriadas ao responsável pelo seu serviço.
2. Em **Público-alvo**, selecione externo para contas pessoais. Durante os testes, inclua os endereços Google autorizados em **Usuários de teste**. Uma organização pode restringir o acesso ao próprio domínio.
3. Em **Acesso a dados**, cadastre os escopos de perfil necessários e os escopos `https://www.googleapis.com/auth/youtube.readonly` e `https://www.googleapis.com/auth/youtube.force-ssl`. A tela da conta separa entrar, autorizar leitura e autorizar alterações. O segundo escopo do YouTube é amplo e permite escrita. Solicite-o só para ações de edição.
4. Em **Clientes → Criar cliente**, registre um cliente Android para `app.nexavideo` e o SHA-1 da assinatura instalada. Repita para cada combinação de pacote e certificado de debug, release e Google Play App Signing, se aplicável.
5. Crie também um cliente **Aplicativo da Web** no mesmo projeto. Use apenas seu ID público terminado em `.apps.googleusercontent.com` no campo da conta ou em WEB_CLIENT_ID ao compilar. Não use o ID Android nesse campo. Não coloque o segredo do cliente Web no app. Na versão sem configuração fixa, informe o ID ao iniciar uma nova sessão.
6. No aparelho, entre com uma conta de teste, autorize leitura e confira inscrições, curtidos e playlists. Para escrever, escolha **Autorizar alterações**. Teste com conteúdo próprio. Comentários enviados são públicos. Trocar de conta, sair e revogar acesso são operações separadas. O token fica em memória. Após expiração, autorize novamente. Também é possível [revogar no Google](https://myaccount.google.com/connections).
7. Antes de ampliar o público, conclua a verificação exigida pelo [Google](https://support.google.com/cloud/answer/9110914) no centro de verificação. Prepare justificativa por escopo, domínio validado, política, termos e vídeo demonstrando o fluxo real. Um aumento de cota pode exigir [auditoria do YouTube](https://developers.google.com/youtube/v3/guides/quota_and_compliance_audits).

Para obter o SHA-1 use um dos comandos abaixo. O keytool pedirá a senha de forma interativa.

```sh
keytool -list -v -keystore /caminho/NexaVideo.p12 -alias nexavideo
apksigner verify --print-certs NexaVideo-v1.0.0.apk
./gradlew signingReport
```

O apksigner faz parte do Android SDK Build Tools. O relatório do Gradle mostra os certificados disponíveis na máquina de compilação. Para uma instalação via Play, confira o certificado de **assinatura do app**, não apenas o de upload.

## Como usar

- **Início** exibe populares no Brasil, recentes, ao vivo, canais, interesses e categorias favoritos. A seção de inscrições agrega até dois envios por canal em páginas de cinco canais, ordenados por data dentro da página. Puxe para atualizar. A navegação por temas usa consultas explícitas e não reproduz a recomendação pessoal do YouTube.
- **Busca** aceita texto, comandos simples, links e voz. A digitação filtra sugestões locais. Abra os filtros para escolher tipo, duração, categoria, período e ordem. A preferência de idioma influencia o conteúdo. A interface permanece em português.
- **NexaPlayer** usa controles oficiais. Qualidade automática, resolução, legendas, velocidade e tela cheia dependem do conteúdo e da plataforma. Não há garantia de 4K. Os relacionados são buscas pelo título. Anúncios, restrições e mensagens do YouTube permanecem ativos.
- **Curtos** usa a busca por #shorts e confirma a duração de até 180 segundos. Pode incluir conteúdo horizontal e deixar de incluir Shorts. Um player por vez, com detalhes e comentários acessíveis por botão.
- **Biblioteca** organiza dados deste dispositivo, inclusive histórico, metas, favoritos, notas, etiquetas, coleções e pastas. **Sua conta** mostra dados remotos autorizados. Por lá é possível criar playlists privadas e alterar seu nome. Em um vídeo, use **+ Playlist**. A biblioteca local continua visível após trocar de conta. Exclua os dados em Preferências antes de compartilhar o aparelho.
- **NexaAI** interpreta comandos por regras, resume textos fornecidos por você e monta planos e coleções. Consulte [o guia do Gemini](GEMINI.md) para o servidor opcional, consentimento e limites.
- **NexaSaver** reduz miniaturas, efeitos, reprodução automática e carregamentos antecipados. [NexaBoost](PERFORMANCE.md) descreve cache, perfil inicial e medições necessárias em aparelho físico.

## Compilar e automatizar

Use JDK 17, Android SDK 35 e Build Tools 35.0.0. Aponte ANDROID_HOME para o SDK e aceite as licenças. O wrapper fixa Gradle 8.11.1. Consulte [a arquitetura](ARCHITECTURE.md) e os arquivos de build para as versões. No Windows use gradlew.bat.

```sh
./gradlew lintDebug testDebugUnitTest assembleDebug
./gradlew assembleRelease
node tools/gemini-proxy.test.mjs
```

O teste do proxy requer Node 20+. O Gradle baixa dependências e o Robolectric baixa a plataforma Android simulada. O APK de depuração está em `app/build/outputs/apk/debug/app-debug.apk`. A versão de lançamento fica em `app/build/outputs/apk/release/`. Sem a configuração de assinatura, o arquivo release-unsigned não é instalável.

Para a primeira assinatura de um **novo distribuidor**, gere uma única chave e guarde-a em cofre privado com backup. Para atualizar uma instalação existente, reutilize a chave original.

```sh
keytool -genkeypair -keystore NexaVideo.p12 -storetype PKCS12 -alias nexavideo -keyalg RSA -keysize 4096 -validity 10950
```

Para assinar localmente, defina KEYSTORE_PATH com caminho absoluto do arquivo, KEY_ALIAS, KEYSTORE_PASSWORD e KEY_PASSWORD no ambiente protegido ou em local.properties ignorado pelo Git. Com PKCS12 use a mesma senha nos dois campos. YOUTUBE_API_KEY e WEB_CLIENT_ID são opcionais para uso em tempo de execução. Não reutilize a assinatura de debug para distribuição.

### GitHub Actions

Em **Settings → Secrets and variables → Actions → New repository secret**, defina os valores abaixo. Proteja a main e revise mudanças nos workflows antes de liberar segredos.

| Secret | Valor |
| --- | --- |
| KEYSTORE_BASE64 | Arquivo de assinatura original em Base64 de uma linha, obtido com `base64 -w 0 NexaVideo.p12` no Linux |
| KEY_ALIAS | Alias da chave, por exemplo nexavideo |
| KEYSTORE_PASSWORD | Senha do arquivo |
| KEY_PASSWORD | Senha da chave |
| YOUTUBE_API_KEY | Chave de Android restrita à API e assinatura corretas |
| WEB_CLIENT_ID | ID público do cliente Web |

O workflow Android verifica o wrapper, executa lint e testes e gera artefatos em pushes na main e pull requests. Sem assinatura há apenas debug instalável e release não assinada. A assinatura com Secrets é limitada à main. O fluxo de publicação pré-configurada exige os seis valores. Use **Actions → Android → Run workflow**, selecione main e marque publish somente para criar a versão inédita. A publicação exige permissão de escrita em conteúdos e uma tag livre. Para futuras versões atualize versionCode, versionName, tag e nomes dos artefatos. Consulte os relatórios em Actions ou `app/build/reports/`.

## Diagnóstico

| Sintoma | Verificação |
| --- | --- |
| Chave recusada ou 403 | Verifique API ativa, projeto, restrições, pacote e SHA-1. Após modificar a chave, salve-a de novo. |
| Cota esgotada | Consulte as cotas no Console, aguarde a renovação e reduza buscas. O cliente pagina, agrupa detalhes e mantém cache público de três minutos. |
| Login cancelado ou erro do desenvolvedor | Confira os dois clientes do mesmo projeto, o usuário de teste e os serviços Google. |
| 401 ou sessão encerrada | Reautorize a conta. Confirme o escopo exigido pela operação. |
| 101 ou 150 | O proprietário bloqueou a incorporação. Abra no YouTube. |
| 153 | Confira WebView, rede e identificação de origem do cliente. Abra no YouTube se persistir. |
| Voz indisponível | Instale ou ative um reconhecedor compatível com Android. Use a busca escrita. |
| Falha ao instalar | Confira Android 8+, espaço livre, assinatura, versão e integridade do download. |

Referências oficiais incluem [Data API](https://developers.google.com/youtube/v3/docs), [IFrame API](https://developers.google.com/youtube/iframe_api_reference), [Credential Manager](https://developer.android.com/identity/sign-in/credential-manager-siwg), [autorização Google](https://developer.android.com/identity/authorization) e [políticas do YouTube](https://developers.google.com/youtube/terms/developer-policies).
