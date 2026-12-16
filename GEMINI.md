# NexaAI no aparelho e Gemini opcional

Abra a aba NexaAI. O botão **Enviar local** interpreta comandos em português por regras. O assistente mantém até 12 turnos em memória enquanto a tela estiver aberta. Você pode selecionar e copiar o texto das respostas.

- Digite “Quero aprender desenvolvimento de jogos” para montar um roteiro de quatro dias. Cada etapa oferece uma busca independente.
- Digite “Monte uma lista de vídeos sobre astronomia”, toque em **Buscar no YouTube para criar coleção**, escolha até seis vídeos e salve a seleção na biblioteca local. A busca usa a YouTube Data API e consome cota.
- Envie “Plano de estudos sobre isso” para retomar o tema anterior.
- Digite “Organize minhas notas” ou “Anotações sobre Android” para agrupar até 30 anotações locais por palavra recorrente.
- Escreva “Resuma” e cole um texto ou transcrição sua, com limite total de 10 mil caracteres. O resumo local extrai até três frases por frequência de palavras e mantém a ordem do texto. O aplicativo não baixa transcrições.

## Conectar um servidor pessoal ao Gemini

Esse recurso é opcional. A chave do Gemini permanece em um servidor administrado por você. O exemplo em [tools/gemini-proxy.mjs](tools/gemini-proxy.mjs) usa Node.js 20 ou mais recente, sem pacotes extras.

1. Crie uma chave no [Google AI Studio](https://aistudio.google.com/apikey). Restrinja o uso à Generative Language API e, se possível, ao IP de saída do servidor. Configure cota e alertas de gastos. Escolha um [modelo estável compatível com generateContent](https://ai.google.dev/gemini-api/docs/models).
2. No gerenciador de segredos do **servidor**, defina `GEMINI_API_KEY`, `GEMINI_MODEL` (nome do modelo sem o prefixo `models/`) e `NEXA_PROXY_TOKEN` (token aleatório exclusivo gerado com `openssl rand -hex 32`). Mantenha os segredos fora do Git e do APK.
3. Inicie `node tools/gemini-proxy.mjs` no servidor. Publique apenas a rota `POST /ask` por um proxy reverso com HTTPS, certificado válido e encaminhamento para `127.0.0.1:8080`. Preserve o cabeçalho Authorization. Desative o registro de cabeçalhos e corpos, limite requisições e configure tempos máximos. O exemplo aceita dez pedidos por minuto no total. É para uso pessoal. Para múltiplos usuários, implemente contas, tokens individuais de curta duração, revogação e limites por conta.
4. No Android, escreva seu pedido e toque **Gemini opcional**. Informe o endereço HTTPS completo da rota e o token do proxy. Confira o texto e toque **Autorizar e enviar**. Cada autorização vale para uma mensagem. Não use a chave do Google como token. Para desconectar o servidor, saia da aba e revogue ou substitua o token no servidor.

A rota aceita JSON `{"prompt":"texto"}` com `Authorization: Bearer <token>` e responde com `{"text":"resposta"}`. O app recusa redirecionamentos e URLs com credenciais, parâmetros ou fragmentos. Uma falha deixa o pedido disponível para tentar de novo. Confira o modelo, a cota, o certificado TLS e o token se houver erros. Verifique as respostas antes de usá-las.

Consulte os [termos do Gemini](https://ai.google.dev/gemini-api/terms) e a [política de privacidade do aplicativo](PRIVACIDADE.md). Não envie dados sensíveis ou conteúdo do YouTube. O operador do servidor e o Google podem processar e reter as informações conforme suas políticas e o plano contratado.
